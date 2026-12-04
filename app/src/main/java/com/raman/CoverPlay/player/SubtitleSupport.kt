package com.raman.CoverPlay.player

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.media3.common.MimeTypes
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

/** A subtitle that has been copied into app storage, normalised to UTF-8 and ready for ExoPlayer. */
data class CachedSubtitle(val file: File, val mimeType: String, val label: String, val text: String = "")

/**
 * Everything the player needs to take a subtitle from "somewhere" (a content:// URI from the file
 * picker, a file next to the video, or an http(s) link from an online provider) to a file ExoPlayer
 * can always read.
 *
 * Why copy instead of handing the original URI to ExoPlayer:
 *  - temporary download links expire and sometimes carry no file extension, so the format can't be guessed
 *  - lots of subtitles are not UTF-8 (ExoPlayer assumes UTF-8 and shows garbage otherwise)
 *  - some providers serve gzip/zip
 *  - on Android 11+ a raw file:// path next to the video often isn't readable by the app any more
 */
object SubtitleSupport {
    val EXTENSIONS = setOf("srt", "vtt", "ass", "ssa", "ttml", "dfxp", "xml", "sub", "sbv", "lrc", "txt")

    private const val MAX_BYTES = 8 * 1024 * 1024
    private const val USER_AGENT = "CoverPlay/3 (Android)"

    fun mimeFromName(name: String?): String? {
        val n = name?.lowercase() ?: return null
        return when {
            n.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            n.endsWith(".ass") || n.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            n.endsWith(".ttml") || n.endsWith(".dfxp") || n.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
            n.endsWith(".srt") -> MimeTypes.APPLICATION_SUBRIP
            else -> null
        }
    }

    /** Looks at the content first (it is the only thing that's always right), then falls back to the name. */
    fun sniffMime(text: String, nameHint: String?): String {
        val head = text.take(2048).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        return when {
            head.startsWith("WEBVTT") -> MimeTypes.TEXT_VTT
            head.contains("[Script Info]", ignoreCase = true) || head.contains("[V4+ Styles]", ignoreCase = true) -> MimeTypes.TEXT_SSA
            head.startsWith("<?xml") || head.startsWith("<tt", ignoreCase = true) -> MimeTypes.APPLICATION_TTML
            else -> mimeFromName(nameHint) ?: MimeTypes.APPLICATION_SUBRIP
        }
    }

    private fun extFor(mime: String) = when (mime) {
        MimeTypes.TEXT_VTT -> "vtt"
        MimeTypes.TEXT_SSA -> "ass"
        MimeTypes.APPLICATION_TTML -> "ttml"
        else -> "srt"
    }

