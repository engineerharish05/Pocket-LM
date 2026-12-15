package com.engineerharish.pocketlm.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.engineerharish.pocketlm.engine.SamplingParams
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "settings")

data class AppSettings(
    val offlineOnly: Boolean = false,
    val readAloud: Boolean = false,
    val wifiOnlyDownloads: Boolean = false,
    val saveHistory: Boolean = true,
    val defaultModel: String? = null,
    val lastModel: String? = null,
)

/** Settings saved separately for each model file. */
/** A skill loaded from a web link: its text is added to the model's instructions while it is on. */
data class CustomSkill(val id: String, val name: String, val url: String, val content: String)

data class BenchRun(val model: String, val tokensPerSecond: Double, val time: Long)

data class LoraRef(val name: String, val enabled: Boolean = true, val strength: Float = 1f)

data class ModelSettings(
    val loras: List<LoraRef> = emptyList(),
    val systemPrompt: String = DEFAULT_PROMPT,
    val temperature: Float = 0.7f,
    val topP: Float = 0.9f,
    val topK: Int = 40,
    val repeatPenalty: Float = 1.1f,
    val maxTokens: Int = 512,
    val contextLength: Int = 2048,
    val threads: Int = defaultThreads(),
    val thinking: Boolean = true,
) {
    fun sampling() = SamplingParams(temperature, topP, topK, repeatPenalty, maxTokens)

    fun toJson(): String = JSONObject()
        .put("systemPrompt", systemPrompt)
        .put("temperature", temperature.toDouble())
        .put("topP", topP.toDouble())
        .put("topK", topK)
        .put("repeatPenalty", repeatPenalty.toDouble())
        .put("maxTokens", maxTokens)
        .put("contextLength", contextLength)
        .put("threads", threads)
        .put("thinking", thinking)
        .put("loras", org.json.JSONArray().apply { loras.forEach { put(JSONObject().put("name", it.name).put("on", it.enabled).put("s", it.strength.toDouble())) } })
        .toString()

    companion object {
        const val DEFAULT_PROMPT = "You are a helpful assistant. Give clear, short answers."
        val CONTEXT_OPTIONS = listOf(1024, 2048, 4096)

        fun defaultThreads(): Int = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)

        fun fromJson(json: String?): ModelSettings {
            if (json.isNullOrBlank()) return ModelSettings()
            return runCatching {
                val o = JSONObject(json)
                val d = ModelSettings()
                ModelSettings(
                    systemPrompt = o.optString("systemPrompt", d.systemPrompt),
                    temperature = o.optDouble("temperature", d.temperature.toDouble()).toFloat(),
                    topP = o.optDouble("topP", d.topP.toDouble()).toFloat(),
                    topK = o.optInt("topK", d.topK),
                    repeatPenalty = o.optDouble("repeatPenalty", d.repeatPenalty.toDouble()).toFloat(),
                    maxTokens = o.optInt("maxTokens", d.maxTokens),
                    contextLength = o.optInt("contextLength", d.contextLength),
                    threads = o.optInt("threads", d.threads),
                    thinking = o.optBoolean("thinking", d.thinking),
                    loras = o.optJSONArray("loras")?.let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let { LoraRef(it.getString("name"), it.optBoolean("on", true), it.optDouble("s", 1.0).toFloat()) } } } ?: emptyList(),
                )
            }.getOrDefault(ModelSettings())
        }
    }
}

class SettingsRepository(private val context: Context) {

    object Keys {
        val OFFLINE = booleanPreferencesKey("offline_only")
        val READ_ALOUD = booleanPreferencesKey("read_aloud")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_downloads")
        val SAVE_HISTORY = booleanPreferencesKey("save_history")
        val DEFAULT_MODEL = stringPreferencesKey("default_model")
        val LAST_MODEL = stringPreferencesKey("last_model")
        val SKILLS = stringPreferencesKey("skills")
        val BENCH = stringPreferencesKey("bench")
        val CUSTOM_SKILLS = stringPreferencesKey("custom_skills")
        val CHARACTERS = stringPreferencesKey("characters")
        val ACTIVE_CHARACTER = stringPreferencesKey("active_character")
        val ONBOARDED = booleanPreferencesKey("onboarded")
        fun model(fileName: String) = stringPreferencesKey("model:$fileName")
    }

