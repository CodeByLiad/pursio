package com.aevonex.pursio.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** [image] is a base64 JPEG sent along with the words, used for receipt photos. */
data class ChatMsg(val fromUser: Boolean, val text: String, val image: String? = null)

/**
 * OpenAI-compatible chat client. The only outbound call in the app besides user-enabled sync.
 * It sends what is set up in the app (names and amounts) and totals, never raw transactions or message text.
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

    private class Busy(msg: String) : Exception(msg)

    /** Room for a lead sentence plus a long list of suggested changes, including any thinking the model does first. */
    private const val MAX_OUTPUT = 8000

    /** Appended when the service stopped because it ran out of room, so the user is told. */
    const val TRUNCATED = "\n\n\u26a0 This reply was cut off before it finished. Ask again, or ask for fewer things at once."

    /** The words alone, or the words with the picture in the shape each service expects. */
    internal fun content(m: ChatMsg, anthropic: Boolean): Any {
        val image = m.image ?: return m.text
        val picture = if (anthropic) JSONObject().put("type", "image").put("source", JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", image))
        else JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$image"))
        return JSONArray().put(picture).put(JSONObject().put("type", "text").put("text", m.text))
    }

    /** Asks up to three times when the service says it is busy (500, 502, 503, 504), waiting a little between tries. */
    suspend fun ask(protocol: String, baseUrl: String, apiKey: String, model: String, summary: String, history: List<ChatMsg>, extra: String = ""): Result<String> {
        var r = askOnce(protocol, baseUrl, apiKey, model, summary, history, extra)
        var tries = 1
        while (r.exceptionOrNull() is Busy && tries < 3) { kotlinx.coroutines.delay(2000L * tries); r = askOnce(protocol, baseUrl, apiKey, model, summary, history, extra); tries++ }
        return r.recoverCatching { if (it is Busy) error("${it.message} Pursio tried $tries times. Wait a minute and try again, or open Change AI and pick another model name.") else throw it }
    }

    private suspend fun askOnce(protocol: String, baseUrl: String, apiKey: String, model: String, summary: String, history: List<ChatMsg>, extra: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(baseUrl.trim().startsWith("https://")) { "The service address must start with https://" }
                val turns = history.filter { !(it.text.startsWith("I could not reach the AI")) }.takeLast(12)
                val system = SYSTEM + extra + "\n\nCurrent figures:\n" + summary
                val anthropic = protocol == "anthropic"
                val body: String
                if (anthropic) {
                    // Anthropic wants strictly alternating turns that start with the user.
                    val merged = ArrayList<ChatMsg>()
                    turns.forEach { m -> if (merged.isNotEmpty() && merged.last().fromUser == m.fromUser) merged[merged.lastIndex] = ChatMsg(m.fromUser, merged.last().text + "\n" + m.text, merged.last().image ?: m.image) else merged.add(m) }
                    while (merged.isNotEmpty() && !merged.first().fromUser) merged.removeAt(0)
                    val arr = JSONArray(); merged.forEach { arr.put(JSONObject().put("role", if (it.fromUser) "user" else "assistant").put("content", content(it, anthropic))) }
                    body = JSONObject().put("model", model).put("max_tokens", MAX_OUTPUT).put("system", system).put("messages", arr).toString()
                } else {
                    val msgs = JSONArray().put(JSONObject().put("role", "system").put("content", system))
                    turns.forEach { msgs.put(JSONObject().put("role", if (it.fromUser) "user" else "assistant").put("content", content(it, anthropic))) }
                    // No output limit was sent at all here, so a long plan was left to whatever
                    // default the provider happened to use. A full month of suggestions is a
                    // sentence plus a JSON array of seven or eight items, which is easily enough
                    // to be cut off mid-block.
                    body = JSONObject().put("model", model).put("messages", msgs).put("temperature", 0.1)
                        .put("max_tokens", MAX_OUTPUT).toString()
                }
                val url = URL(baseUrl.trim().trimEnd('/') + if (anthropic) "/messages" else "/chat/completions")
                val c = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 10_000; readTimeout = 75_000; doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    if (anthropic) { setRequestProperty("x-api-key", apiKey); setRequestProperty("anthropic-version", "2023-06-01") }
                    else if (apiKey.isNotBlank()) setRequestProperty("Authorization", "Bearer $apiKey")
                }
                val host = url.host
                try { c.connect() } catch (e: java.net.SocketTimeoutException) { error("Could not open a connection to $host within 10 seconds. Check Wi-Fi or mobile data, a VPN, or Private DNS.") }
                catch (e: java.net.UnknownHostException) { error("Could not find $host. Check the internet connection or Private DNS.") }
                catch (e: javax.net.ssl.SSLException) { error("The secure connection to $host failed (${e.javaClass.simpleName}: ${e.message}).") }
                val code: Int; val text: String
                try {
                    c.outputStream.use { it.write(body.toByteArray()) }
                    code = c.responseCode
                    text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.readText().orEmpty()
                } catch (e: java.net.SocketTimeoutException) { error("Connected to $host, but it did not answer within 75 seconds.") }
                if (code !in 200..299) {
                    val detail = Regex("\"message\"\\s*:\\s*\"([^\"]{1,200})").find(text)?.groupValues?.get(1)?.let { " The service says: $it" }.orEmpty()
                    error(when (code) {
                        401, 403 -> "The service rejected the key (error $code). Check that you pasted the whole key and that the key is allowed to use this model."
                        400 -> "The service refused the request (error 400)."
                        404 -> "The service did not recognise the address or model name (error 404). Open Change AI and pick another model name."
                        429 -> "Too many requests, or the key has no credit left (error 429)."
                        500, 502, 503, 504 -> throw Busy("The AI service is busy or having trouble (error $code).$detail")
                        else -> "The AI service answered $code. Check the address, model name and key."
                    } + detail)
                }
                // Why the model stopped. When it ran out of room the answer is a fragment: the
                // lead sentence survives and the actions block is cut in half, which used to be
                // thrown away without a word, so the reply read as a confident "here are the
                // items" with nothing under it.
                val root = JSONObject(text)
                val reply: String
                val truncated: Boolean
                if (anthropic) {
                    reply = root.getJSONArray("content").getJSONObject(0).getString("text").trim()
                    truncated = root.optString("stop_reason") == "max_tokens"
                } else {
                    val choice = root.getJSONArray("choices").getJSONObject(0)
                    reply = choice.getJSONObject("message").getString("content").trim()
                    truncated = choice.optString("finish_reason") == "length"
                }
                if (truncated) reply + TRUNCATED else reply
            }
        }

    fun rank(s: String) = when { Regex("lite|nano|(?<![a-z])mini|haiku|small|instant|8b", RegexOption.IGNORE_CASE).containsMatchIn(s) -> 0; Regex("flash|sonnet|medium|turbo", RegexOption.IGNORE_CASE).containsMatchIn(s) -> 1; else -> 2 }

    /** Asks the provider which models this key can use. Smaller, cheaper models are listed first. */
    suspend fun listModels(protocol: String, baseUrl: String, apiKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            require(baseUrl.trim().startsWith("https://")) { "The service address must start with https://" }
            val anthropic = protocol == "anthropic"
            val c = (URL(baseUrl.trim().trimEnd('/') + "/models" + if (anthropic) "?limit=100" else "").openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000; readTimeout = 20_000
                if (anthropic) { setRequestProperty("x-api-key", apiKey); setRequestProperty("anthropic-version", "2023-06-01") }
                else if (apiKey.isNotBlank()) setRequestProperty("Authorization", "Bearer $apiKey")
            }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.readText().orEmpty()
            if (code !in 200..299) error(if (code == 401 || code == 403) "The service rejected the key (error $code)." else "The service answered $code.")
            val arr = JSONObject(text).getJSONArray("data")
            val skip = Regex("embed|tts|imagen|veo|image|aqa|audio|live|vision|moderation|whisper|dall|transcribe|realtime|search|robotics|computer-use", RegexOption.IGNORE_CASE)
            val ids = (0 until arr.length()).map { arr.getJSONObject(it).optString("id").removePrefix("models/") }.filter { it.isNotBlank() && !skip.containsMatchIn(it) }.distinct()
            ids.sortedWith(compareBy({ rank(it) }, { it }))
        }
    }

    /** One tiny request so the user can see whether the setup works and how long the service takes. */
    suspend fun test(protocol: String, baseUrl: String, apiKey: String, model: String): String {
        val t0 = System.currentTimeMillis()
        val r = ask(protocol, baseUrl, apiKey, model, "No figures.", listOf(ChatMsg(true, "Reply with the single word: ok")))
        val s = (System.currentTimeMillis() - t0) / 1000.0
        return r.fold({ "Works. The service answered in ${"%.1f".format(s)} seconds." }, { "Failed after ${"%.1f".format(s)} seconds. ${it.message}" })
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
