@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.raman.CoverPlay.player

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.media3.common.text.Cue

/** One timed line of subtitle text. */
class SubCue(val startMs: Long, val endMs: Long, val text: String)

/** A subtitle track parsed by the app itself (does not depend on ExoPlayer's sideloading). */
class ExternalSubtitle(val id: String, val label: String, val cues: List<SubCue>) {
    fun cuesAt(positionMs: Long): List<Cue> {
        if (cues.isEmpty()) return emptyList()
        var lo = 0
        var hi = cues.size - 1
        var idx = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (cues[mid].startMs <= positionMs) { idx = mid; lo = mid + 1 } else hi = mid - 1
        }
        if (idx < 0) return emptyList()
        val active = ArrayList<String>(2)
        var i = idx
        var scanned = 0
        while (i >= 0 && scanned < 40) {
            val c = cues[i]
            if (positionMs < c.endMs) active.add(0, c.text)
            i--; scanned++
        }
        if (active.isEmpty()) return emptyList()
        return listOf(Cue.Builder().setText(styled(active.joinToString("\n"))).build())
    }

    private fun styled(raw: String): CharSequence {
        if (raw.indexOf('<') < 0) return raw
        val out = SpannableStringBuilder()
        var bold = -1; var italic = -1; var under = -1
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '<') {
                val end = raw.indexOf('>', i)
                if (end > i && end - i <= 24) {
                    val tag = raw.substring(i + 1, end).trim().lowercase()
                    when (tag) {
                        "b" -> if (bold < 0) bold = out.length
                        "i" -> if (italic < 0) italic = out.length
                        "u" -> if (under < 0) under = out.length
                        "/b" -> if (bold >= 0) { if (out.length > bold) out.setSpan(StyleSpan(Typeface.BOLD), bold, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); bold = -1 }
                        "/i" -> if (italic >= 0) { if (out.length > italic) out.setSpan(StyleSpan(Typeface.ITALIC), italic, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); italic = -1 }
                        "/u" -> if (under >= 0) { if (out.length > under) out.setSpan(UnderlineSpan(), under, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); under = -1 }
                    }
                    i = end + 1
                    continue
                }
            }
            out.append(ch)
            i++
        }
        if (bold >= 0 && out.length > bold) out.setSpan(StyleSpan(Typeface.BOLD), bold, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (italic >= 0 && out.length > italic) out.setSpan(StyleSpan(Typeface.ITALIC), italic, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (under >= 0 && out.length > under) out.setSpan(UnderlineSpan(), under, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return out
    }
}

/** Parses SRT, WebVTT, ASS/SSA, TTML/DFXP/XML, MicroDVD (.sub), SBV and LRC. The format is detected from the content. */
object SubtitleParser {
    private val SRT_TIME = Regex("""(?:(\d{1,3}):)?(\d{1,2}):(\d{1,2})(?:[,.:](\d{1,3}))?\s*-->\s*(?:(\d{1,3}):)?(\d{1,2}):(\d{1,2})(?:[,.:](\d{1,3}))?""")

    fun parse(text: String): List<SubCue> {
        val t = text.trimStart('\uFEFF', ' ', '\n', '\r', '\t').replace("\r\n", "\n").replace('\r', '\n')
        val head = t.take(4096)
        val cues: List<SubCue> = when {
            head.startsWith("WEBVTT") -> parseSrtLike(t, true)
            head.contains("[Script Info]", true) || head.contains("[V4+ Styles]", true) || head.contains("[Events]", true) -> parseAss(t)
            head.startsWith("<?xml") || head.startsWith("<tt", true) || head.contains("<tt ", true) || head.contains("<tt>", true) -> parseTtml(t)
            Regex("""^\{\d+\}\{\d*\}""", RegexOption.MULTILINE).containsMatchIn(head) -> parseMicroDvd(t)
            SRT_TIME.containsMatchIn(head) -> parseSrtLike(t, false)
            Regex("""^\d+:\d{2}:\d{2}\.\d{3},\d+:\d{2}:\d{2}\.\d{3}""", RegexOption.MULTILINE).containsMatchIn(head) -> parseSbv(t)
            Regex("""^\[\d{1,2}:\d{2}(?:[.:]\d{1,3})?\]""", RegexOption.MULTILINE).containsMatchIn(head) -> parseLrc(t)
            else -> parseSrtLike(t, false)
        }
        return cues.filter { it.text.isNotBlank() && it.endMs > it.startMs }.sortedBy { it.startMs }
    }

    private fun ms(h: String?, m: String, s: String, f: String?): Long {
        val frac = when {
            f.isNullOrEmpty() -> 0L
            f.length == 1 -> f.toLong() * 100
            f.length == 2 -> f.toLong() * 10
            else -> f.take(3).toLong()
        }
        return ((h?.takeIf { it.isNotEmpty() }?.toLong() ?: 0L) * 3600 + m.toLong() * 60 + s.toLong()) * 1000 + frac
    }

    private fun cleanMarkup(s: String): String =
        s.replace(Regex("""\{\\an?\d+\}"""), "")
            .replace(Regex("""<(?!/?[biuBIU]>)[^>]*>"""), "")
            .replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
            .trim()

    private fun parseSrtLike(t: String, vtt: Boolean): List<SubCue> {
        val out = ArrayList<SubCue>()
        val lines = t.split('\n')
        var i = 0
        while (i < lines.size) {
            val m = SRT_TIME.find(lines[i])
            if (m == null) { i++; continue }
            val g = m.groupValues
            val start = ms(g[1], g[2], g[3], g[4])
            val end = ms(g[5], g[6], g[7], g[8])
            i++
            val sb = StringBuilder()
            while (i < lines.size && lines[i].isNotBlank() && !SRT_TIME.containsMatchIn(lines[i])) {
                if (sb.isNotEmpty()) sb.append('\n')
                sb.append(lines[i])
                i++
            }
            // A bare cue number at the end belongs to the next block.
            var body = sb.toString()
            if (i < lines.size && SRT_TIME.containsMatchIn(lines[i])) {
                val ls = body.lines()
                if (ls.isNotEmpty() && ls.last().trim().matches(Regex("\\d+"))) body = ls.dropLast(1).joinToString("\n")
            }
            if (vtt && body.startsWith("NOTE")) continue
            out.add(SubCue(start, end, cleanMarkup(body)))
        }
        return out
    }

    private fun assTime(s: String): Long {
        val p = s.trim().split(':')
        if (p.size < 3) return 0L
        val sec = p[2].split('.')
        val cs = sec.getOrNull(1) ?: "0"
        val frac = when (cs.length) { 1 -> cs.toLong() * 100; 2 -> cs.toLong() * 10; else -> cs.take(3).toLong() }
        return (p[0].trim().toLong() * 3600 + p[1].trim().toLong() * 60 + sec[0].trim().toLong()) * 1000 + frac
    }

    private fun parseAss(t: String): List<SubCue> {
        val out = ArrayList<SubCue>()
        var inEvents = false
        var startIdx = 1; var endIdx = 2; var textIdx = 9; var fieldCount = 10
        for (raw in t.split('\n')) {
            val line = raw.trim()
            if (line.startsWith("[")) { inEvents = line.equals("[Events]", true); continue }
            if (!inEvents) continue
            if (line.startsWith("Format:", true)) {
                val f = line.substringAfter(':').split(',').map { it.trim().lowercase() }
                fieldCount = f.size
                startIdx = f.indexOf("start").takeIf { it >= 0 } ?: 1
                endIdx = f.indexOf("end").takeIf { it >= 0 } ?: 2
                textIdx = f.indexOf("text").takeIf { it >= 0 } ?: (f.size - 1)
            } else if (line.startsWith("Dialogue:", true)) {
                val parts = line.substringAfter(':').trimStart().split(',', limit = fieldCount)
                if (parts.size <= textIdx) continue
                try {
                    var txt = parts[textIdx]
                    // Drawing commands (\p1) are vector graphics, not text.
                    if (Regex("""\\p[1-9]""").containsMatchIn(txt)) continue
                    txt = txt.replace(Regex("""\{[^}]*\\i1[^}]*\}"""), "\u0001")
                    txt = txt.replace(Regex("""\{[^}]*\\i0[^}]*\}"""), "\u0002")
                    txt = txt.replace(Regex("""\{[^}]*\\b1[^}]*\}"""), "\u0003")
                    txt = txt.replace(Regex("""\{[^}]*\\b0[^}]*\}"""), "\u0004")
                    txt = txt.replace(Regex("""\{[^}]*\}"""), "")
                        .replace("\u0001", "<i>").replace("\u0002", "</i>").replace("\u0003", "<b>").replace("\u0004", "</b>")
                        .replace("\\N", "\n").replace("\\n", "\n").replace("\\h", " ")
                    out.add(SubCue(assTime(parts[startIdx]), assTime(parts[endIdx]), txt.trim()))
                } catch (_: Exception) {
                }
            }
        }
        return out
    }

    private fun ttmlTime(s: String?): Long? {
        if (s == null) return null
        val v = s.trim()
        Regex("""^(\d+):(\d{2}):(\d{2})(?:[.,](\d+))?$""").find(v)?.let {
            val g = it.groupValues
            return ms(g[1], g[2], g[3], g[4])
        }
        Regex("""^(\d+(?:\.\d+)?)(h|ms|m|s|f|t)$""").find(v)?.let {
            val n = it.groupValues[1].toDouble()
            return when (it.groupValues[2]) {
                "h" -> (n * 3_600_000).toLong()
                "m" -> (n * 60_000).toLong()
                "s" -> (n * 1000).toLong()
                "ms" -> n.toLong()
                else -> null
            }
        }
        return v.toDoubleOrNull()?.let { (it * 1000).toLong() }
    }

    private fun parseTtml(t: String): List<SubCue> {
        val out = ArrayList<SubCue>()
        val re = Regex("""<p\b([^>]*)>(.*?)</p>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        fun attr(a: String, name: String) = Regex("""\b$name\s*=\s*["']([^"']*)["']""").find(a)?.groupValues?.get(1)
        for (m in re.findAll(t)) {
            val a = m.groupValues[1]
            val start = ttmlTime(attr(a, "begin")) ?: continue
            val end = ttmlTime(attr(a, "end")) ?: ttmlTime(attr(a, "dur"))?.let { start + it } ?: continue
            var body = m.groupValues[2]
                .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("""<span[^>]*fontStyle\s*=\s*["']italic["'][^>]*>(.*?)</span>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "<i>$1</i>")
                .replace(Regex("""<(?!/?[biuBIU]>)[^>]*>"""), "")
                .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")
            out.add(SubCue(start, end, body.lines().joinToString("\n") { it.trim() }.trim()))
        }
        return out
    }

    private fun parseMicroDvd(t: String): List<SubCue> {
        val out = ArrayList<SubCue>()
        val re = Regex("""^\{(\d+)\}\{(\d*)\}(.*)$""")
        var fps = 23.976
        val rows = t.split('\n').mapNotNull { re.find(it.trim()) }
        rows.firstOrNull()?.let { f ->
            val maybe = f.groupValues[3].trim().toDoubleOrNull()
            if (maybe != null && maybe in 10.0..60.0 && f.groupValues[1] == "1") fps = maybe
        }
        for (m in rows) {
            val s = m.groupValues[1].toLong()
            val e = m.groupValues[2].toLongOrNull() ?: (s + 120)
            val txt = m.groupValues[3].replace("|", "\n").replace(Regex("""\{[^}]*\}"""), "")
            out.add(SubCue((s * 1000 / fps).toLong(), (e * 1000 / fps).toLong(), txt.trim()))
        }
        return out
    }

    private fun parseSbv(t: String): List<SubCue> {
        val out = ArrayList<SubCue>()
        val re = Regex("""^(\d+):(\d{2}):(\d{2})\.(\d{3}),(\d+):(\d{2}):(\d{2})\.(\d{3})$""")
        val lines = t.split('\n')
        var i = 0
        while (i < lines.size) {
            val m = re.find(lines[i].trim())
            if (m == null) { i++; continue }
            val g = m.groupValues
            i++
            val sb = StringBuilder()
            while (i < lines.size && lines[i].isNotBlank()) { if (sb.isNotEmpty()) sb.append('\n'); sb.append(lines[i]); i++ }
            out.add(SubCue(ms(g[1], g[2], g[3], g[4]), ms(g[5], g[6], g[7], g[8]), sb.toString().trim()))
        }
        return out
    }

    private fun parseLrc(t: String): List<SubCue> {
        val re = Regex("""^\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?\](.*)$""")
        val items = t.split('\n').mapNotNull { re.find(it.trim()) }.map {
            val g = it.groupValues
            ms(null, g[1], g[2], g[3]) to g[4].trim()
        }
        return items.mapIndexed { idx, (start, txt) ->
            val end = items.getOrNull(idx + 1)?.first ?: (start + 5000)
            SubCue(start, end, txt)
        }
    }
}
