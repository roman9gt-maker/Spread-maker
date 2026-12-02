package com.roman.arbiwatch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
fun FundingScreen() {
    val rows by Engine.funding.collectAsState()

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { ScreenHeader("Funding", "Ставки финансирования бессрочных фьючерсов USDT") }
        item {
            Panel {
                Text("Как это читать", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Если ставка положительная, лонги платят шортам, если отрицательная, наоборот. " +
                        "Схема «спот плюс шорт»: покупаешь монету на споте и открываешь шорт на такую же сумму на фьючерсе. " +
                        "Цена почти не влияет на результат, а ставку ты получаешь за каждый период. " +
                        "Не забудь про комиссии на входе и выходе и про риск ликвидации шорта при резком росте цены.",
                    fontSize = 13.sp, color = Pal.muted
                )
            }
        }
        if (rows.isEmpty()) {
            item { Hint("Загружаю ставки… Список монет меняется в настройках.") }
        } else {
            items(rows, key = { it.base }) { FundingRowView(it) }
            item {
                Text(
                    "* Годовые считаются как ставка × 3 выплаты в день × 365. Это допущение: у части монет выплаты чаще, " +
                        "а сама ставка меняется каждый период.",
                    fontSize = 11.sp, color = Pal.muted
                )
            }
        }
    }
}

@Composable
private fun FundingRowView(row: FundingRow) {
    val best = row.rates.entries.maxByOrNull { it.value.rate }
    val hi = best?.value?.rate ?: 0.0
    val lo = row.rates.values.minOfOrNull { it.rate } ?: 0.0
    val next = row.rates.values.map { it.nextTime }.filter { it > 0 }.minOrNull()

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(row.base, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text("/USDT", fontSize = 12.sp, color = Pal.muted)
            Spacer(Modifier.weight(1f))
            if (next != null) Pill("выплата в " + fmtTime(next, "HH:mm"), Pal.muted)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            for (ex in Ex.values()) {
                val fr = row.rates[ex]
                Column(Modifier.weight(1f)) {
                    ExTag(ex)
                    Spacer(Modifier.height(3.dp))
                    if (fr == null) {
                        Text("нет данных", color = Pal.muted, fontSize = 13.sp)
                    } else {
                        val c = if (fr.rate > 0) Pal.good else if (fr.rate < 0) Pal.bad else Pal.text
                        Text(
                            fmtPct(fr.rate * 100, 4), fontFamily = Mono, fontSize = 15.sp,
                            fontWeight = FontWeight.Bold, color = c
                        )
                    }
                }
            }
        }
        if (best != null) {
            Spacer(Modifier.height(6.dp))
            val annual = String.format(Locale.US, "%+.1f", hi * 3 * 365 * 100)
            val spread = if (row.rates.size > 1) ". Разброс между биржами " + fmtPlain((hi - lo) * 100, 4) else ""
            Text(
                "Лучшая ставка для шорта: " + best.key.title + ", примерно " + annual + "% годовых*" + spread,
                fontSize = 12.sp, color = Pal.muted
            )
        }
        Spacer(Modifier.height(10.dp))
        Rule()
    }
}
