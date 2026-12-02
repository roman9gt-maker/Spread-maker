package com.roman.arbiwatch

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SpreadsScreen() {
    val opps by Engine.spreads.collectAsState()
    val status by Engine.status.collectAsState()
    val updated by Engine.lastUpdate.collectAsState()
    val cfg by AppSettings.config.collectAsState()
    var onlyWatch by remember { mutableStateOf(false) }

    val watch = cfg.watch
    val list = if (onlyWatch) opps.filter { it.base in watch } else opps
    val margin = cfg.slipPct + cfg.minNetPct
    val passing = list.count { it.netPct >= margin }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { ScreenHeader("Спреды", "Binance, OKX и Bybit: спот, пары к USDT") }
        item { StatusRow(status) }
        item { Hero(list.firstOrNull(), passing, list.size, updated, cfg) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Все пары", !onlyWatch) { onlyWatch = false }
                Chip("Избранные", onlyWatch) { onlyWatch = true }
            }
        }
        if (list.isEmpty()) {
            item {
                Hint(
                    if (status.isEmpty()) "Загружаю цены с трёх бирж…"
                    else "Подходящих пар нет. Проверь соединение или ослабь фильтры в настройках."
                )
            }
        } else {
            items(list, key = { it.base }) { OppRow(it, margin) }
        }
    }
}

@Composable
private fun Hero(best: Opp?, passing: Int, total: Int, updated: Long, cfg: Config) {
    val margin = cfg.slipPct + cfg.minNetPct
    Panel(radius = 24) {
        Text("Лучшая пара сейчас", fontSize = 13.sp, color = Pal.muted)
        Spacer(Modifier.height(6.dp))
        if (best == null) {
            Text("Нет данных", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Pal.muted)
        } else {
            val cost = best.grossPct - best.netPct
            val ok = best.netPct >= margin
            val tone = if (ok) Pal.good else if (best.netPct > 0) Pal.warn else Pal.muted
            val gap = best.netPct - margin
            Row(verticalAlignment = Alignment.Bottom) {
                Text(best.base, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Text(
                    "/USDT", fontSize = 14.sp, color = Pal.muted,
                    modifier = Modifier.padding(start = 4.dp, bottom = 5.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExTag(best.buy)
                Text("  →  ", color = Pal.muted)
                ExTag(best.sell)
            }
            Spacer(Modifier.height(16.dp))
            BarrierMeter(best.grossPct, cost, margin, tone)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                Stat("Разница", fmtPlain(best.grossPct), tone, Modifier.weight(1f))
                Stat("Комиссии", fmtPlain(cost), Pal.bad, Modifier.weight(1f))
                Stat("Запас", fmtPlain(margin), Pal.warn, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            val verdict = if (ok) {
                "Барьер пройден: сверх порога остаётся " + fmtPlain(gap) + ". Симуляция взяла бы эту сделку."
            } else {
                "До порога не хватает " + fmtPlain(-gap) + ". По такой паре сделки не будет."
            }
            Text(verdict, fontSize = 13.sp, color = Pal.muted)
        }
        Spacer(Modifier.height(10.dp))
        val time = if (updated == 0L) "ещё нет" else fmtTime(updated, "HH:mm:ss")
        Text(
            "Выше порога: " + passing + " из " + total + ". Обновлено: " + time,
            fontSize = 12.sp, color = Pal.muted
        )
    }
}

/** Шкала показывает главное: разница должна пройти через красную зону комиссий и жёлтую зону запаса. */
@Composable
private fun BarrierMeter(gross: Double, cost: Double, margin: Double, fill: Color) {
    val scaleMax = maxOf(gross, cost + margin, 0.05) * 1.15
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(18.dp)
            .clip(RoundedCornerShape(9.dp))
    ) {
        val w = size.width
        val h = size.height
        drawRect(color = Pal.slate2, topLeft = Offset(0f, 0f), size = Size(w, h))
        val costW = (cost / scaleMax * w).toFloat().coerceIn(0f, w)
        val marginW = (margin / scaleMax * w).toFloat().coerceIn(0f, w - costW)
        drawRect(color = Pal.bad.copy(alpha = 0.30f), topLeft = Offset(0f, 0f), size = Size(costW, h))
        drawRect(color = Pal.warn.copy(alpha = 0.30f), topLeft = Offset(costW, 0f), size = Size(marginW, h))
        val gW = (maxOf(gross, 0.0) / scaleMax * w).toFloat().coerceIn(0f, w)
        drawRoundRect(
            color = fill,
            topLeft = Offset(0f, h * 0.3f),
            size = Size(gW, h * 0.4f),
            cornerRadius = CornerRadius(h * 0.2f, h * 0.2f)
        )
    }
}

@Composable
private fun OppRow(o: Opp, margin: Double) {
    val col = if (o.netPct >= margin) Pal.good else if (o.netPct > 0) Pal.warn else Pal.muted
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(o.base, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "/USDT", fontSize = 12.sp, color = Pal.muted,
                        modifier = Modifier.padding(start = 2.dp, bottom = 1.dp)
                    )
                }
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ExTag(o.buy)
                    Text("  →  ", color = Pal.muted, fontSize = 13.sp)
                    ExTag(o.sell)
                }
            }
            Text(
                fmtPct(o.netPct), fontFamily = Mono, fontSize = 20.sp,
                fontWeight = FontWeight.Bold, color = col
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "купить " + fmtPrice(o.buyPx) + ", продать " + fmtPrice(o.sellPx) +
                ". До комиссий " + fmtPct(o.grossPct, 2) + ", глубина " + fmtK(o.liquidityUsdt) + " USDT",
            fontSize = 12.sp, color = Pal.muted
        )
        Spacer(Modifier.height(10.dp))
        Rule()
    }
}
