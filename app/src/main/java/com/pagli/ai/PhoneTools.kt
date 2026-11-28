package com.pagli.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/** The phone-control tools PAGLI can call by voice. run() blocks, so it must be called from a worker thread. */
object PhoneTools {
    @Volatile private var lastCopied: String? = null

    private const val NO_SERVICE =
        "Accessibility is OFF, so the screen cannot be read or touched. Tell the user to turn PAGLI on in Settings > Accessibility " +
            "(PAGLI Settings has a button for it). Opening apps, web search and settings pages still work."

    private val NEEDS_SERVICE = setOf(
        "get_screen", "tap", "long_press", "swipe", "scroll", "click_text", "type_text", "press_key", "copy_text", "paste_text"
    )

    private fun fn(
        name: String, desc: String, behavior: String?,
        props: Map<String, Pair<String, String>>, req: List<String>
    ): JSONObject {
        val o = JSONObject().put("name", name).put("description", desc)
        // 3.8 Live runs tools asynchronously unless told BLOCKING; the 3.8 Thinking model only accepts NON_BLOCKING;
        // 3.1 Flash Live has no async mode, so it gets no "behavior" field at all.
        if (behavior != null) o.put("behavior", behavior)
        if (props.isNotEmpty()) {
            val p = JSONObject()
            for ((k, v) in props) p.put(k, JSONObject().put("type", v.first).put("description", v.second))
            o.put("parameters", JSONObject().put("type", "OBJECT").put("properties", p).put("required", JSONArray(req)))
        }
        return o
    }

    fun declarations(behavior: String?): JSONArray {
        fun f(name: String, desc: String, props: Map<String, Pair<String, String>> = emptyMap(), req: List<String> = emptyList()) =
            fn(name, desc, behavior, props, req)
        val xy = mapOf("x" to ("NUMBER" to "x pixel"), "y" to ("NUMBER" to "y pixel"))
        return JSONArray()
            .put(f("get_screen", "Read what is on the phone screen right now: a list of elements with their tap coordinates [x,y]. Call it before tapping and after every action to check the result."))
            .put(f("tap", "Tap at pixel coordinates taken from get_screen.", xy, listOf("x", "y")))
            .put(f("long_press", "Long-press at pixel coordinates.", xy, listOf("x", "y")))
            .put(f("swipe", "Swipe between two points.", mapOf(
                "x1" to ("NUMBER" to "start x"), "y1" to ("NUMBER" to "start y"),
                "x2" to ("NUMBER" to "end x"), "y2" to ("NUMBER" to "end y"),
                "duration_ms" to ("NUMBER" to "duration, default 300")), listOf("x1", "y1", "x2", "y2")))
            .put(f("scroll", "Scroll the page. direction: down = see content further down, up, left, right.",
                mapOf("direction" to ("STRING" to "down|up|left|right")), listOf("direction")))
            .put(f("click_text", "Tap the on-screen element whose text or description matches. Easier than coordinates when the label is known.",
                mapOf("text" to ("STRING" to "visible text or content description")), listOf("text")))
            .put(f("type_text", "Type into the focused text field (or the first one on screen). Never for passwords.", mapOf(
                "text" to ("STRING" to "text to type"),
                "replace" to ("BOOLEAN" to "true to replace the existing text")), listOf("text")))
            .put(f("press_key", "System key: back, home, recents, notifications, quick_settings, enter (enter = submit a search).",
                mapOf("key" to ("STRING" to "key name")), listOf("key")))
            .put(f("open_app", "Open an installed app by its name (as shown under the app icon).",
                mapOf("name" to ("STRING" to "app name")), listOf("name")))
            .put(f("open_url", "Open a web link in the browser.", mapOf("url" to ("STRING" to "https url")), listOf("url")))
            .put(f("web_search", "Search Google in the browser.", mapOf("query" to ("STRING" to "what to search for")), listOf("query")))
            .put(f("youtube_search", "Open YouTube with the results of a search.", mapOf("query" to ("STRING" to "what to search for")), listOf("query")))
            .put(f("open_settings", "Open a page of the phone Settings app: wifi, bluetooth, display, sound, battery, apps, location, accessibility, airplane, security, storage, nfc, date, privacy, or main.",
                mapOf("page" to ("STRING" to "page name")), listOf("page")))
            .put(f("wait", "Wait for the screen to load.", mapOf("ms" to ("NUMBER" to "milliseconds, max 5000")), listOf("ms")))
            .put(f("copy_text", "Copy text from the screen into the clipboard and return it. source: focused (the text field in focus), match (the on-screen text block containing 'query'), or screen (all visible text).",
                mapOf("source" to ("STRING" to "focused|match|screen"), "query" to ("STRING" to "phrase inside the block to copy, for source=match")), listOf("source")))
            .put(f("paste_text", "Paste the clipboard into the focused (or first) text field."))
            .put(f("clipboard_set", "Put text on the clipboard.", mapOf("text" to ("STRING" to "text to copy")), listOf("text")))
    }

