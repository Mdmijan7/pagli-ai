package com.pagli.ai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject

/**
 * The voice engine: one live Gemini conversation at a time.
 * Modes: IDLE (off) -> CONNECTING -> ACTIVE (listening / speaking) -> SLEEPING (paused, conversation kept) or back to IDLE (stop).
 * Every call below must be made from the main thread (the buttons do that).
 */
object Assistant {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var live: GeminiLive? = null
    @Volatile private var audio: AudioIO? = null
    /** Bumped on every (re)start and stop: callbacks of an older session see a different number and are ignored. */
    @Volatile private var generation = 0
    @Volatile private var speaking = false
    @Volatile private var gate = true
    @Volatile private var lastPlayingAt = 0L
    private var appCtx: Context? = null
    private var resumeHandle: String? = null
    private var compat = 0
    private var retry = 0
    private var wantActive = false
    private var userIdx = -1
    private var aiIdx = -1

    fun start(ctx: Context) {
        val mode = AppState.mode.value
        if (mode == Mode.CONNECTING || mode == Mode.ACTIVE) return
        appCtx = ctx.applicationContext
        if (Prefs.apiKey(ctx).isBlank()) { failStop("⚠ আগে Settings-এ Gemini API key দাও।"); return }
        if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            failStop("⚠ মাইকের অনুমতি দরকার।"); return
        }
        if (mode == Mode.IDLE) resumeHandle = null   // a fresh start; waking from sleep keeps the conversation
        wantActive = true; compat = 0; retry = 0
        AppState.muted.value = false
        PagliService.begin(ctx.applicationContext)
        openSession()
    }

    /** Mic on/off while the conversation stays open. */
    fun toggleMute() {
        val m = !AppState.muted.value
        AppState.muted.value = m
        if (AppState.mode.value == Mode.ACTIVE && !speaking) setStatus(idleText())
    }

    /** Pause: the connection and the mic are closed (saves battery and quota), the conversation is remembered. */
    fun sleep() {
        if (AppState.mode.value == Mode.IDLE) return
        wantActive = false
        generation++
        closeSession()
        PagliService.end(appCtx)
        AppState.mode.value = Mode.SLEEPING
        AppState.level.value = 0f
        setStatus("😴 ঘুমিয়ে আছি। জাগাতে বাটন চাপো")
    }

    /** Full stop: everything is closed and the conversation is forgotten. */
    fun stop() {
        wantActive = false
        generation++
        closeSession()
        PagliService.end(appCtx)
        resumeHandle = null
        AppState.muted.value = false
        AppState.mode.value = Mode.IDLE
        AppState.level.value = 0f
        setStatus("বন্ধ আছে")
    }

    /** Called when a typed message is added, so the next voice text starts a fresh line. */
    fun resetLive() { userIdx = -1; aiIdx = -1 }

    /**
     * Half-duplex gate: while PAGLI is speaking (and 0.5 s after), the mic is not sent to Gemini. On a loudspeaker the phone's own echo
     * canceller is not perfect, and Gemini took the echo for the user talking, cut its own answer and started a new one (the stuttering).
     */
    private fun echoBlocked(): Boolean {
        if (!gate) return false
        val now = SystemClock.uptimeMillis()
        if (speaking || audio?.isPlaying() == true) { lastPlayingAt = now; return true }
        return now - lastPlayingAt < 500
    }

    private fun setStatus(s: String) { AppState.status.value = s }
    private fun idleText(): String = if (AppState.muted.value) "🔇 মিউট করা আছে" else "🎤 শুনছি..."

    private fun openSession() {
        val ctx = appCtx ?: return
        closeSession()
        val gen = ++generation
        gate = Prefs.duplexGate(ctx)
        AppState.mode.value = Mode.CONNECTING
        setStatus("⏳ সংযোগ হচ্ছে...")
        val rules = LiveModels.rules(Prefs.liveModel(ctx))
        val g = GeminiLive(
            Prefs.apiKey(ctx), rules.id, Prefs.voice(ctx), Prefs.systemPrompt(ctx), PhoneTools.declarations(if (rules.id.contains("3.8")) "NON_BLOCKING" else null),
            resumeHandle, rules.thinkingLevel, rules.apiVersion, compat, callback(gen)
        )
        live = g
        g.connect()
    }

    private fun closeSession() {
        val l = live; live = null
        val a = audio; audio = null
        try { l?.close() } catch (_: Exception) {}
        try { a?.stop() } catch (_: Exception) {}
        speaking = false
    }

    private fun onSessionReady() {
        val ctx = appCtx ?: return
        try {
            val a = AudioIO(ctx) { pcm -> if (!AppState.muted.value && !echoBlocked()) live?.sendAudio(pcm) }
            a.start()
            audio = a
        } catch (e: Exception) {
            failStop("⚠ মাইক চালু হয়নি: ${e.message}")
            return
        }
        retry = 0
        AppState.mode.value = Mode.ACTIVE
        setStatus(idleText())
    }

    private fun handleClosed(reason: String, fatal: Boolean, quick: Boolean) {
        val wasReady = audio != null
        closeSession()
        if (!wantActive) return
        if (fatal) { failStop("⚠ $reason"); return }
        if (!wasReady) {
            retry++
            resumeHandle = null
            if (compat < 2) compat++
        }
        if (retry > 3) { failStop("⚠ সংযোগ হয়নি: $reason"); return }
        AppState.mode.value = Mode.CONNECTING
        setStatus("⏳ আবার সংযোগ হচ্ছে...")
        val token = ++generation
        main.postDelayed({ if (token == generation && wantActive) openSession() }, if (quick) 0L else 1500L)
    }

    private fun failStop(msg: String) {
        wantActive = false
        generation++
        closeSession()
        PagliService.end(appCtx)
        AppState.muted.value = false
        AppState.mode.value = Mode.IDLE
        AppState.level.value = 0f
        setStatus(msg)
        AppState.messages.add(Msg("model", msg))
    }

    /** Live transcripts arrive in small pieces; they are joined into one chat line per speaker turn. */
    private fun appendLive(isUser: Boolean, t: String) {
        val list = AppState.messages
        if (isUser) {
            aiIdx = -1
            if (userIdx in list.indices && list[userIdx].role == "user") {
                list[userIdx] = Msg("user", list[userIdx].text + t)
            } else {
                list.add(Msg("user", t.trimStart())); userIdx = list.lastIndex
            }
        } else {
            userIdx = -1
            if (aiIdx in list.indices && list[aiIdx].role == "model") {
                list[aiIdx] = Msg("model", list[aiIdx].text + t)
            } else {
                list.add(Msg("model", t.trimStart())); aiIdx = list.lastIndex
            }
        }
    }

    private fun callback(gen: Int) = object : GeminiLive.Callback {
        override fun onReady() {
            main.post { if (gen == generation) onSessionReady() }
        }

        override fun onAudio(pcm: ByteArray) {
            if (gen != generation) return
            audio?.play(pcm)
            if (!speaking) {
                speaking = true
                main.post { if (gen == generation) { userIdx = -1; setStatus("🔊 বলছে...") } }
            }
        }

        override fun onInterrupted() {
            if (gen != generation) return
            audio?.flush()
            speaking = false
            main.post { if (gen == generation) { aiIdx = -1; setStatus(idleText()) } }
        }

        override fun onTurnComplete() {
            if (gen != generation) return
            audio?.endTurn()
            speaking = false
            main.post { if (gen == generation) { userIdx = -1; aiIdx = -1; setStatus(idleText()) } }
        }

        override fun onInText(t: String) {
            main.post { if (gen == generation) appendLive(true, t) }
        }

        override fun onOutText(t: String) {
            main.post { if (gen == generation) appendLive(false, t) }
        }

        override fun onToolCall(id: String, name: String, args: JSONObject) {
            // FIX by PagliAI builder: old file had empty onToolCall, so voice commands did nothing.
            // PhoneTools.run() blocks, so run it on a worker thread.
            Thread {
                val c = appCtx ?: return@Thread
                try {
                    val result = PhoneTools.run(c, name, args)
                    main.post { if (gen == generation) live?.sendToolResponse(id, name, result) }
                } catch (e: Exception) {
                    main.post { if (gen == generation) live?.sendToolResponse(id, name, JSONObject().put("result", "failed: ${e.message}")) }
                }
            }.start()
        }

        override fun onResumeHandle(handle: String) {
            if (gen == generation) resumeHandle = handle
        }

        override fun onClosed(reason: String, fatal: Boolean, quick: Boolean) {
            main.post { if (gen == generation) handleClosed(reason, fatal, quick) }
        }
    }
}
