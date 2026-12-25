package com.aee.mokacam

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import com.aee.mokacam.app.MokacamApplication
import com.aee.mokacam.ui.LocalAppContainer
import com.aee.mokacam.ui.MokacamApp
import com.aee.mokacam.ui.theme.MokacamTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        val container = (application as MokacamApplication).container
        setContent {
            CompositionLocalProvider(LocalAppContainer provides container) {
                MokacamTheme {
                    MokacamApp()
                }
            }
        }
    }
}