    val app: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            offlineOnly = p[Keys.OFFLINE] ?: false,
            readAloud = p[Keys.READ_ALOUD] ?: false,
            wifiOnlyDownloads = p[Keys.WIFI_ONLY] ?: false,
            saveHistory = p[Keys.SAVE_HISTORY] ?: true,
            defaultModel = p[Keys.DEFAULT_MODEL]?.takeIf { it.isNotBlank() },
            lastModel = p[Keys.LAST_MODEL]?.takeIf { it.isNotBlank() },
        )
    }

    /** null is never emitted; the type is nullable only so screens can use null while loading. */
    val onboarded: Flow<Boolean?> = context.dataStore.data.map { it[Keys.ONBOARDED] ?: false }

    suspend fun clearAll() {
        // Switches and per-model settings go back to defaults. The person's own things are kept:
        // welcome-seen, characters, added web skills and saved benchmark scores.
        context.dataStore.edit {
            val seen = it[Keys.ONBOARDED]
            val chars = it[Keys.CHARACTERS]
            val active = it[Keys.ACTIVE_CHARACTER]
            val custom = it[Keys.CUSTOM_SKILLS]
            val bench = it[Keys.BENCH]
            it.clear()
            if (seen != null) it[Keys.ONBOARDED] = seen
            if (chars != null) it[Keys.CHARACTERS] = chars
            if (active != null) it[Keys.ACTIVE_CHARACTER] = active
            if (custom != null) it[Keys.CUSTOM_SKILLS] = custom
            if (bench != null) it[Keys.BENCH] = bench
        }
    }

    val skills: Flow<Set<String>> = context.dataStore.data.map { (it[Keys.SKILLS] ?: "datetime,calculator,phone").split(",").filter { s -> s.isNotBlank() }.toSet() }

    suspend fun setSkill(id: String, on: Boolean) {
        context.dataStore.edit { p ->
            val cur = (p[Keys.SKILLS] ?: "datetime,calculator,phone").split(",").filter { it.isNotBlank() }.toMutableSet()
            if (on) cur.add(id) else cur.remove(id)
            p[Keys.SKILLS] = cur.joinToString(",")
        }
    }

    val customSkills: Flow<List<CustomSkill>> = context.dataStore.data.map { p ->
        runCatching {
            val a = org.json.JSONArray(p[Keys.CUSTOM_SKILLS] ?: "[]")
            (0 until a.length()).map { a.getJSONObject(it).let { o -> CustomSkill(o.getString("id"), o.getString("name"), o.getString("url"), o.getString("content")) } }
        }.getOrDefault(emptyList())
    }

    suspend fun saveCustomSkills(list: List<CustomSkill>) {
        context.dataStore.edit { p ->
            p[Keys.CUSTOM_SKILLS] = org.json.JSONArray().apply {
                list.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("url", it.url).put("content", it.content)) }
            }.toString()
        }
    }

    val bench: Flow<List<BenchRun>> = context.dataStore.data.map { p ->
        runCatching {
            val a = org.json.JSONArray(p[Keys.BENCH] ?: "[]")
            (0 until a.length()).map { a.getJSONObject(it).let { o -> BenchRun(o.getString("m"), o.getDouble("t"), o.getLong("ts")) } }
        }.getOrDefault(emptyList())
    }

    suspend fun addBench(run: BenchRun) {
        context.dataStore.edit { p ->
            val cur = runCatching { org.json.JSONArray(p[Keys.BENCH] ?: "[]") }.getOrDefault(org.json.JSONArray())
            val list = (0 until cur.length()).map { cur.getJSONObject(it) }.takeLast(49) + JSONObject().put("m", run.model).put("t", run.tokensPerSecond).put("ts", run.time)
            p[Keys.BENCH] = org.json.JSONArray(list).toString()
        }
    }

    suspend fun clearBench() { context.dataStore.edit { it.remove(Keys.BENCH) } }

    val characters: Flow<List<Character>> = context.dataStore.data.map { charactersFromJson(it[Keys.CHARACTERS]) }
    val activeCharacterId: Flow<String?> = context.dataStore.data.map { it[Keys.ACTIVE_CHARACTER]?.takeIf { s -> s.isNotBlank() } }

    suspend fun saveCharacters(list: List<Character>) {
        context.dataStore.edit { it[Keys.CHARACTERS] = charactersToJson(list) }
    }

    suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        context.dataStore.edit { it[key] = value }
    }

    fun modelSettings(fileName: String): Flow<ModelSettings> =
        context.dataStore.data.map { ModelSettings.fromJson(it[Keys.model(fileName)]) }

    suspend fun saveModelSettings(fileName: String, settings: ModelSettings) {
        context.dataStore.edit { it[Keys.model(fileName)] = settings.toJson() }
    }

    suspend fun clearModelSettings(fileName: String) {
        context.dataStore.edit { it.remove(Keys.model(fileName)) }
    }
}
