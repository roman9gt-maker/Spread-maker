package com.roman.arbiwatch

object Sim {
    /**
     * Виртуальная сделка: покупаем на [usdt] по стакану asks, продаём всё купленное по стакану bids.
     * Комиссии берутся с обеих сторон, затем вычитается запас на проскальзывание.
     * Возвращает null, если глубины стакана не хватает.
     */
    fun run(
        asks: List<Level>,
        bids: List<Level>,
        usdt: Double,
        feeBuyPct: Double,
        feeSellPct: Double,
        slipPct: Double
    ): SimResult? {
        var left = usdt
        var coins = 0.0
        for (l in asks) {
            if (l.price <= 0 || l.qty <= 0) continue
            val cost = l.price * l.qty
            if (cost >= left) {
                coins += left / l.price
                left = 0.0
                break
            }
            coins += l.qty
            left -= cost
        }
        if (left > 1e-9 || coins <= 0) return null

        val coinsNet = coins * (1 - feeBuyPct / 100.0)
        var toSell = coinsNet
        var proceeds = 0.0
        for (l in bids) {
            if (l.price <= 0 || l.qty <= 0) continue
            if (l.qty >= toSell) {
                proceeds += toSell * l.price
                toSell = 0.0
                break
            }
            proceeds += l.qty * l.price
            toSell -= l.qty
        }
        if (toSell > 1e-12) return null

        val received = proceeds * (1 - feeSellPct / 100.0)
        val profit = received - usdt - usdt * slipPct / 100.0
        return SimResult(usdt, usdt / coins, proceeds / coinsNet, profit, profit / usdt * 100.0)
    }
}
