package com.kalyx.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object PushRelay {
    private const val WORKER_URL = "https://kalyx-push.yhasraly.workers.dev"
    private const val RELAY_SECRET = "kalyx-92f4-relay-2026"

    suspend fun sendMessagePush(
        recipientToken: String,
        senderName: String,
        messagePreview: String,
        chatId: String
    ) = withContext(Dispatchers.IO) {
        if (recipientToken.isBlank()) return@withContext

        runCatching {
            val url = URL(WORKER_URL)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("X-Relay-Secret", RELAY_SECRET)
            }

            val payload = JSONObject().apply {
                put("token", recipientToken)
                put("title", senderName)
                put("body", messagePreview)
                put("chatId", chatId)
            }

            conn.outputStream.use { out ->
                out.write(payload.toString().toByteArray(Charsets.UTF_8))
            }

            // Reading the response triggers the actual HTTP request
            conn.responseCode
            conn.disconnect()
        }
    }
}
