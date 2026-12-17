package com.jinatra.pursio.ai

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** A small language model that can be downloaded once and then runs on the phone with no network. */
data class LocalModelInfo(val id: String, val label: String, val note: String, val url: String, val bytes: Long, val sha256: String, val file: String)

sealed interface DlState {
    data class Running(val done: Long, val total: Long) : DlState
    data object Verifying : DlState
    data class Failed(val message: String) : DlState
}

/**
 * Model files come from the public litert-community repositories on Hugging Face (Apache-2.0 licence, no login needed).
 * Each file is checked against its published SHA-256 before it is used. Nothing about the user is sent with the request.
 */
object LocalModels {
    val all = listOf(
        LocalModelInfo("qwen-0.5b", "Qwen 2.5 Small", "547 MB. Fast, short answers, makes more mistakes.",
            "https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct/resolve/main/Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.task",
            546_660_344L, "e608953f169aeb1bd7b9155fec2559825e08453fc209b84eda3a781ed0452fd2", "Qwen2.5-0.5B-Instruct_q8.task"),
        LocalModelInfo("qwen-1.5b", "Qwen 2.5 Medium", "1.6 GB. Slower, clearer answers. Needs a recent phone.",
            "https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/main/Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv1280.task",
            1_597_913_616L, "8d867a7c93a6acf2892f08e0174e2f6f351ad256b7e3cfb6d6cd9c89794b42e0", "Qwen2.5-1.5B-Instruct_q8.task"),
    )
    fun byId(id: String) = all.firstOrNull { it.id == id }
    private fun dir(ctx: Context) = File(ctx.filesDir, "models").apply { mkdirs() }
    fun file(ctx: Context, m: LocalModelInfo) = File(dir(ctx), m.file)
    fun isReady(ctx: Context, m: LocalModelInfo) = file(ctx, m).let { it.exists() && it.length() == m.bytes }
    fun delete(ctx: Context, m: LocalModelInfo) { cancel(m.id); file(ctx, m).delete(); File(dir(ctx), m.file + ".part").delete(); LocalLlm.release(); state.value = state.value - m.id }
    fun hasSpace(ctx: Context, m: LocalModelInfo) = dir(ctx).usableSpace > m.bytes + 200_000_000L

    val state = MutableStateFlow<Map<String, DlState>>(emptyMap())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = HashMap<String, Job>()
    private fun set(id: String, s: DlState?) { state.value = if (s == null) state.value - id else state.value + (id to s) }

    fun cancel(id: String) { jobs.remove(id)?.cancel(); set(id, null) }

    /** Downloads, resuming a partial file if one exists. Progress is published in [state]. */
    fun download(ctx: Context, m: LocalModelInfo) {
        if (jobs[m.id]?.isActive == true) return
        val app = ctx.applicationContext
        jobs[m.id] = scope.launch {
            val part = File(dir(app), m.file + ".part")
            try {
                set(m.id, DlState.Running(part.length(), m.bytes))
                while (part.length() < m.bytes) {
                    val have = part.length()
                    val c = (URL(m.url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 20_000; readTimeout = 30_000; instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "Pursio"); if (have > 0) setRequestProperty("Range", "bytes=$have-")
                    }
                    val code = c.responseCode
                    if (code != 200 && code != 206) error("The download server answered $code.")
                    if (code == 200 && have > 0) part.delete()
                    RandomAccessFile(part, "rw").use { out ->
                        out.seek(part.length().let { if (code == 200) 0 else it })
                        val buf = ByteArray(128 * 1024); var last = 0L
                        c.inputStream.use { inp ->
                            while (isActive) {
                                val n = inp.read(buf); if (n < 0) break
                                out.write(buf, 0, n)
                                val now = System.currentTimeMillis()
                                if (now - last > 300) { last = now; set(m.id, DlState.Running(out.filePointer, m.bytes)) }
                            }
                        }
                    }
                    if (!isActive) return@launch
                    if (part.length() < m.bytes && part.length() == have) error("The download stopped early. Try again.")
                }
                set(m.id, DlState.Verifying)
                val md = MessageDigest.getInstance("SHA-256")
                part.inputStream().use { i -> val b = ByteArray(1 shl 20); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }
                val sum = md.digest().joinToString("") { "%02x".format(it) }
                if (part.length() != m.bytes || sum != m.sha256) { part.delete(); error("The file did not match its checksum, so it was removed. Try again.") }
                part.renameTo(file(app, m)); set(m.id, null)
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                set(m.id, DlState.Failed(e.message ?: "Download failed."))
            }
        }
    }
}

/** Runs a downloaded model with MediaPipe's LLM runtime. One model stays loaded until another is chosen. */
object LocalLlm {
    private var llm: LlmInference? = null
    private var loaded: String? = null
    @Synchronized fun release() { runCatching { llm?.close() }; llm = null; loaded = null }

    @Synchronized private fun engine(ctx: Context, path: String): LlmInference {
        if (llm != null && loaded == path) return llm!!
        release()
        val o = LlmInference.LlmInferenceOptions.builder().setModelPath(path).setMaxTokens(1280).build()
        return LlmInference.createFromOptions(ctx.applicationContext, o).also { llm = it; loaded = path }
    }

    private fun prompt(system: String, figures: String, turns: List<ChatMsg>): String {
        val sb = StringBuilder("<|im_start|>system\n").append(system).append("<|im_end|>\n")
        val keep = turns.takeLast(6)
        keep.forEachIndexed { i, t ->
            val last = i == keep.lastIndex && t.fromUser
            sb.append(if (t.fromUser) "<|im_start|>user\n" else "<|im_start|>assistant\n")
            if (last) sb.append("My figures: ").append(figures).append("\nMy question: ")
            sb.append(t.text.take(600)).append("<|im_end|>\n")
        }
        return sb.append("<|im_start|>assistant\n").toString()
    }

    suspend fun reply(ctx: Context, modelPath: String, summary: String, turns: List<ChatMsg>): Result<String> = withContext(Dispatchers.Default) {
        runCatching {
            val system = "You are Pursio, a calm, friendly budgeting helper. Answer the question using only the figures the user gives. " +
                "Reply in one to three short plain sentences, in your own words. Do not list the figures back. Do not invent numbers. If the figures cannot answer it, say so."
            val figures = summary.lines().filter { it.isNotBlank() }.joinToString("; ").take(1200)
            val out = engine(ctx, modelPath).generateResponse(prompt(system, figures, turns))
            out.substringBefore("<|im_end|>").replace("\\n", "\n").replace(Regex("\\s*\\|\\s*(?=\\n|$)"), "").replace(Regex("[*#`]+"), "").replace(Regex("\\n{3,}"), "\n\n").trim().ifBlank { "I do not have an answer for that." }
        }
    }
}
