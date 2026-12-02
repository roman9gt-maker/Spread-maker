package com.roman.arbiwatch

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Журнал виртуальных сделок (файл) и дневные счётчики проверок (настройки). */
object Journal {
    private var file: File? = null
    private var sp: SharedPreferences? = null
    private var inited = false
    private var dirty = 0

    /** Новые сверху. */
    val trades = MutableStateFlow<List<Trade>>(emptyList())
    val counters = MutableStateFlow<Map<String, DayCount>>(emptyMap())

    fun dayKey(ts: Long): String = fmtTime(ts, "yyyy-MM-dd")

    @Synchronized
    fun init(ctx: Context) {
        if (inited) return
        inited = true
        val f = File(ctx.filesDir, "journal.jsonl")
        file = f
        val prefs = ctx.getSharedPreferences("journal", Context.MODE_PRIVATE)
        sp = prefs

        if (f.exists()) {
            val list = ArrayList<Trade>()
            f.forEachLine { line ->
                try {
                    val o = JSONObject(line)
                    list.add(
                        Trade(
                            o.getLong("ts"), o.getString("base"),
                            Ex.valueOf(o.getString("buy")), Ex.valueOf(o.getString("sell")),
                            o.getDouble("size"), o.getDouble("avgBuy"), o.getDouble("avgSell"),
                            o.getDouble("profit"), o.getDouble("pct")
                        )
                    )
                } catch (e: Exception) {
                }
            }
            list.reverse()
            trades.value = if (list.size > 3000) list.subList(0, 3000).toList() else list
        }

        val s = prefs.getString("counters", null)
        if (s != null) {
            try {
                val o = JSONObject(s)
                val m = HashMap<String, DayCount>()
                val keys = o.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val a = o.getJSONArray(k)
                    m[k] = DayCount(a.getInt(0), a.getInt(1))
                }
                counters.value = m
            } catch (e: Exception) {
            }
        }
    }

    fun add(t: Trade) {
        try {
            val o = JSONObject()
                .put("ts", t.ts)
                .put("base", t.base)
                .put("buy", t.buy.name)
                .put("sell", t.sell.name)
                .put("size", t.sizeUsdt)
                .put("avgBuy", t.avgBuy)
                .put("avgSell", t.avgSell)
                .put("profit", t.profitUsdt)
                .put("pct", t.pct)
            file?.appendText(o.toString() + "\n")
        } catch (e: Exception) {
        }
        val merged = listOf(t) + trades.value
        trades.value = if (merged.size > 3000) merged.subList(0, 3000) else merged
    }

    @Synchronized
    fun countCycle(hasOpp: Boolean) {
        val k = dayKey(System.currentTimeMillis())
        val m = HashMap<String, DayCount>(counters.value)
        val c = m[k] ?: DayCount(0, 0)
        m[k] = DayCount(c.cycles + 1, c.opps + (if (hasOpp) 1 else 0))
        counters.value = m
        dirty++
        if (dirty >= 10) flush()
    }

    @Synchronized
    fun flush() {
        dirty = 0
        val o = JSONObject()
        for ((k, v) in counters.value) {
            o.put(k, JSONArray().put(v.cycles).put(v.opps))
        }
        sp?.edit()?.putString("counters", o.toString())?.apply()
    }

    @Synchronized
    fun clear() {
        file?.delete()
        trades.value = emptyList()
        counters.value = emptyMap()
        dirty = 0
        sp?.edit()?.clear()?.apply()
    }

    fun todaySummary(): String {
        val start = startOfToday()
        val t = trades.value.filter { it.ts >= start }
        val pnl = t.sumOf { it.profitUsdt }
        return "Сегодня: " + t.size + " сделок, " + fmtSigned(pnl, 2) + " USDT"
    }
}
