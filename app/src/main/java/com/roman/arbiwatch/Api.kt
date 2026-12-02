package com.roman.arbiwatch

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONArray
import org.json.JSONObject

/** Публичные рыночные данные. Ключи и аккаунты не нужны. */
object Api {
    private fun d(s: String?): Double = s?.toDoubleOrNull() ?: 0.0

    // ---------- Спот: лучшие цены по всем парам USDT ----------

    suspend fun spotBooks(ex: Ex): Map<String, Quote> = when (ex) {
        Ex.BINANCE -> binanceBook()
        Ex.OKX -> okxBook()
        Ex.BYBIT -> bybitBook()
    }

    private suspend fun binanceBook(): Map<String, Quote> {
        val arr = JSONArray(
            Http.get(
                "https://api.binance.com/api/v3/ticker/bookTicker",
                "https://data-api.binance.vision/api/v3/ticker/bookTicker"
            )
        )
        val out = HashMap<String, Quote>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val s = o.optString("symbol")
            if (!s.endsWith("USDT")) continue
            val q = Quote(
                d(o.optString("bidPrice")), d(o.optString("bidQty")),
                d(o.optString("askPrice")), d(o.optString("askQty"))
            )
            if (q.bid > 0 && q.ask > 0) out[s.removeSuffix("USDT")] = q
        }
        return out
    }

    private suspend fun okxBook(): Map<String, Quote> {
        val data = JSONObject(Http.get("https://www.okx.com/api/v5/market/tickers?instType=SPOT"))
            .getJSONArray("data")
        val out = HashMap<String, Quote>()
        for (i in 0 until data.length()) {
            val o = data.getJSONObject(i)
            val id = o.optString("instId")
            if (!id.endsWith("-USDT")) continue
            val q = Quote(
                d(o.optString("bidPx")), d(o.optString("bidSz")),
                d(o.optString("askPx")), d(o.optString("askSz"))
            )
            if (q.bid > 0 && q.ask > 0) out[id.removeSuffix("-USDT")] = q
        }
        return out
    }

    private suspend fun bybitBook(): Map<String, Quote> {
        val list = JSONObject(Http.get("https://api.bybit.com/v5/market/tickers?category=spot"))
            .getJSONObject("result").getJSONArray("list")
        val out = HashMap<String, Quote>()
        for (i in 0 until list.length()) {
            val o = list.getJSONObject(i)
            val s = o.optString("symbol")
            if (!s.endsWith("USDT")) continue
            val q = Quote(
                d(o.optString("bid1Price")), d(o.optString("bid1Size")),
                d(o.optString("ask1Price")), d(o.optString("ask1Size"))
            )
            if (q.bid > 0 && q.ask > 0) out[s.removeSuffix("USDT")] = q
        }
        return out
    }

    // ---------- Стакан одной пары ----------

    suspend fun depth(ex: Ex, base: String): Depth = when (ex) {
        Ex.BINANCE -> {
            val o = JSONObject(
                Http.get(
                    "https://api.binance.com/api/v3/depth?symbol=" + base + "USDT&limit=50",
                    "https://data-api.binance.vision/api/v3/depth?symbol=" + base + "USDT&limit=50"
                )
            )
            Depth(levels(o.getJSONArray("bids")), levels(o.getJSONArray("asks")))
        }
        Ex.OKX -> {
            val o = JSONObject(Http.get("https://www.okx.com/api/v5/market/books?instId=" + base + "-USDT&sz=50"))
                .getJSONArray("data").getJSONObject(0)
            Depth(levels(o.getJSONArray("bids")), levels(o.getJSONArray("asks")))
        }
        Ex.BYBIT -> {
            val o = JSONObject(
                Http.get("https://api.bybit.com/v5/market/orderbook?category=spot&symbol=" + base + "USDT&limit=50")
            ).getJSONObject("result")
            Depth(levels(o.getJSONArray("b")), levels(o.getJSONArray("a")))
        }
    }

    private fun levels(a: JSONArray): List<Level> {
        val out = ArrayList<Level>(a.length())
        for (i in 0 until a.length()) {
            val r = a.getJSONArray(i)
            out.add(Level(d(r.optString(0)), d(r.optString(1))))
        }
        return out
    }

    // ---------- Funding бессрочных USDT-фьючерсов ----------

    suspend fun funding(ex: Ex, watch: Set<String>): Map<String, FundingRate> = when (ex) {
        Ex.BINANCE -> binanceFunding(watch)
        Ex.BYBIT -> bybitFunding(watch)
        Ex.OKX -> okxFunding(watch)
    }

    private suspend fun binanceFunding(watch: Set<String>): Map<String, FundingRate> {
        val arr = JSONArray(Http.get("https://fapi.binance.com/fapi/v1/premiumIndex"))
        val out = HashMap<String, FundingRate>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val s = o.optString("symbol")
            if (!s.endsWith("USDT")) continue
            val b = s.removeSuffix("USDT")
            if (b in watch) out[b] = FundingRate(d(o.optString("lastFundingRate")), o.optLong("nextFundingTime"))
        }
        return out
    }

    private suspend fun bybitFunding(watch: Set<String>): Map<String, FundingRate> {
        val list = JSONObject(Http.get("https://api.bybit.com/v5/market/tickers?category=linear"))
            .getJSONObject("result").getJSONArray("list")
        val out = HashMap<String, FundingRate>()
        for (i in 0 until list.length()) {
            val o = list.getJSONObject(i)
            val s = o.optString("symbol")
            if (!s.endsWith("USDT")) continue
            val b = s.removeSuffix("USDT")
            val fr = o.optString("fundingRate")
            if (b in watch && fr.isNotEmpty()) {
                out[b] = FundingRate(d(fr), o.optString("nextFundingTime").toLongOrNull() ?: 0L)
            }
        }
        return out
    }

    private suspend fun okxFunding(watch: Set<String>): Map<String, FundingRate> = coroutineScope {
        val sem = Semaphore(4)
        watch.map { b ->
            async {
                sem.withPermit {
                    try {
                        val data = JSONObject(
                            Http.get("https://www.okx.com/api/v5/public/funding-rate?instId=" + b + "-USDT-SWAP")
                        ).getJSONArray("data")
                        if (data.length() == 0) {
                            null
                        } else {
                            val x = data.getJSONObject(0)
                            b to FundingRate(
                                d(x.optString("fundingRate")),
                                x.optString("nextFundingTime").toLongOrNull() ?: 0L
                            )
                        }
                    } catch (e: Exception) {
                        null
                    }
                }
            }
        }.awaitAll().filterNotNull().toMap()
    }
}
