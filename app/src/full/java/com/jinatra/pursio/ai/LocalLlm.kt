package com.jinatra.pursio.ai

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Runs a downloaded model with MediaPipe's LLM runtime. One model stays loaded until another is chosen. */
object LocalLlm {
    const val available = true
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