    private fun ok(msg: String = "ok") = JSONObject().put("result", msg)
    private fun err(msg: String) = JSONObject().put("error", msg)

    fun run(ctx: Context, name: String, a: JSONObject): JSONObject {
        val svc = PagliAccessibilityService.inst
        if (name in NEEDS_SERVICE && svc == null) return err(NO_SERVICE)
        val go = svc ?: PagliAccessibilityService.inst   // only used when the tool needs it (checked above)
        return when (name) {
            "get_screen" -> { go!!.awaitStable(); ok(go.dumpScreen(70)) }
            "tap" -> {
                val r = go!!.tap(a.optDouble("x").toFloat(), a.optDouble("y").toFloat())
                go.awaitStable()
                if (r) ok("tapped. Call get_screen to check the result.") else err("the tap did not go through")
            }
            "long_press" -> {
                val r = go!!.longPress(a.optDouble("x").toFloat(), a.optDouble("y").toFloat())
                go.awaitStable()
                if (r) ok("long-pressed") else err("the long press did not go through")
            }
            "swipe" -> {
                val r = go!!.swipe(
                    a.optDouble("x1").toFloat(), a.optDouble("y1").toFloat(),
                    a.optDouble("x2").toFloat(), a.optDouble("y2").toFloat(),
                    a.optLong("duration_ms", 300L).coerceIn(50L, 3000L)
                )
                go.awaitStable()
                if (r) ok("swiped") else err("the swipe did not go through")
            }
            "scroll" -> {
                val r = go!!.scroll(a.optString("direction"))
                go.awaitStable()
                if (r) ok("scrolled. Call get_screen to see the new content.") else err("scroll failed (direction must be down, up, left or right)")
            }
            "click_text" -> {
                val t = a.optString("text")
                val r = go!!.clickText(t)
                go.awaitStable()
                if (r) ok("tapped \"$t\". Call get_screen to check the result.")
                else err("nothing on screen matches \"$t\". Call get_screen and use its exact wording or coordinates.")
            }
            "type_text" -> {
                val r = go!!.typeText(a.optString("text"), a.optBoolean("replace", false))
                go.awaitStable(200, 1500)
                if (r == "ok") ok("typed") else err(r)
            }
            "press_key" -> {
                val k = a.optString("key")
                val r = go!!.key(k)
                go.awaitStable()
                if (r) ok("pressed $k") else err("could not press \"$k\" (allowed: back, home, recents, notifications, quick_settings, enter)")
            }
            "open_app" -> openApp(ctx, a.optString("name"))
            "open_url" -> openUrl(ctx, a.optString("url"))
            "web_search" -> openUrl(ctx, "https://www.google.com/search?q=" + URLEncoder.encode(a.optString("query"), "UTF-8"))
            "youtube_search" -> youtube(ctx, a.optString("query"))
            "open_settings" -> openSettings(ctx, a.optString("page"))
            "wait" -> {
                try { Thread.sleep(a.optLong("ms", 1000L).coerceIn(0L, 5000L)) } catch (_: InterruptedException) {}
                ok("waited")
            }
            "copy_text" -> {
                val s = go!!
                val text = when (a.optString("source")) {
                    "focused" -> s.focusedText()
                    "match" -> s.nodeTextFor(a.optString("query"))
                    else -> s.visibleText(3000)
                }
                if (text.isNullOrBlank()) err("nothing to copy there")
                else { setClip(ctx, text); ok("copied: " + text.take(1500)) }
            }
            "paste_text" -> {
                if (go!!.pasteIntoFocus(lastCopied)) ok("pasted") else err("no text field to paste into: tap a field first")
            }
            "clipboard_set" -> {
                val t = a.optString("text")
                setClip(ctx, t)
                ok("copied")
            }
            else -> err("unknown tool: $name")
        }
    }