    /** Decodes bytes of unknown charset to text: BOMs first, then strict UTF-8, then a legacy fallback. */
    fun decode(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte())
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte())
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte())
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        try {
            return Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) {
        }
        val legacy = runCatching { Charset.forName("windows-1252") }.getOrDefault(Charsets.ISO_8859_1)
        return String(bytes, legacy)
    }

    private fun readCapped(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > MAX_BYTES) throw IOException("Subtitle file is too large")
        }
        return out.toByteArray()
    }

    /** Un-gzips / unzips if needed and returns the raw subtitle bytes. */
    private fun unwrap(raw: ByteArray): Pair<ByteArray, String?> {
        if (raw.size > 2 && raw[0] == 0x1F.toByte() && raw[1] == 0x8B.toByte()) {
            return readCapped(GZIPInputStream(raw.inputStream())) to null
        }
        if (raw.size > 3 && raw[0] == 'P'.code.toByte() && raw[1] == 'K'.code.toByte()) {
            ZipInputStream(raw.inputStream()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (!entry.isDirectory && entry.name.substringAfterLast('.').lowercase() in EXTENSIONS) {
                        return readCapped(zip) to entry.name.substringAfterLast('/')
                    }
                }
            }
            throw IOException("The archive doesn't contain a subtitle file")
        }
        return raw to null
    }

    private fun displayNameOf(context: Context, uri: Uri): String? = when (uri.scheme) {
        "content" -> runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment
        else -> uri.lastPathSegment
    }

    /** Blocking. Call from Dispatchers.IO. */
    fun importToCache(context: Context, uri: Uri, nameHint: String? = null): CachedSubtitle {
        val scheme = uri.scheme?.lowercase()
        var hint = nameHint
        val raw: ByteArray = when (scheme) {
            "http", "https" -> {
                val conn = (URL(uri.toString()).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = true
                    connectTimeout = 12_000
                    readTimeout = 20_000
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept", "*/*")
                }
                try {
                    val code = conn.responseCode
                    if (code !in 200..299) throw IOException("Download failed (HTTP $code)")
                    if (hint == null) {
                        hint = conn.getHeaderField("Content-Disposition")
                            ?.substringAfter("filename=", "")?.trim('"', ' ', ';')?.takeIf { it.isNotBlank() }
                            ?: uri.lastPathSegment
                    }
                    conn.inputStream.use { readCapped(it) }
                } finally {
                    conn.disconnect()
                }
            }
            "file" -> {
                val f = File(uri.path ?: throw IOException("Bad file path"))
                if (!f.canRead()) throw IOException("Android doesn't allow reading this file. Use \"Browse file manager\" instead.")
                if (hint == null) hint = f.name
                FileInputStream(f).use { readCapped(it) }
            }
            else -> {
                if (hint == null) hint = displayNameOf(context, uri)
                val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("Couldn't open the file")
                stream.use { readCapped(it) }
            }
        }

        if (raw.isEmpty()) throw IOException("The subtitle file is empty")
        val (bytes, innerName) = unwrap(raw)
        val text = decode(bytes)
        if (text.isBlank()) throw IOException("The subtitle file is empty")
        val name = innerName ?: hint
        val mime = sniffMime(text, name)

        val dir = File(context.cacheDir, "subtitles").apply { mkdirs() }
        // Keep the cache from growing forever.
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(40)?.forEach { runCatching { it.delete() } }

        val base = (name ?: "subtitle").substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9._-]+"), "_").take(60).ifBlank { "subtitle" }
        val file = File(dir, "${base}_${System.currentTimeMillis()}.${extFor(mime)}")
        file.writeText(text.replace("\r\n", "\n"), Charsets.UTF_8)

        val label = (name ?: "Subtitle").substringBeforeLast('.').take(48)
        return CachedSubtitle(file, mime, label, text)
    }
}

/** Turns "Movie.Name.2023.1080p.WEB-DL.x264-GROUP.mkv" into "Movie Name" for subtitle searches. */
fun cleanSubtitleQuery(fileName: String): String {
    var s = fileName.substringBeforeLast('.', fileName)
    s = s.replace(Regex("[._]+"), " ")
    // S01E02 style: keep the show name and the episode marker
    val ep = Regex("(?i)\\bS(\\d{1,2})E(\\d{1,3})\\b").find(s)
    if (ep != null) {
        return (s.substring(0, ep.range.first).trim() + " " + ep.value.uppercase()).trim()
    }
    val year = Regex("\\b(19|20)\\d{2}\\b").find(s)
    if (year != null && year.range.first > 0) s = s.substring(0, year.range.first)
    s = s.replace(
        Regex("(?i)\\b(2160p|1080p|720p|480p|4k|uhd|bluray|brrip|bdrip|webrip|web-dl|webdl|hdtv|hdrip|dvdrip|x264|x265|h264|h265|hevc|aac|ac3|dts|ddp?5\\.?1|10bit|remux|proper|repack|extended|unrated|yify|yts|rarbg)\\b.*"),
        ""
    )
    s = s.replace(Regex("\\[[^\\]]*\\]|\\([^)]*\\)"), " ").replace('-', ' ')
    return s.replace(Regex("\\s+"), " ").trim().ifBlank { fileName.substringBeforeLast('.', fileName) }
}
