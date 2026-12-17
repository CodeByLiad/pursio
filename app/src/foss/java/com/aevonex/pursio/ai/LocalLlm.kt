package com.aevonex.pursio.ai

import android.content.Context

/** The F-Droid build ships without the prebuilt on-device model runtime, so this stub keeps the rest of the app unchanged. */
object LocalLlm {
    const val available = false
    fun release() {}
    suspend fun reply(ctx: Context, modelPath: String, summary: String, turns: List<ChatMsg>): Result<String> =
        Result.failure(IllegalStateException("This build does not include the on-device model."))
}
