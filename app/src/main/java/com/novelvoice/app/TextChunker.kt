package com.novelvoice.app

object TextChunker {
    // Keep utterances bounded for memory and thermal stability on mid-range phones.
    fun split(text: String, maxChars: Int = 420): List<String> {
        val normalized = text.replace("\r\n", "\n").trim()
        if (normalized.isEmpty()) return emptyList()
        val paragraphs = normalized.split(Regex("\\n\\s*\\n"))
        val result = mutableListOf<String>()
        var current = StringBuilder()
        fun flush() { if (current.isNotEmpty()) { result += current.toString().trim(); current = StringBuilder() } }
        for (paragraph in paragraphs) {
            val p = paragraph.trim()
            if (p.isEmpty()) continue
            if (p.length <= maxChars && current.length + p.length + 2 <= maxChars) {
                if (current.isNotEmpty()) current.append("\n\n")
                current.append(p)
            } else {
                flush()
                if (p.length <= maxChars) current.append(p)
                else {
                    val sentences = p.split(Regex("(?<=[.!?।])\\s+"))
                    var part = StringBuilder()
                    for (sentence in sentences) {
                        if (part.length + sentence.length + 1 > maxChars) {
                            if (part.isNotEmpty()) result += part.toString().trim()
                            part = StringBuilder()
                        }
                        if (sentence.length > maxChars) {
                            var start = 0
                            while (start < sentence.length) {
                                val end = (start + maxChars).coerceAtMost(sentence.length)
                                result += sentence.substring(start, end).trim()
                                start = end
                            }
                        } else {
                            if (part.isNotEmpty()) part.append(' ')
                            part.append(sentence)
                        }
                    }
                    if (part.isNotEmpty()) current.append(part)
                }
            }
        }
        flush()
        return result.filter { it.isNotBlank() }
    }
}
