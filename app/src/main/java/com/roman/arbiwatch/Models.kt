package com.roman.arbiwatch

enum class Ex(val title: String, val color: Long) {
    BINANCE("Binance", 0xFFF0B90B),
    OKX("OKX", 0xFFB9C0CC),
    BYBIT("Bybit", 0xFFFF8A3D)
}

data class Quote(val bid: Double, val bidQty: Double, val ask: Double, val askQty: Double)

data class Level(val price: Double, val qty: Double)

data class Depth(val bids: List<Level>, val asks: List<Level>)

/** Одна возможность: купить на [buy] по ask, продать на [sell] по bid. Проценты, не доли. */
data class Opp(
    val base: String,
    val buy: Ex,
    val sell: Ex,
    val buyPx: Double,
    val sellPx: Double,
    val grossPct: Double,
    val netPct: Double,
    val liquidityUsdt: Double
)

data class FundingRate(val rate: Double, val nextTime: Long)

data class FundingRow(val base: String, val rates: Map<Ex, FundingRate>)

data class Trade(
    val ts: Long,
    val base: String,
    val buy: Ex,
    val sell: Ex,
    val sizeUsdt: Double,
    val avgBuy: Double,
    val avgSell: Double,
    val profitUsdt: Double,
    val pct: Double
)

data class ExStatus(val ok: Boolean = false, val latencyMs: Long = 0L, val error: String? = null)

data class DayCount(val cycles: Int, val opps: Int)

data class SimResult(
    val spent: Double,
    val avgBuy: Double,
    val avgSell: Double,
    val profit: Double,
    val pct: Double
)

data class Config(
    val tradeUsdt: Double = 100.0,
    val feeBinance: Double = 0.10,
    val feeOkx: Double = 0.10,
    val feeBybit: Double = 0.10,
    val slipPct: Double = 0.10,
    val minNetPct: Double = 0.05,
    val maxGrossPct: Double = 3.0,
    val intervalSec: Double = 5.0,
    val cooldownSec: Double = 60.0,
    val watchlist: String = "BTC,ETH,SOL,XRP,DOGE,ADA,LINK,AVAX,TON,LTC,TRX,DOT",
    val keepScreenOn: Boolean = true
) {
    fun fee(ex: Ex): Double = when (ex) {
        Ex.BINANCE -> feeBinance
        Ex.OKX -> feeOkx
        Ex.BYBIT -> feeBybit
    }

    val watch: Set<String>
        get() = watchlist.split(',', ' ', ';')
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }
            .toSet()
}
