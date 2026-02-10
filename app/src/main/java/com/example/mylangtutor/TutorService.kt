package com.example.mylangtutor

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class TutorService {

    data class TutorResult(
        val text: String,
        val responseId: String?
    )

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * Chama seu proxy na Vercel:
     * POST {baseUrl}/api/tutor
     * Headers: X-App-Token
     * Body: { lang, text, history? }
     */
    fun askTutor(
        baseUrl: String,
        appToken: String,
        lang: String,                 // "es" ou "it"
        text: String,
        history: List<ChatMsg> = emptyList()
    ): TutorResult {

        val payload = JSONObject().apply {
            put("lang", lang)
            put("text", text)

            // Opcional: histórico para contexto
            if (history.isNotEmpty()) {
                val arr = JSONArray()
                history.forEach { msg ->
                    val role = when (msg.role) {
                        "user" -> "user"
                        "assistant" -> "assistant" // seu route.ts converte assistant->model
                        else -> "user"
                    }
                    arr.put(
                        JSONObject().apply {
                            put("role", role)
                            put("text", msg.text)
                        }
                    )
                }
                put("history", arr)
            }
        }

        val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

        val url = baseUrl.trimEnd('/') + "/api/tutor"

        val req = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json; charset=utf-8")
            .addHeader("X-App-Token", appToken)
            .post(body)
            .build()

        http.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IOException("HTTP ${res.code}: $raw")
            }

            val json = JSONObject(raw)
            val tutorText = json.optString("text")
            val responseId = json.optString("response_id").ifBlank { null }

            return TutorResult(
                text = tutorText.ifBlank { "(resposta vazia)" },
                responseId = responseId
            )
        }
    }
}