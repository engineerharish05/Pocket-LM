package com.engineerharish.pocketlm

import android.app.Application
import android.content.Context
import com.engineerharish.pocketlm.data.ModelRepository
import com.engineerharish.pocketlm.data.ModelSession
import com.engineerharish.pocketlm.data.SettingsRepository
import com.engineerharish.pocketlm.data.Speaker
import com.engineerharish.pocketlm.engine.LlamaEngine

class PocketLmApp : Application() {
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

val Application.container: AppContainer get() = (this as PocketLmApp).container
