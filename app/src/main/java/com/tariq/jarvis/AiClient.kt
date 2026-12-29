
package com.tariq.jarvis

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

object AiClient {

    private const val API_URL =
        "https://freemodel.in/v1/chat/completions"

    private const val MODEL =
        "deepseek-v4.1-flash-1017"

    fun ask(
        context: android.content.Context,
        question: String,
        callback: (String) -> Unit
    ) {
        thread {
            var connection: HttpURLConnection? = null

            try {
                val apiKey = ApiKeyStore.get(context)

                if (apiKey.isNullOrBlank()) {
                    callback("Bhai, API key save nahi hai.")
                    return@thread
                }

                connection = URL(API_URL).openConnection()
                    as HttpURLConnection

                connection.requestMethod = "POST"
                connection.connectTimeout = 20000
                connection.readTimeout = 30000
                connection.doOutput = true

                connection.setRequestProperty(
                    "Authorization",
                    "Bearer $apiKey"
                )
                connection.setRequestProperty(
                    "Content-Type",
                    "application/json"
                )

                val body = JSONObject().apply {
                    put("model", MODEL)
                    put("messages", org.json.JSONArray().put(
                        JSONObject().apply {
                            put("role", "system")
                            put(
                                "content",
                                "You are Jarvis, a helpful personal AI assistant. " +
                                "Reply naturally and concisely. " +
                                "Understand English and Roman Urdu."
                            )
                        }
                    ).put(
                        JSONObject().apply {
                            put("role", "user")
                            put("content", question)
                        }
                    ))
                }

                connection.outputStream.use { output ->
                    output.write(body.toString().toByteArray(Charsets.UTF_8))
                }

                val responseCode = connection.responseCode

                val responseStream =
                    if (responseCode in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream
                    }

                val responseText = responseStream
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    ?: ""

                if (responseCode !in 200..299) {
                    callback("AI server error: HTTP $responseCode")
                    return@thread
                }

                val json = JSONObject(responseText)

                val answer = json
                    .getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
                    .trim()

                callback(answer.ifBlank { "AI ne empty reply diya." })

            } catch (e: Exception) {
                callback("Connection error: ${e.message ?: "Unknown error"}")
            } finally {
                connection?.disconnect()
            }
        }
    }
}
