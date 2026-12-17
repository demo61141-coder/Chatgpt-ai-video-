package com.example.engine

import com.example.model.SubtitleCue
import java.util.UUID

/**
 * Forgiving UTF-8 SubRip (.srt) parser supporting standard HH:MM:SS,mmm, dot milliseconds,
 * MM:SS,mmm, UTF-8 BOM, and HTML/ASS tag cleanup for Bengali & English captions.
 */
object SrtParser {

    private val timeLineRegex = Regex(
        """^\s*(?:(\d{1,2}):)?(\d{1,2}):(\d{2})[,.](\d{1,3})\s*-->\s*(?:(\d{1,2}):)?(\d{1,2}):(\d{2})[,.](\d{1,3})"""
    )
    private val tagRegex = Regex("""<[^>]+>|\{\\[^}]+\}""")

    fun parse(rawContent: String): List<SubtitleCue> {
        val normalized = rawContent
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()

        if (normalized.isEmpty()) return emptyList()

        val blocks = normalized.split(Regex("""\n{2,}"""))
        val result = ArrayList<SubtitleCue>(blocks.size)

        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue

            var timeLineIdx = -1
            var match: MatchResult? = null
            for (i in lines.indices) {
                val m = timeLineRegex.find(lines[i])
                if (m != null) {
                    timeLineIdx = i
                    match = m
                    break
                }
            }
            if (timeLineIdx < 0 || match == null) continue

            val startMs = parseTimestampMs(
                h = match.groupValues[1],
                m = match.groupValues[2],
                s = match.groupValues[3],
                ms = match.groupValues[4]
            )
            val endMs = parseTimestampMs(
                h = match.groupValues[5],
                m = match.groupValues[6],
                s = match.groupValues[7],
                ms = match.groupValues[8]
            ).coerceAtLeast(startMs + 400L)

            val indexNum = if (timeLineIdx > 0) {
                lines[timeLineIdx - 1].trim().toIntOrNull() ?: (result.size + 1)
            } else {
                result.size + 1
            }

            val text = lines.drop(timeLineIdx + 1)
                .joinToString("\n") { it.replace(tagRegex, "").trim() }
                .trim()

            if (text.isNotEmpty()) {
                result.add(
                    SubtitleCue(
                        id = UUID.randomUUID().toString(),
                        index = indexNum,
                        startMs = startMs,
                        endMs = endMs,
                        text = text
                    )
                )
            }
        }

        return result.sortedBy { it.startMs }
    }

    private fun parseTimestampMs(h: String, m: String, s: String, ms: String): Long {
        val hours = h.toLongOrNull() ?: 0L
        val mins = m.toLongOrNull() ?: 0L
        val secs = s.toLongOrNull() ?: 0L
        val millis = ms.padEnd(3, '0').take(3).toLongOrNull() ?: 0L
        return ((hours * 3600L) + (mins * 60L) + secs) * 1000L + millis
    }
}
