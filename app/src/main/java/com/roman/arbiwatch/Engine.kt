package com.roman.arbiwatch

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * Опрашивает биржи, пока приложение открыто или идёт симуляция.
 * Симуляция ничего не покупает: она только считает, что вышло бы на живых ценах.
 */
object Engine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var started = false
    private val lastTrade = HashMap<String, Long>()
    private val stables = setOf(
        "USDC", "FDUSD", "TUSD", "USDP", "DAI", "USDE", "PYUSD", "USD1", "EUR", "EURI", "AEUR", "USDD"
    )

    val spreads = MutableStateFlow<List<Opp>>(emptyList())
    val status = MutableStateFlow<Map<Ex, ExStatus>>(emptyMap())
    val funding = MutableStateFlow<List<FundingRow>>(emptyList())
    val lastUpdate = MutableStateFlow(0L)
    val simRunning = MutableStateFlow(false)
    val visible = MutableStateFlow(false)

    @Synchronized
    fun ensureStarted(ctx: Context) {
        if (started) return
        started = true
        val app = ctx.applicationContext
        AppSettings.init(app)
        Journal.init(app)
        scope.launch { priceLoop() }
        scope.launch { fundingLoop() }
    }

    fun startSim(ctx: Context) {
        ContextCompat.startForegroundService(ctx, Intent(ctx, MonitorService::class.java))
    }

    fun stopSim(ctx: Context) {
        ctx.stopService(Intent(ctx, MonitorService::class.java))
    }

    private fun active(): Boolean = visible.value || simRunning.value

    // ---------- Цены и спреды ----------

    private suspend fun priceLoop() {
        while (true) {
            if (!active()) {
                delay(1000)
                continue
            }
            val cfg = AppSettings.config.value
            val t0 = System.currentTimeMillis()
            try {
                cycle(cfg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
            }
            val spent = System.currentTimeMillis() - t0
            delay(maxOf(1000L, (cfg.intervalSec * 1000).toLong() - spent))
        }
    }

    private suspend fun cycle(cfg: Config) {
        val results = coroutineScope {
            Ex.values().map { ex ->
                async {
                    val t0 = System.currentTimeMillis()
                    try {
                        val book = Api.spotBooks(ex)
                        Triple(ex, book, ExStatus(true, System.currentTimeMillis() - t0))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Triple(ex, emptyMap<String, Quote>(), ExStatus(false, 0L, e.message ?: "ошибка"))
                    }
                }
            }.awaitAll()
        }
        status.value = results.associate { it.first to it.third }
        val books = HashMap<Ex, Map<String, Quote>>()
        for (r in results) {
            if (r.third.ok) books[r.first] = r.second
        }
        val opps = computeOpps(books, cfg)
        spreads.value = opps
        lastUpdate.value = System.currentTimeMillis()

        if (simRunning.value) {
            val margin = cfg.slipPct + cfg.minNetPct
            val cands = opps.filter { it.netPct >= margin }
            Journal.countCycle(cands.isNotEmpty())
            if (cands.isNotEmpty()) simulate(cands, cfg)
        }
    }

    private fun computeOpps(books: Map<Ex, Map<String, Quote>>, cfg: Config): List<Opp> {
        val all = HashSet<String>()
        for (m in books.values) all.addAll(m.keys)
        val out = ArrayList<Opp>()
        for (base in all) {
            if (base in stables) continue
            var best: Opp? = null
            for (a in books.keys) {
                for (b in books.keys) {
                    if (a == b) continue
                    val qa = books[a]?.get(base) ?: continue
                    val qb = books[b]?.get(base) ?: continue
                    if (qa.ask <= 0 || qb.bid <= 0) continue
                    val gross = (qb.bid / qa.ask - 1.0) * 100.0
                    if (gross > cfg.maxGrossPct) continue
                    val net = (qb.bid / qa.ask * (1 - cfg.fee(a) / 100.0) * (1 - cfg.fee(b) / 100.0) - 1.0) * 100.0
                    val liq = minOf(qa.ask * qa.askQty, qb.bid * qb.bidQty)
                    if (liq < cfg.tradeUsdt) continue
                    val cur = best
                    if (cur == null || net > cur.netPct) {
                        best = Opp(base, a, b, qa.ask, qb.bid, gross, net, liq)
                    }
                }
            }
            if (best != null) out.add(best)
        }
        out.sortByDescending { it.netPct }
        return if (out.size > 80) out.subList(0, 80).toList() else out
    }

    private suspend fun simulate(cands: List<Opp>, cfg: Config) {
        val now = System.currentTimeMillis()
        for (o in cands.take(3)) {
            val key = o.base + "|" + o.buy.name + "|" + o.sell.name
            val last = lastTrade[key] ?: 0L
            if (now - last < cfg.cooldownSec * 1000) continue
            val res: SimResult? = try {
                coroutineScope {
                    val d1 = async { Api.depth(o.buy, o.base) }
                    val d2 = async { Api.depth(o.sell, o.base) }
                    Sim.run(
                        d1.await().asks, d2.await().bids,
                        cfg.tradeUsdt, cfg.fee(o.buy), cfg.fee(o.sell), cfg.slipPct
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (res == null || res.pct < cfg.minNetPct) continue
            lastTrade[key] = now
            Journal.add(Trade(now, o.base, o.buy, o.sell, res.spent, res.avgBuy, res.avgSell, res.profit, res.pct))
        }
    }

    // ---------- Funding ----------

    private suspend fun fundingLoop() {
        while (true) {
            if (!active()) {
                delay(1500)
                continue
            }
            val watch = AppSettings.config.value.watch
            try {
                fundingCycle(watch)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
            }
            delay(45_000)
        }
    }

    private suspend fun fundingCycle(watch: Set<String>) {
        val res = coroutineScope {
            Ex.values().map { ex ->
                async {
                    try {
                        ex to Api.funding(ex, watch)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        ex to emptyMap<String, FundingRate>()
                    }
                }
            }.awaitAll()
        }
        val rows = ArrayList<FundingRow>()
        for (b in watch) {
            val m = HashMap<Ex, FundingRate>()
            for ((ex, map) in res) {
                val fr = map[b]
                if (fr != null) m[ex] = fr
            }
            if (m.isNotEmpty()) rows.add(FundingRow(b, m))
        }
        funding.value = rows.sortedByDescending { r -> r.rates.values.maxOf { it.rate } }
    }
}
