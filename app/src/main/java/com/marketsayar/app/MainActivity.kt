package com.marketsayar.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.marketsayar.app.ui.MainScreen
import com.marketsayar.app.ui.theme.MarketSayarTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MarketSayarTheme {
                MainScreen()
            }
        }
    }
}
