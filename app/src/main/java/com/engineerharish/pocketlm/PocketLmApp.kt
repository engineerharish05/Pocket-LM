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
        com.engineerharish.pocketlm.data.CrashLog.install(filesDir)
        container = AppContainer(this)
    }
}

/** Simple hand-made dependency container: one of each for the whole app. */
class AppContainer(context: Context) {
    val engine = LlamaEngine()
    val models = ModelRepository(context)
    val settings = SettingsRepository(context)
    val session = ModelSession(engine, settings, context)
    val speaker = Speaker(context)
    val chats = com.engineerharish.pocketlm.data.ChatStore(context)
    /** Asks the chat page to start a new chat or open a saved one (from the side menu or history page). */
    val chatRequest = kotlinx.coroutines.flow.MutableStateFlow<com.engineerharish.pocketlm.data.ChatRequest?>(null)
    /** Text another screen wants placed in the chat box (e.g. from Audio Scribe). */
    /** Changes every time the app is opened, so the home screen greets differently each time. */
    val homeSeed = kotlinx.coroutines.flow.MutableStateFlow(kotlin.random.Random.nextInt(0, 100_000))
    val draftInbox = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
}

val Application.container: AppContainer get() = (this as PocketLmApp).container
