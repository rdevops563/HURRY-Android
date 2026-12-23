package com.arya.jarvic

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class JarvicApi {
    suspend fun ask(message: String, history: List<ChatMessage>): String = withContext(Dispatchers.IO) {
        require(!BuildConfig.BACKEND_URL.contains("YOUR_BACKEND_HOST")) {
            "Backend URL configure nahi hai. README mein setup dekho."
        }
        val url = URL(BuildConfig.BACKEND_URL.trimEnd('/') + "/chat")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 60_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            val messages = JSONArray()
            history.takeLast(12).forEach { item ->
                messages.put(JSONObject().put("role", if (item.fromUser) "user" else "assistant").put("content", item.text))
            }
            messages.put(JSONObject().put("role", "user").put("content", message))
            val payload = JSONObject().put("messages", messages).toString()
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val response = stream.bufferedReader().use { it.readText() }
            if (connection.responseCode !in 200..299) {
                val error = runCatching { JSONObject(response).optString("error") }.getOrDefault(response)
                error("Server error ${connection.responseCode}: $error")
            }
            JSONObject(response).optString("reply").ifBlank { "Mujhe response nahi mila. Dobara try karo." }
        } finally { connection.disconnect() }
    }
}
