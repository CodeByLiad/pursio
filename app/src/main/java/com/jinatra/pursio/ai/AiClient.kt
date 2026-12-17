package com.jinatra.pursio.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ChatMsg(val fromUser: Boolean, val text: String)

/**
 * OpenAI-compatible chat client. The only outbound call in the app besides user-enabled sync.
 * It sends a short aggregate summary of the plan, never raw transactions or message text.
 */
/** An AI service the user can pick. [protocol] is "openai" for the common chat format or "anthropic" for Claude's own. */
data class AiProvider(val id: String, val label: String, val baseUrl: String, val model: String, val keyUrl: String, val protocol: String = "openai")

object AiProviders {
    val all = listOf(
        AiProvider("openai", "OpenAI", "https://api.openai.com/v1", "gpt-4o-mini", "https://platform.openai.com/api-keys"),
        AiProvider("gemini", "Google Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-2.0-flash", "https://aistudio.google.com/apikey"),
        AiProvider("claude", "Anthropic Claude", "https://api.anthropic.com/v1", "claude-haiku-5-5", "https://console.anthropic.com/settings/keys", "anthropic"),
        AiProvider("openrouter", "OpenRouter", "https://openrouter.ai/api/v1", "openai/gpt-4o-mini", "https://openrouter.ai/keys"),
        AiProvider("groq", "Groq", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile", "https://console.groq.com/keys"),
        AiProvider("mistral", "Mistral", "https://api.mistral.ai/v1", "mistral-small-latest", "https://console.mistral.ai/api-keys"),
        AiProvider("deepseek", "DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat", "https://platform.deepseek.com/api_keys"),
        AiProvider("custom", "Other (OpenAI compatible)", "https://", "", ""),
    )
    fun byId(id: String) = all.firstOrNull { it.id == id } ?: all.first()
}

object AiClient {
    const val SYSTEM = "You are Pursio, a calm assistant inside a personal budgeting app. " +
        "Be brief and concrete. Use only the figures you are given. You may suggest changes, " +
        "but never claim to have changed anything: the app's rules apply changes only after the user approves."

    suspend fun ask(protocol: String, baseUrl: String, apiKey: String, model: String, summary: String, history: List<ChatMsg>): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(baseUrl.trim().startsWith("https://")) { "The service address must start with https://" }
                val turns = history.filter { !(it.text.startsWith("I could not reach the AI")) }.takeLast(12)
                val system = SYSTEM + "\n\nCurrent figures:\n" + summary
                val anthropic = protocol == "anthropic"
                val body: String
                if (anthropic) {
                    // Anthropic wants strictly alternating turns that start with the user.
                    val merged = ArrayList<ChatMsg>()
                    turns.forEach { m -> if (merged.isNotEmpty() && merged.last().fromUser == m.fromUser) merged[merged.lastIndex] = ChatMsg(m.fromUser, merged.last().text + "\n" + m.text) else merged.add(m) }
                    while (merged.isNotEmpty() && !merged.first().fromUser) merged.removeAt(0)
                    val arr = JSONArray(); merged.forEach { arr.put(JSONObject().put("role", if (it.fromUser) "user" else "assistant").put("content", it.text)) }
                    body = JSONObject().put("model", model).put("max_tokens", 900).put("system", system).put("messages", arr).toString()
                } else {
                    val msgs = JSONArray().put(JSONObject().put("role", "system").put("content", system))
                    turns.forEach { msgs.put(JSONObject().put("role", if (it.fromUser) "user" else "assistant").put("content", it.text)) }
                    body = JSONObject().put("model", model).put("messages", msgs).put("temperature", 0.3).toString()
                }
                val url = URL(baseUrl.trim().trimEnd('/') + if (anthropic) "/messages" else "/chat/completions")
                val c = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 15_000; readTimeout = 60_000; doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    if (anthropic) { setRequestProperty("x-api-key", apiKey); setRequestProperty("anthropic-version", "2023-06-01") }
                    else if (apiKey.isNotBlank()) setRequestProperty("Authorization", "Bearer $apiKey")
                }
                c.outputStream.use { it.write(body.toByteArray()) }
                val code = c.responseCode
                val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.readText().orEmpty()
                if (code !in 200..299) error(when (code) {
                    401, 403 -> "The service rejected the key (error $code). Check that you pasted the whole key."
                    404 -> "The service did not recognise the address or model name (error 404)."
                    429 -> "Too many requests, or the key has no credit left (error 429)."
                    else -> "The AI service answered $code. Check the address, model name and key."
                })
                if (anthropic) JSONObject(text).getJSONArray("content").getJSONObject(0).getString("text").trim()
                else JSONObject(text).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
            }
        }

    /** Plain-language fallback when no AI is set up: the rules engine answers the common questions. */
    fun rulesAnswer(q: String, summary: String): String {
        val l = q.lowercase()
        return when {
            "spend" in l || "limit" in l || "today" in l -> summary.lineSequence().firstOrNull { it.startsWith("Can spend today") } ?: summary
            else -> "I can answer with figures from your plan. Set up an AI to ask anything else.\n\n$summary"
        }
    }
}
