package com.engineerharish.pocketlm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.engineerharish.pocketlm.ui.AppRoot
import com.engineerharish.pocketlm.ui.theme.Neo
import com.engineerharish.pocketlm.ui.theme.PocketLmTheme

class MainActivity : ComponentActivity() {
    override fun onStart() {
        super.onStart()
        // Each time the app is opened (or brought back), pick a new home greeting.
        application.container.homeSeed.value = kotlin.random.Random.nextInt(0, 100_000)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        val bar = SystemBarStyle.light(Neo.Page.toArgb(), Neo.Page.toArgb())
        enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
        super.onCreate(savedInstanceState)
        setContent {
            PocketLmTheme {
                AppRoot()
            }
        }
    }
}
