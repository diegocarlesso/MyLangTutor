package com.example.mylangtutor

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class ChatMsg(val role: String, val text: String)
data class Flashcard(val front: String, val back: String)

class ChatViewModel(app: Application) : AndroidViewModel(app) {

    private val store = SecureStore(app)
    private val api = TutorService()

    var baseUrl by mutableStateOf(store.getBaseUrl())
        private set

    var appToken by mutableStateOf(store.getAppToken())
        private set

    var language by mutableStateOf("Espanhol")
        private set

    var isLoading by mutableStateOf(false)
        private set

    var lastResponseId by mutableStateOf<String?>(null)
        private set

    var flashcards by mutableStateOf<List<Flashcard>>(emptyList())
        private set

    val messages = mutableStateListOf<ChatMsg>()

    init {
        messages.add(ChatMsg("assistant", "Escolha um idioma e me mande uma frase 🙂"))
    }

    fun updateBaseUrl(url: String) {
        baseUrl = url.trim().ifBlank { DEFAULT_BASE_URL }
        store.saveBaseUrl(baseUrl)
    }

    fun updateAppToken(token: String) {
        appToken = token.trim()
        store.saveAppToken(appToken)
    }

    fun updateLanguage(lang: String) {
        language = lang
        messages.add(ChatMsg("assistant", "Fechado. Vamos praticar $lang. Me mande uma frase 🙂"))
    }

    fun clearFlashcards() {
        flashcards = emptyList()
    }

    private fun langCode(): String = if (language == "Italiano") "it" else "es"

    private fun buildHistoryForRequest(maxMsgs: Int = 12): List<ChatMsg> {
        // Envia só as últimas mensagens para dar contexto sem ficar pesado.
        return messages.takeLast(maxMsgs).filter { it.text.isNotBlank() }
    }

    fun send(userText: String) {
        val text = userText.trim()
        if (text.isBlank()) return

        messages.add(ChatMsg("user", text))

        viewModelScope.launch {
            if (appToken.isBlank()) {
                messages.add(ChatMsg("assistant", "Falta o APP_TOKEN (cole no campo Token)."))
                return@launch
            }
            if (baseUrl.isBlank()) {
                messages.add(ChatMsg("assistant", "Falta a Base URL (ex.: $DEFAULT_BASE_URL)."))
                return@launch
            }

            isLoading = true
            try {
                val history = buildHistoryForRequest()

                val result = withContext(Dispatchers.IO) {
                    api.askTutor(
                        baseUrl = baseUrl,
                        appToken = appToken,
                        lang = langCode(),
                        text = text,
                        history = history
                    )
                }

                lastResponseId = result.responseId
                messages.add(ChatMsg("assistant", result.text))

            } catch (e: Exception) {
                messages.add(ChatMsg("assistant", "Erro: ${e.message ?: "desconhecido"}"))
            } finally {
                isLoading = false
            }
        }
    }

    // 🎯 Treino rápido (30s): 3 perguntas curtas, uma por vez
    fun quickDrill() {
        val prompt = """
            MODO: TREINO_RAPIDO_30S
            Faça 3 perguntas curtas (uma por vez) no idioma alvo (${if (language == "Italiano") "Italiano" else "Espanhol"}).

            Regras:
            - Perguntas bem curtas
            - Espere minha resposta antes da próxima
            - Depois de cada resposta minha: corrija em 1 linha (se necessário)
            - Sem texto em PT-BR, apenas a correção pode ser em PT-BR se precisar

            Comece agora com a Pergunta 1.
        """.trimIndent()

        send(prompt)
    }

    // 🧠 Flashcards: gera 5 cards do que você errou hoje
    fun generateFlashcards() {
        if (messages.isEmpty()) return

        val context = messages
            .takeLast(24)
            .joinToString("\n") { "${it.role.uppercase()}: ${it.text}" }

        val prompt = """
            MODO: FLASHCARDS
            Baseado nas correções e erros do usuário na conversa abaixo, gere 5 flashcards.

            Formato OBRIGATÓRIO: retorne APENAS JSON válido (sem markdown, sem texto fora do JSON):
            {"cards":[{"front":"...","back":"..."},{"front":"...","back":"..."}]}

            Regras:
            - "front" deve ser uma frase/pergunta curta no idioma alvo
            - "back" deve conter a resposta correta + uma explicação curtinha em PT-BR (1 linha)
            - Foque nos erros reais do usuário (gramática, concordância, vocabulário)

            CONVERSA:
            $context
        """.trimIndent()

        viewModelScope.launch {
            if (appToken.isBlank()) {
                messages.add(ChatMsg("assistant", "Falta o APP_TOKEN (cole no campo Token)."))
                return@launch
            }
            if (baseUrl.isBlank()) {
                messages.add(ChatMsg("assistant", "Falta a Base URL (ex.: $DEFAULT_BASE_URL)."))
                return@launch
            }

            isLoading = true
            try {
                val result = withContext(Dispatchers.IO) {
                    api.askTutor(
                        baseUrl = baseUrl,
                        appToken = appToken,
                        lang = langCode(),
                        text = prompt,
                        history = emptyList() // aqui o contexto já está dentro do prompt
                    )
                }

                val cards = parseFlashcards(result.text)
                if (cards.isEmpty()) {
                    messages.add(ChatMsg("assistant", "Não consegui gerar flashcards agora (resposta fora do formato)."))
                } else {
                    flashcards = cards
                    messages.add(ChatMsg("assistant", "Gerei ${cards.size} flashcards 🧠"))
                }

            } catch (e: Exception) {
                messages.add(ChatMsg("assistant", "Falha ao gerar flashcards: ${e.message ?: "desconhecido"}"))
            } finally {
                isLoading = false
            }
        }
    }

    private fun parseFlashcards(raw: String): List<Flashcard> {
        // Tenta ser resiliente se vier algum lixo antes/depois do JSON:
        val trimmed = raw.trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start < 0 || end <= start) return emptyList()

        val jsonStr = trimmed.substring(start, end + 1)

        val root = JSONObject(jsonStr)
        val arr: JSONArray = root.optJSONArray("cards") ?: return emptyList()

        val out = mutableListOf<Flashcard>()
        for (i in 0 until arr.length()) {
            val c = arr.optJSONObject(i) ?: continue
            val front = c.optString("front").trim()
            val back = c.optString("back").trim()
            if (front.isNotBlank() && back.isNotBlank()) {
                out.add(Flashcard(front, back))
            }
        }
        return out
    }

    companion object {
        private const val DEFAULT_BASE_URL = "https://lingua-proxy.vercel.app"
    }
}
