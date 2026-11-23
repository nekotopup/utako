package com.yuuna.music.core

data class LyricLine(val timeMs: Long, val text: String)

data class Lyrics(val lines: List<LyricLine>, val plain: String, val instrumental: Boolean = false) {
    val synced: Boolean get() = lines.isNotEmpty()
    fun activeLine(positionMs: Long): Int {
        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val middle = (low + high) / 2
            if (lines[middle].timeMs <= positionMs) {
                result = middle
                low = middle + 1
            } else high = middle - 1
        }
        return result
    }
}

object LrcParser {
    private val stamp = Regex("""\[(\d+):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val offsetPattern = Regex("""\[offset:([+-]?\d+)]""", RegexOption.IGNORE_CASE)
    private val metadata = Regex("""^\[[a-zA-Z]+:.*]$""")
    fun parse(text: String): Lyrics {
        val offset = offsetPattern.find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0
        val lines = text.lineSequence().flatMap { row ->
            val matches = stamp.findAll(row).toList()
            val content = row.substring(matches.lastOrNull()?.range?.last?.plus(1) ?: 0).trim()
            matches.mapNotNull { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
                val seconds = match.groupValues[2].toLongOrNull() ?: return@mapNotNull null
                if (seconds > 59 || minutes > 100_000) return@mapNotNull null
                val fraction = match.groupValues[3].padEnd(3, '0').toLongOrNull() ?: 0
                LyricLine((minutes * 60_000 + seconds * 1_000 + fraction + offset).coerceAtLeast(0), content)
            }
        }.sortedBy { it.timeMs }.toList()
        val plain = if (lines.isNotEmpty()) lines.joinToString("\n") { it.text } else
            text.lineSequence().filterNot { metadata.matches(it.trim()) }.joinToString("\n").trim()
        return Lyrics(lines, plain)
    }
}
