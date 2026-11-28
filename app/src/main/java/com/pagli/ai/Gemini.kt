package com.pagli.ai

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Plain text chat (REST). The voice conversation uses GeminiLive instead. */
object Gemini {
    private fun call(path: String, key: String, body: String?): String {
        val c = URL("https://generativelanguage.googleapis.com/v1beta/$path")
            .openConnection() as HttpURLConnection
        c.setRequestProperty("x-goog-api-key", key)
        c.connectTimeout = 20000
        c.readTimeout = 60000
        if (body != null) {
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toByteArray()) }
        }
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) throw Exception("HTTP $code: ${text.take(400)}")
        return text
    }

    fun chat(key: String, model: String, system: String, history: List<Pair<String, String>>): String {
        val contents = JSONArray()
        for ((role, text) in history) {
            contents.put(
                JSONObject().put("role", role)
                    .put("parts", JSONArray().put(JSONObject().put("text", text)))
            )
        }
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", contents)
            .toString()
        val res = JSONObject(call("models/$model:generateContent", key, body))
        val parts = res.getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts")
        val sb = StringBuilder()
        for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
        return sb.toString()
    }

    fun models(key: String): String {
        val arr = JSONObject(call("models?pageSize=200", key, null)).getJSONArray("models")
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val m = arr.getJSONObject(i)
            val methods = m.optJSONArray("supportedGenerationMethods")?.toString() ?: ""
            if (methods.contains("generateContent") || methods.contains("bidiGenerateContent")) {
                out.add(m.getString("name").removePrefix("models/"))
            }
        }
        return out.joinToString("\n")
    }
}
