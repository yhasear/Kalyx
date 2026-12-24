package com.kalyx.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kalyx.app.navigation.KalyxNavGraph
import com.kalyx.app.ui.theme.KalyxTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KalyxTheme {
                KalyxNavGraph()
            }
        }
    }
}
