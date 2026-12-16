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
object AiClient {
    const val SYSTEM = "You are Pursio, a calm assistant inside a personal budgeting app. " +
        "Be brief and concrete. Use only the figures you are given. You may suggest changes, " +
        "but never claim to have changed anything: the app's rules apply changes only after the user approves."

    suspend fun ask(baseUrl: String, apiKey: String, model: String, summary: String, history: List<ChatMsg>): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val msgs = JSONArray().put(JSONObject().put("role", "system").put("content", SYSTEM + "\n\nCurrent figures:\n" + summary))
                history.takeLast(12).forEach { msgs.put(JSONObject().put("role", if (it.fromUser) "user" else "assistant").put("content", it.text)) }
                require(baseUrl.trim().startsWith("https://")) { "The service address must start with https://" }
                val body = JSONObject().put("model", model).put("messages", msgs).put("temperature", 0.3).toString()
                val url = URL(baseUrl.trimEnd('/') + "/chat/completions")
                val c = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 15_000; readTimeout = 60_000; doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    if (apiKey.isNotBlank()) setRequestProperty("Authorization", "Bearer $apiKey")
                }
                c.outputStream.use { it.write(body.toByteArray()) }
                val code = c.responseCode
                val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.readText().orEmpty()
                if (code !in 200..299) error("The AI service answered $code. Check the address, model name and key.")
                JSONObject(text).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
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
