package com.roman.arbiwatch

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsScreen() {
    val cfg by AppSettings.config.collectAsState()
    val ctx = LocalContext.current
    var watch by remember { mutableStateOf(cfg.watchlist) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        ScreenHeader("Настройки", "Применяются сразу")

        Section("Сделка в симуляции") {
            NumField("Размер сделки, USDT", cfg.tradeUsdt) { v -> AppSettings.edit { it.copy(tradeUsdt = v) } }
            Note("Пары, у которых в стакане меньше этой суммы, в список не попадают.")
        }

        Section("Комиссия тейкера, %") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("Binance", cfg.feeBinance, Modifier.weight(1f)) { v -> AppSettings.edit { it.copy(feeBinance = v) } }
                NumField("OKX", cfg.feeOkx, Modifier.weight(1f)) { v -> AppSettings.edit { it.copy(feeOkx = v) } }
                NumField("Bybit", cfg.feeBybit, Modifier.weight(1f)) { v -> AppSettings.edit { it.copy(feeBybit = v) } }
            }
            Note("Поставь свой тариф: скидка за BNB или OKB и VIP-уровень меняют комиссию. Актуальные цифры смотри в приложении биржи.")
        }

        Section("Реалистичность") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("Запас, %", cfg.slipPct, Modifier.weight(1f)) { v -> AppSettings.edit { it.copy(slipPct = v) } }
                NumField("Мин. прибыль, %", cfg.minNetPct, Modifier.weight(1f)) { v -> AppSettings.edit { it.copy(minNetPct = v) } }
            }
            NumField("Пауза на одну пару, с", cfg.cooldownSec) { v -> AppSettings.edit { it.copy(cooldownSec = v) } }
            Note("Запас покрывает проскальзывание и перенос денег между биржами. Сделка записывается, только если после комиссий и запаса остаётся не меньше минимальной прибыли.")
        }

        Section("Фильтры и частота") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("Отсечь разницу выше, %", cfg.maxGrossPct, Modifier.weight(1f)) { v -> AppSettings.edit { it.copy(maxGrossPct = v) } }
                NumField("Проверка, каждые с", cfg.intervalSec, Modifier.weight(1f)) { v -> AppSettings.edit { it.copy(intervalSec = if (v < 1.0) 1.0 else v) } }
            }
            Note("Огромная разница почти всегда ошибка: разные монеты с одним тикером или остановленный ввод и вывод.")
        }

        Section("Избранные монеты") {
            OutlinedTextField(
                value = watch,
                onValueChange = { t ->
                    watch = t
                    AppSettings.edit { it.copy(watchlist = t) }
                },
                label = { Text("Тикеры через запятую") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors()
            )
            Note("Для вкладки Funding и фильтра «Избранные» на экране спредов.")
        }

        Section("Экран и фон") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Не гасить экран во время симуляции", fontSize = 14.sp)
                    Note("Самый надёжный способ, чтобы Android не усыпил приложение.")
                }
                Switch(
                    checked = cfg.keepScreenOn,
                    onCheckedChange = { v -> AppSettings.edit { it.copy(keepScreenOn = v) } },
                    colors = SwitchDefaults.colors(checkedTrackColor = Pal.ice, checkedThumbColor = Pal.onIce)
                )
            }
            Button(
                onClick = {
                    try {
                        ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    } catch (e: Exception) {
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Pal.slate2, contentColor = Pal.text)
            ) {
                Text("Настройки экономии батареи")
            }
            Note("Найди ArbiWatch в списке и выбери «Не ограничивать» или «Не оптимизировать».")
        }

        Note("Данные берутся из публичных API бирж. Ключи и аккаунты не нужны, ничего не покупается.")
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Pal.ice,
    unfocusedBorderColor = Pal.line,
    focusedLabelColor = Pal.ice,
    unfocusedLabelColor = Pal.muted,
    cursorColor = Pal.ice
)

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun Note(text: String) {
    Text(text, fontSize = 12.sp, color = Pal.muted)
}

@Composable
private fun NumField(
    label: String,
    value: Double,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onChange: (Double) -> Unit
) {
    var text by remember { mutableStateOf(fmtNum(value)) }
    OutlinedTextField(
        value = text,
        onValueChange = { t ->
            text = t
            val v = t.replace(',', '.').toDoubleOrNull()
            if (v != null && v >= 0) onChange(v)
        },
        label = { Text(label, maxLines = 1, fontSize = 12.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
        colors = fieldColors()
    )
}
