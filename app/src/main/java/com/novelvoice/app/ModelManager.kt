package com.novelvoice.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import java.security.MessageDigest

object ModelManager {
    // Official LiteRT Community Kokoro bundle. Keep the filename unchanged.
    const val MODEL_URL = "https://huggingface.co/litert-community/Kokoro-82M/resolve/main/kokoro_int8_fp16.litertlm"
    const val MODEL_NAME = "kokoro_int8_fp16.litertlm"
    fun modelFile(context: Context) = File(context.filesDir, MODEL_NAME)
    fun isReady(context: Context) = modelFile(context).exists() && modelFile(context).length() > 200_000_000L

    suspend fun download(context: Context, onProgress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        val target = modelFile(context)
        if (isReady(context)) return@withContext target
        val partial = File(context.filesDir, "$MODEL_NAME.part")
        val connection = URL(MODEL_URL).openConnection().apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("User-Agent", "NovelVoice-Android/0.1")
        }
        connection.connect()
        val total = connection.contentLengthLong
        connection.getInputStream().use { input ->
            partial.outputStream().buffered().use { output ->
                val buffer = ByteArray(1024 * 256)
                var count: Int
                var done = 0L
                while (input.read(buffer).also { count = it } >= 0) {
                    output.write(buffer, 0, count)
                    done += count
                    if (total > 0) onProgress(((done * 100) / total).toInt().coerceIn(0, 100))
                }
            }
        }
        if (partial.length() < 200_000_000L) {
            partial.delete()
            error("The model download appears incomplete. Please retry on Wi-Fi.")
        }
        if (!partial.renameTo(target)) {
            partial.copyTo(target, overwrite = true)
            partial.delete()
        }
        target
    }
}