    private fun setClip(ctx: Context, text: String) {
        lastCopied = text
        try {
            ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("pagli", text))
        } catch (_: Exception) {}
    }

    /** Activities are started through the accessibility service when it is on: Android lets it open apps from the background. */
    private fun launch(ctx: Context, i: Intent): Boolean {
        val c: Context = PagliAccessibilityService.inst ?: ctx
        return try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            c.startActivity(i)
            true
        } catch (_: Exception) { false }
    }

    private fun openApp(ctx: Context, name: String): JSONObject {
        val q = name.lowercase().trim()
        if (q.isEmpty()) return err("no app name given")
        val pm = ctx.packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), PackageManager.MATCH_ALL)
        val hit = apps.firstOrNull { it.loadLabel(pm).toString().lowercase() == q }
            ?: apps.firstOrNull { it.loadLabel(pm).toString().lowercase().contains(q) }
            ?: apps.firstOrNull { it.activityInfo.packageName.lowercase().contains(q) }
            ?: return err("no installed app matches \"$name\"")
        val i = pm.getLaunchIntentForPackage(hit.activityInfo.packageName) ?: return err("that app cannot be opened")
        i.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        val label = hit.loadLabel(pm).toString()
        if (!launch(ctx, i)) return err("Android blocked opening $label from the background. Turn Accessibility on or open PAGLI first.")
        try { Thread.sleep(900) } catch (_: InterruptedException) {}
        PagliAccessibilityService.inst?.awaitStable()
        return ok("opened $label. Call get_screen to see it.")
    }

    private fun openUrl(ctx: Context, raw: String): JSONObject {
        var u = raw.trim()
        if (u.isEmpty()) return err("no link given")
        if (!u.startsWith("http://", true) && !u.startsWith("https://", true)) u = "https://$u"
        if (!launch(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(u)))) return err("could not open the link")
        try { Thread.sleep(1200) } catch (_: InterruptedException) {}
        PagliAccessibilityService.inst?.awaitStable()
        return ok("opened in the browser. Call get_screen to read the page.")
    }

    private fun youtube(ctx: Context, query: String): JSONObject {
        val uri = Uri.parse("https://www.youtube.com/results?search_query=" + URLEncoder.encode(query, "UTF-8"))
        val inApp = Intent(Intent.ACTION_VIEW, uri).setPackage("com.google.android.youtube")
        val opened = launch(ctx, inApp) || launch(ctx, Intent(Intent.ACTION_VIEW, uri))
        if (!opened) return err("could not open YouTube")
        try { Thread.sleep(1500) } catch (_: InterruptedException) {}
        PagliAccessibilityService.inst?.awaitStable()
        return ok("YouTube search opened. Call get_screen to see the results, then tap a video.")
    }

    private fun openSettings(ctx: Context, page: String): JSONObject {
        val action = when (page.lowercase().trim()) {
            "wifi", "wi-fi" -> "android.settings.WIFI_SETTINGS"
            "bluetooth" -> "android.settings.BLUETOOTH_SETTINGS"
            "display", "brightness" -> "android.settings.DISPLAY_SETTINGS"
            "sound", "volume" -> "android.settings.SOUND_SETTINGS"
            "battery" -> "android.settings.BATTERY_SAVER_SETTINGS"
            "apps" -> "android.settings.APPLICATION_SETTINGS"
            "location" -> "android.settings.LOCATION_SOURCE_SETTINGS"
            "accessibility" -> "android.settings.ACCESSIBILITY_SETTINGS"
            "airplane" -> "android.settings.AIRPLANE_MODE_SETTINGS"
            "security" -> "android.settings.SECURITY_SETTINGS"
            "storage" -> "android.settings.INTERNAL_STORAGE_SETTINGS"
            "nfc" -> "android.settings.NFC_SETTINGS"
            "date", "time" -> "android.settings.DATE_SETTINGS"
            "privacy" -> "android.settings.PRIVACY_SETTINGS"
            else -> "android.settings.SETTINGS"
        }
        var opened = launch(ctx, Intent(action))
        if (!opened) opened = launch(ctx, Intent("android.settings.SETTINGS"))
        if (!opened) return err("could not open Settings")
        try { Thread.sleep(900) } catch (_: InterruptedException) {}
        PagliAccessibilityService.inst?.awaitStable()
        return ok("Settings opened. Call get_screen, then tap the option the user asked for.")
    }
}
