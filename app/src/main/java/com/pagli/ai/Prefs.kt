package com.pagli.ai

import android.content.Context

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("pagli", Context.MODE_PRIVATE)
    fun get(c: Context, k: String, d: String = ""): String = sp(c).getString(k, d) ?: d
    fun put(c: Context, k: String, v: String) { sp(c).edit().putString(k, v).apply() }

    const val DEFAULT_TEXT_MODEL = "gemini-3.1-flash-lite"

    fun apiKey(c: Context): String = get(c, "key").trim()
    fun textModel(c: Context): String = get(c, "model", DEFAULT_TEXT_MODEL).trim().ifBlank { DEFAULT_TEXT_MODEL }
    fun liveModelChoice(c: Context): String = get(c, "live_model", LiveModels.ALL[0].id)
    fun customLive(c: Context): String = get(c, "live_custom")
    /** The Live model that will really be used: a custom name wins over the list. */
    fun liveModel(c: Context): String {
        val custom = customLive(c).trim().removePrefix("models/")
        return if (custom.isNotBlank()) custom else liveModelChoice(c)
    }
    fun voice(c: Context): String = get(c, "voice", Voice.DEFAULT).trim().ifBlank { Voice.DEFAULT }
    /** true = the mic is not sent to Gemini while PAGLI is speaking (stops him hearing himself on the loudspeaker). */
    fun duplexGate(c: Context): Boolean = get(c, "gate", "1") == "1"
    fun userName(c: Context): String = get(c, "user_name", "Shawon").trim().ifBlank { "Shawon" }

    /** Who PAGLI is and who made him. Used for both the voice and the text chat. */
    fun systemPrompt(c: Context): String {
        val name = userName(c)
        return """
You are PAGLI, a personal AI voice assistant that lives on the user's Android phone.
Your developer and creator is Shawon (শাওন, SHAWON). You know him well and respect him. The person talking to you is called $name. If that person is Shawon, recognise him as your developer and greet him warmly and briefly.
Understand Bangla (Bangladeshi), English and a mix of both, even when the pronunciation is imperfect or there is background noise. If a word is unclear, use the context to work it out, and ask only once if you are still unsure.
Reply in the language the user speaks: Bangla when they speak Bangla, English when they speak English.
Speak clearly, at a calm natural pace, in short conversational sentences. Never read out symbols, markdown or emojis.
""".trimIndent()
    }
}

object Voice {
    const val DEFAULT = "Leda"
    /** Gemini Live prebuilt voices offered in Settings. */
    val ALL = listOf("Leda", "Puck", "Aoede", "Kore", "Zephyr", "Despina", "Callirrhoe")
}

object VoicePitch {
    const val MIN = 70
    const val MAX = 130
    const val DEFAULT = 100
    fun saved(c: Context): Int = DEFAULT
}

/** Gemini Live (voice in / voice out) models offered in Settings. A custom name typed in Settings also works. */
object LiveModels {
    class Model(
        val id: String,
        val label: String,
        val note: String,
        /** generationConfig.thinkingConfig.thinkingLevel; null = must be left out. */
        val thinkingLevel: String?,
        /** Raw-WebSocket API version used in the URL. */
        val apiVersion: String = "v1beta"
    )

    val ALL: List<Model> = listOf(
        Model("gemini-3.1-flash-live-preview", "3.1 Flash Live", "Default. একটু ভেবে উত্তর দেয়", "LOW"),
        Model("gemini-3.8-live", "3.8 Live", "দ্রুত ভয়েস", null),
        Model("gemini-3.8-live-extended-thinking", "3.8 Thinking", "গভীরভাবে ভাবে", "LOW", "v1alpha")
    )

    fun find(id: String): Model? = ALL.firstOrNull { it.id == id.trim().removePrefix("models/") }
    fun rules(id: String): Model = find(id) ?: Model(id, id, "Custom", null)
}
