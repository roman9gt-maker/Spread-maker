package com.roman.arbiwatch

import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

private data class DayRow(val key: String, val cycles: Int, val opps: Int, val trades: Int, val pnl: Double)

private fun buildDays(trades: List<Trade>, counters: Map<String, DayCount>): List<DayRow> {
    val byDay = trades.groupBy { Journal.dayKey(it.ts) }
    val keys = (byDay.keys + counters.keys).toSortedSet().toList().reversed().take(7)
    return keys.map { k ->
        val t = byDay[k] ?: emptyList()
        val c = counters[k]
        DayRow(k, c?.cycles ?: 0, c?.opps ?: 0, t.size, t.sumOf { it.profitUsdt })
    }
}

private fun pnlColor(v: Double): Color = if (v > 0) Pal.good else if (v < 0) Pal.bad else Pal.text

private const val NOTIF_PERMISSION = "android.permission.POST_NOTIFICATIONS"

@Composable
fun SimScreen() {
    val ctx = LocalContext.current
    val running by Engine.simRunning.collectAsState()
    val trades by Journal.trades.collectAsState()
    val counters by Journal.counters.collectAsState()
    val cfg by AppSettings.config.collectAsState()
    var confirmClear by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        Engine.startSim(ctx)
    }

    val todayStart = startOfToday()
    val todayTrades = trades.filter { it.ts >= todayStart }
    val pnlToday = todayTrades.sumOf { it.profitUsdt }
    val pnlTotal = trades.sumOf { it.profitUsdt }
    val days = remember(trades, counters) { buildDays(trades, counters) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenHeader("Симуляция", "Виртуальная торговля на живых ценах. Деньги не тратятся.") }

        item {
            Panel(radius = 24) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (running) Pal.good else Pal.muted)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (running) "Симуляция идёт" else "Симуляция остановлена",
                        fontWeight = FontWeight.SemiBold, fontSize = 16.sp
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (running) {
                        "Проверка цен каждые " + fmtNum(cfg.intervalSec) +
                            " с, сделки пишутся в журнал. Телефон лучше держать на зарядке и в Wi-Fi."
                    } else {
                        "Нажми «Запустить»: приложение будет искать разницу и вести журнал, пока ты занимаешься другим."
                    },
                    fontSize = 13.sp, color = Pal.muted
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        if (running) {
                            Engine.stopSim(ctx)
                        } else if (Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(ctx, NOTIF_PERMISSION) != PackageManager.PERMISSION_GRANTED
                        ) {
                            launcher.launch(NOTIF_PERMISSION)
                        } else {
                            Engine.startSim(ctx)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (running) Pal.bad else Pal.ice,
                        contentColor = Pal.onIce
                    )
                ) {
                    Text(
                        if (running) "Остановить" else "Запустить",
                        fontSize = 16.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item {
            Panel {
                Row(Modifier.fillMaxWidth()) {
                    Stat("Сегодня", fmtSigned(pnlToday, 2) + " USDT", pnlColor(pnlToday), Modifier.weight(1f))
                    Stat("За всё время", fmtSigned(pnlTotal, 2) + " USDT", pnlColor(pnlTotal), Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth()) {
                    Stat("Сделок сегодня", todayTrades.size.toString(), Pal.text, Modifier.weight(1f))
                    Stat(
                        "Средняя сделка",
                        if (trades.isEmpty()) "нет" else fmtSigned(pnlTotal / trades.size, 3) + " USDT",
                        Pal.text, Modifier.weight(1f)
                    )
                }
            }
        }

        item { Text("По дням", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        item {
            Column(Modifier.fillMaxWidth()) {
                DayHeader()
                Spacer(Modifier.height(4.dp))
                Rule()
                if (days.isEmpty()) {
                    Hint("Пока пусто. Запусти симуляцию, и здесь появится статистика по дням.")
                } else {
                    for (d in days) DayLine(d)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Шансов: сколько проверок нашли пару выше порога. Это и есть ответ на вопрос, " +
                        "как часто такая разница вообще бывает.",
                    fontSize = 12.sp, color = Pal.muted
                )
            }
        }

        item {
            Panel {
                Text("Что симуляция не учитывает", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Pal.warn)
                Spacer(Modifier.height(6.dp))
                Text(
                    "• перенос денег между биржами: комиссии вывода и ожидание сети\n" +
                        "• остановки ввода и вывода монет\n" +
                        "• задержку между двумя ордерами: цена может уйти (для этого есть запас в настройках)\n" +
                        "• лимиты и особенности твоего аккаунта на биржах",
                    fontSize = 13.sp, color = Pal.muted
                )
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Журнал сделок", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Pill(trades.size.toString(), Pal.ice)
            }
        }
        if (trades.isEmpty()) {
            item {
                Hint(
                    "Сделок пока нет. Это нормально: разница выше порога бывает нечасто, " +
                        "и симуляция покажет, насколько."
                )
            }
        } else {
            items(trades.take(50), key = { it.ts.toString() + it.base + it.buy.name + it.sell.name }) {
                TradeRow(it)
            }
        }
        if (trades.isNotEmpty() || counters.isNotEmpty()) {
            item {
                TextButton(onClick = { confirmClear = true }) {
                    Text("Очистить журнал", color = Pal.bad)
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = Pal.slate2,
            title = { Text("Очистить журнал?") },
            text = { Text("Все виртуальные сделки и счётчики будут удалены.") },
            confirmButton = {
                TextButton(onClick = {
                    Journal.clear()
                    confirmClear = false
                }) { Text("Очистить", color = Pal.bad) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun DayHeader() {
    Row(Modifier.fillMaxWidth()) {
        Text("День", fontSize = 11.sp, color = Pal.muted, modifier = Modifier.weight(1.1f))
        Text("Проверок", fontSize = 11.sp, color = Pal.muted, modifier = Modifier.weight(1f))
        Text("Шансов", fontSize = 11.sp, color = Pal.muted, modifier = Modifier.weight(1f))
        Text("Сделок", fontSize = 11.sp, color = Pal.muted, modifier = Modifier.weight(1f))
        Text("Итог", fontSize = 11.sp, color = Pal.muted, modifier = Modifier.weight(1.2f))
    }
}

@Composable
private fun DayLine(d: DayRow) {
    val label = d.key.substring(8) + "." + d.key.substring(5, 7)
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, fontSize = 14.sp, modifier = Modifier.weight(1.1f))
        Text(d.cycles.toString(), fontSize = 14.sp, fontFamily = Mono, modifier = Modifier.weight(1f))
        Text(d.opps.toString(), fontSize = 14.sp, fontFamily = Mono, modifier = Modifier.weight(1f))
        Text(d.trades.toString(), fontSize = 14.sp, fontFamily = Mono, modifier = Modifier.weight(1f))
        Text(
            fmtSigned(d.pnl, 2), fontSize = 14.sp, fontFamily = Mono,
            fontWeight = FontWeight.SemiBold, color = pnlColor(d.pnl), modifier = Modifier.weight(1.2f)
        )
    }
}

@Composable
private fun TradeRow(t: Trade) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    t.base + ": " + t.buy.title + " → " + t.sell.title,
                    fontSize = 14.sp, fontWeight = FontWeight.Medium
                )
                Text(
                    fmtTime(t.ts, "dd.MM HH:mm:ss") + ", " + fmtNum(t.sizeUsdt) + " USDT",
                    fontSize = 12.sp, color = Pal.muted
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    fmtSigned(t.profitUsdt, 3) + " USDT", fontFamily = Mono, fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold, color = pnlColor(t.profitUsdt)
                )
                Text(fmtPct(t.pct, 3), fontFamily = Mono, fontSize = 12.sp, color = Pal.muted)
            }
        }
        Spacer(Modifier.height(8.dp))
        Rule()
    }
}
