package com.engineerharish.openpocket

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import com.engineerharish.openpocket.ui.AppRoot
import com.engineerharish.openpocket.ui.theme.Neo
import com.engineerharish.openpocket.ui.theme.OpenPocketTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val bar = SystemBarStyle.light(Neo.Page.toArgb(), Neo.Page.toArgb())
        enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
        super.onCreate(savedInstanceState)
        setContent {
            OpenPocketTheme {
                AppRoot()
            }
        }
    }
}
