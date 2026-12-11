package com.engineerharish.openpocket

import android.app.Application
import android.content.Context
import com.engineerharish.openpocket.data.ModelRepository
import com.engineerharish.openpocket.data.ModelSession
import com.engineerharish.openpocket.data.SettingsRepository
import com.engineerharish.openpocket.data.Speaker
import com.engineerharish.openpocket.engine.LlamaEngine

class OpenPocketApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** Simple hand-made dependency container: one of each for the whole app. */
class AppContainer(context: Context) {
    val engine = LlamaEngine()
    val models = ModelRepository(context)
    val settings = SettingsRepository(context)
    val session = ModelSession(engine, settings)
    val speaker = Speaker(context)
}

val Application.container: AppContainer get() = (this as OpenPocketApp).container
