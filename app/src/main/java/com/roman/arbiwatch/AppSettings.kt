package com.roman.arbiwatch

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject

object AppSettings {
    val config = MutableStateFlow(Config())
    private var sp: SharedPreferences? = null
    private var inited = false

    @Synchronized
    fun init(ctx: Context) {
        if (inited) return
        inited = true
        val prefs = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
        sp = prefs
        val s = prefs.getString("config", null) ?: return
        try {
            val o = JSONObject(s)
            val d = Config()
            config.value = Config(
                tradeUsdt = o.optDouble("tradeUsdt", d.tradeUsdt),
                feeBinance = o.optDouble("feeBinance", d.feeBinance),
                feeOkx = o.optDouble("feeOkx", d.feeOkx),
                feeBybit = o.optDouble("feeBybit", d.feeBybit),
                slipPct = o.optDouble("slipPct", d.slipPct),
                minNetPct = o.optDouble("minNetPct", d.minNetPct),
                maxGrossPct = o.optDouble("maxGrossPct", d.maxGrossPct),
                intervalSec = o.optDouble("intervalSec", d.intervalSec),
                cooldownSec = o.optDouble("cooldownSec", d.cooldownSec),
                watchlist = o.optString("watchlist", d.watchlist),
                keepScreenOn = o.optBoolean("keepScreenOn", d.keepScreenOn)
            )
        } catch (e: Exception) {
        }
    }

    @Synchronized
    fun edit(f: (Config) -> Config) {
        val c = f(config.value)
        config.value = c
        try {
            val o = JSONObject()
                .put("tradeUsdt", c.tradeUsdt)
                .put("feeBinance", c.feeBinance)
                .put("feeOkx", c.feeOkx)
                .put("feeBybit", c.feeBybit)
                .put("slipPct", c.slipPct)
                .put("minNetPct", c.minNetPct)
                .put("maxGrossPct", c.maxGrossPct)
                .put("intervalSec", c.intervalSec)
                .put("cooldownSec", c.cooldownSec)
                .put("watchlist", c.watchlist)
                .put("keepScreenOn", c.keepScreenOn)
            sp?.edit()?.putString("config", o.toString())?.apply()
        } catch (e: Exception) {
        }
    }
}
