@file:OptIn(ExperimentalStdlibApi::class)

package app.ondune.music.core.network

import app.ondune.music.core.model.LyricData
import app.ondune.music.core.model.LyricLine
import app.ondune.music.core.model.LyricWord
import java.io.IOException
import java.util.Base64
import kotlin.math.abs

object Lyrics {
    private val qrcLine = Regex("""^\[(\d{1,10}),(\d{1,10})](.*)$""")
    private val qrcWord = Regex("""\((\d{1,10}),(\d{1,10})\)""")
    private val lrcStamp = Regex("""\[(\d{1,4}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val offset = Regex("""(?im)^\[offset:([+-]?\d{1,9})]""")
    private val lyricAttribute = Regex("""(?is)\bLyricContent\s*=\s*(?:"([^"]*)"|'([^']*)')""")
    private val entity = Regex("""&(#x[0-9a-fA-F]{1,6}|#[0-9]{1,7}|quot|apos|amp|lt|gt);""")
    private val hex = Regex("^[0-9a-fA-F]+$")
    private const val LIMIT = 4 * 1024 * 1024

    fun decode(primary: String?, fallback: String?, translation: String?, romanization: String?): LyricData {
        val original = parseField(primary).ifEmpty { parseField(fallback) }
        val translated = parseField(translation).filter { it.text != "//" }
        val romanized = parseField(romanization).filter { it.text != "//" }
        return LyricData(original.map { line ->
            line.copy(
                translation = translated.closestTo(line.startMs)?.takeUnless { it == "//" || it.isBlank() },
                romanization = romanized.closestTo(line.startMs)?.takeUnless { it == "//" || it.isBlank() },
            )
        })
    }

    private fun List<LyricLine>.closestTo(start: Long): String? {
        val match = binarySearchBy(start) { it.startMs }
        if (match >= 0) return this[match].text
        val after = -match - 1
        return listOfNotNull(getOrNull(after - 1), getOrNull(after))
            .minByOrNull { abs(it.startMs - start) }
            ?.takeIf { abs(it.startMs - start) <= 250 }
            ?.text
    }

    private fun parseField(encoded: String?): List<LyricLine> {
        val value = encoded?.trim()?.takeIf { it.isNotEmpty() && it.length <= LIMIT } ?: return emptyList()
        if (value.startsWith("[") || value.startsWith("<")) return parse(value)
        return try {
            val bytes = if (value.length % 16 == 0 && hex.matches(value)) value.hexToByteArray()
            else Base64.getDecoder().decode(value.filterNot(Char::isWhitespace))
            val plain = bytes.decodeToString().trimStart('\uFEFF', '\r', '\n', ' ')
            when {
                plain.startsWith("[") || plain.startsWith("<") -> parse(plain)
                plain.length % 16 == 0 && hex.matches(plain) -> parse(QrcCodec.decrypt(plain.hexToByteArray()))
                else -> parse(QrcCodec.decrypt(bytes))
            }
        } catch (_: IllegalArgumentException) {
            emptyList()
        } catch (_: IOException) {
            emptyList()
        }
    }

    fun parse(content: String): List<LyricLine> {
        if (content.length > LIMIT) return emptyList()
        val text = if (content.trimStart('\uFEFF', ' ', '\r', '\n').startsWith('<')) {
            val attribute = lyricAttribute.find(content) ?: return emptyList()
            decodeEntities(attribute.groups[1]?.value ?: attribute.groupValues[2])
        } else content.removePrefix("\uFEFF")
        val adjustment = offset.find(text)?.groupValues?.get(1)?.toLong() ?: 0
        val lines = text.lineSequence().flatMap { row ->
            val qrc = qrcLine.matchEntire(row.trimEnd())
            if (qrc != null) sequenceOf(parseQrc(qrc, adjustment))
            else {
                val tags = lrcStamp.findAll(row).takeWhile { it.range.first == 0 || row[it.range.first - 1] == ']' }.toList()
                val lyric = tags.lastOrNull()?.let { row.substring(it.range.last + 1).trim() }.orEmpty()
                if (lyric.isBlank()) emptySequence()
                else tags.asSequence().map { tag ->
                    val ms = tag.groupValues[1].toLong() * 60_000 + tag.groupValues[2].toLong() * 1000 +
                        tag.groupValues[3].padEnd(3, '0').toLong()
                    val start = (ms + adjustment).coerceAtLeast(0)
                    LyricLine(lyric, start, start)
                }
            }
        }.filter { it.text.isNotBlank() }.sortedBy { it.startMs }.toList()
        return lines.mapIndexed { index, line ->
            if (line.endMs > line.startMs) line
            else line.copy(endMs = lines.getOrNull(index + 1)?.startMs ?: (line.startMs + 3000))
        }
    }

    private fun parseQrc(match: MatchResult, adjustment: Long): LyricLine {
        val start = match.groupValues[1].toLong()
        val duration = match.groupValues[2].toLong()
        val timed = match.groupValues[3]
        var cursor = 0
        val words = qrcWord.findAll(timed).mapNotNull { stamp ->
            val word = timed.substring(cursor, stamp.range.first).replace("\r", "")
            cursor = stamp.range.last + 1
            val wordStart = stamp.groupValues[1].toLong() + adjustment
            val wordEnd = wordStart + stamp.groupValues[2].toLong()
            word.takeUnless(String::isEmpty)?.let {
                LyricWord(it, wordStart.coerceAtLeast(0), wordEnd.coerceAtLeast(0))
            }
        }.toList()
        val trailing = timed.substring(cursor).replace("\r", "")
        val lineText = (words.joinToString("") { it.text } + trailing).trim()
        val cleanWords = if (trailing.isNotBlank() && words.isNotEmpty()) {
            words + LyricWord(trailing, words.last().endMs, (start + duration + adjustment).coerceAtLeast(words.last().endMs))
        } else words
        return LyricLine(lineText, (start + adjustment).coerceAtLeast(0),
            (start + duration + adjustment).coerceAtLeast(0), cleanWords)
    }

    private fun decodeEntities(value: String) = entity.replace(value) { match ->
        val code = match.groupValues[1]
        when (code) {
            "quot" -> "\""
            "apos" -> "'"
            "amp" -> "&"
            "lt" -> "<"
            "gt" -> ">"
            else -> {
                val point = if (code.startsWith("#x")) code.substring(2).toIntOrNull(16)
                else code.substring(1).toIntOrNull()
                if (point != null && Character.isValidCodePoint(point) && point !in 0xd800..0xdfff)
                    String(Character.toChars(point)) else match.value
            }
        }
    }
}
