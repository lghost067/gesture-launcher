package com.victor.gesturelauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.victor.gesturelauncher.ui.LauncherScreen
import com.victor.gesturelauncher.ui.theme.GestureLauncherTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GestureLauncherTheme {
                LauncherScreen()
            }
        }
    }
}
