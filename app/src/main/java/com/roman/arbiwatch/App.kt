package com.roman.arbiwatch

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.sp

@Composable
fun App() {
    var tab by remember { mutableStateOf(0) }
    val running by Engine.simRunning.collectAsState()
    val cfg by AppSettings.config.collectAsState()
    val view = LocalView.current

    DisposableEffect(running, cfg.keepScreenOn) {
        view.keepScreenOn = running && cfg.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    Scaffold(
        containerColor = Pal.night,
        bottomBar = { NavBar(tab) { tab = it } }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> SpreadsScreen()
                1 -> FundingScreen()
                2 -> SimScreen()
                else -> SettingsScreen()
            }
        }
    }
}

@Composable
private fun NavBar(selected: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        "⇄" to "Спреды",
        "%" to "Funding",
        "▶" to "Симуляция",
        "⚙\uFE0E" to "Настройки"
    )
    NavigationBar(containerColor = Pal.slate) {
        items.forEachIndexed { i, item ->
            NavigationBarItem(
                selected = selected == i,
                onClick = { onSelect(i) },
                icon = { Text(item.first, fontSize = 20.sp) },
                label = { Text(item.second, fontSize = 11.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Pal.ice,
                    selectedTextColor = Pal.ice,
                    unselectedIconColor = Pal.muted,
                    unselectedTextColor = Pal.muted,
                    indicatorColor = Pal.ice.copy(alpha = 0.14f)
                )
            )
        }
    }
}
