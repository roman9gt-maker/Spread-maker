package com.roman.arbiwatch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        Engine.ensureStarted(this)
        setContent {
            ArbiTheme {
                Surface(Modifier.fillMaxSize(), color = Pal.night, contentColor = Pal.text) {
                    App()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        Engine.visible.value = true
    }

    override fun onStop() {
        super.onStop()
        Engine.visible.value = false
    }
}
