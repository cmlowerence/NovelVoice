package com.novelvoice.app

import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object WavWriter {
    fun writeFloatPcm(file: File, samples: FloatArray, sampleRate: Int = 24000) {
        val pcmBytes = samples.size * 2
        FileOutputStream(file).use { out ->
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray()); header.putInt(36 + pcmBytes)
            header.put("WAVE".toByteArray()); header.put("fmt ".toByteArray())
            header.putInt(16); header.putShort(1); header.putShort(1)
            header.putInt(sampleRate); header.putInt(sampleRate * 2)
            header.putShort(2); header.putShort(16); header.put("data".toByteArray())
            header.putInt(pcmBytes); out.write(header.array())
            val pcm = ByteBuffer.allocate(32 * 1024).order(ByteOrder.LITTLE_ENDIAN)
            for (sample in samples) {
                if (pcm.remaining() < 2) { out.write(pcm.array(), 0, pcm.position()); pcm.clear() }
                val value = (sample.coerceIn(-1f, 1f) * if (sample < 0) 32768f else 32767f).toInt()
                pcm.putShort(value.toShort())
            }
            if (pcm.position() > 0) out.write(pcm.array(), 0, pcm.position())
        }
    }
}
