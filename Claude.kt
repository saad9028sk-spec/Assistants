package com.mera.assistant

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Claude {
    const val MODEL = "claude-sonnet-5-5"

    fun ask(key: String, system: String, messages: JSONArray): String {
        val body = JSONObject()
            .put("model", MODEL)
            .put("max_tokens", 300)
            .put("system", system)
            .put("messages", messages)
        val c = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 20000
        c.readTimeout = 60000
        c.doOutput = true
        c.setRequestProperty("content-type", "application/json")
        c.setRequestProperty("x-api-key", key)
        c.setRequestProperty("anthropic-version", "2023-06-01")
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val text = stream.bufferedReader().readText()
        if (code !in 200..299) throw Exception("API $code: " + text.take(200))
        return JSONObject(text).getJSONArray("content").getJSONObject(0).getString("text")
    }
}
