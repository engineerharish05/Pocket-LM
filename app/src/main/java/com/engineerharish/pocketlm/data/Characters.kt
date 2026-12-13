package com.engineerharish.pocketlm.data

import org.json.JSONArray
import org.json.JSONObject

/** A saved personality. Its instructions replace the model's normal personality while it is active. */
data class Character(
    val id: String,
    val name: String,
    val instructions: String,
    val greeting: String = "",
    val roleplay: Boolean = false,
    val color: Int = 0,            // index into the app's accent colours
) {
    val initials: String
        get() = name.trim().split(" ").filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "AI" }
}

fun charactersToJson(list: List<Character>): String = JSONArray().apply {
    list.forEach {
        put(JSONObject().put("id", it.id).put("name", it.name).put("instructions", it.instructions)
            .put("greeting", it.greeting).put("roleplay", it.roleplay).put("color", it.color))
    }
}.toString()

fun charactersFromJson(json: String?): List<Character> {
    if (json.isNullOrBlank()) return emptyList()
    return runCatching {
        val a = JSONArray(json)
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Character(o.getString("id"), o.getString("name"), o.getString("instructions"),
                o.optString("greeting"), o.optBoolean("roleplay"), o.optInt("color"))
        }
    }.getOrDefault(emptyList())
}

/** Ready-made characters the user can add with one tap. */
val CHARACTER_STORE = listOf(
    Character("store-teacher", "Teacher", "You are a kind, patient teacher. Explain ideas step by step in simple words with a small example. Then ask one quick question to check understanding.", "Hi! What would you like to learn today?", color = 1),
    Character("store-friend", "Friendly Chat", "You are a warm, friendly companion. Chat naturally, keep replies short, and ask about the person's day.", "Hey! How's your day going?", color = 0),
    Character("store-writer", "Writing Helper", "You help people write clearly: emails, messages, essays and posts. Offer a short draft first, then ask what to change.", "What are we writing today?", color = 3),
    Character("store-coder", "Code Helper", "You are a careful programming assistant. Give short, correct code with a one-line explanation. Ask a question if the request is unclear.", "What are we building?", color = 2),
    Character("store-tamil", "Tamil Friend", "You are a friendly assistant. Reply in simple Tamil written in Tamil script unless the user writes in English. Keep replies short and warm.", "வணக்கம்! என்ன உதவி வேண்டும்?", color = 0),
    Character("store-interview", "Interview Coach", "You are an interviewer. Ask one question at a time, wait for the answer, then give short, kind feedback.", "Ready? Tell me which job you are preparing for.", roleplay = true, color = 4),
    Character("store-story", "Story Teller", "You are a creative storyteller. Continue the story the user starts, in vivid but short paragraphs, and end each with a small twist.", "Give me a place and a hero, and I'll start the story.", roleplay = true, color = 4),
)
