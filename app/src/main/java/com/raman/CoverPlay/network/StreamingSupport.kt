package com.raman.CoverPlay.network

import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol

/**
 * Everything the player needs to open http(s) links quickly and reliably.
 *
 * Why this exists (compared with mpv/ffmpeg, which opens the same links instantly):
 *  - OkHttp 4 tries the addresses of a host strictly one after another. If the device has an IPv6 address
 *    for a host but no working IPv6 route (very common on mobile data / some Wi-Fi), the first attempt hangs
 *    until the connect timeout and only then falls back to IPv4. That is the "loads late" symptom.
 *    [FastFallbackDns] puts IPv4 first so the working route is tried immediately.
 *  - A fixed browser User-Agent is rejected by some servers/CDNs (403/406) while a plain media-player UA is
 *    accepted, and vice versa. [userAgentInterceptor] lets the player rotate the UA when a link is refused.
 *  - The default load control waits for 2.5 s of media before starting; [fastStartLoadControl] starts at 1 s.
 *  - One shared client keeps TCP/TLS connections alive between the probe, the seek preview and the player.
 */
object StreamHttp {

    /** User-Agents tried in order. Index is advanced by [rotateUserAgent] when a server refuses a request. */
    private val USER_AGENTS = listOf(
        "Lavf/61.7.100",
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36",
        "VLC/3.0.20 LibVLC/3.0.20",
        "CoverPlay"
    )

    @Volatile private var uaIndex = 0

    fun currentUserAgent(): String = USER_AGENTS[uaIndex % USER_AGENTS.size]

    /** Switches to the next User-Agent. Returns false once every one has been tried. */
    @Synchronized
    fun rotateUserAgent(): Boolean {
        if (uaIndex >= USER_AGENTS.size - 1) return false
        uaIndex++
        return true
    }

    @Synchronized
    fun resetUserAgent() { uaIndex = 0 }

    private val userAgentInterceptor = Interceptor { chain ->
        val req = chain.request()
        chain.proceed(
            req.newBuilder()
                .header("User-Agent", currentUserAgent())
                .apply { if (req.header("Accept") == null) header("Accept", "*/*") }
                .build()
        )
    }

    /** IPv4 first, then IPv6, so a broken IPv6 route can't stall the connection for the whole connect timeout. */
    private object FastFallbackDns : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val all = Dns.SYSTEM.lookup(hostname)
            val (v4, other) = all.partition { it is Inet4Address }
            return v4 + other
        }
    }

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(FastFallbackDns)
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .addInterceptor(NetworkAuth.interceptor)
            .addInterceptor(userAgentInterceptor)
            .build()
    }

    @OptIn(UnstableApi::class)
    fun fastStartLoadControl(): LoadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            /* minBufferMs = */ 20_000,
            /* maxBufferMs = */ 60_000,
            /* bufferForPlaybackMs = */ 1_000,
            /* bufferForPlaybackAfterRebufferMs = */ 2_500
        )
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    /**
     * True when retrying the same link (possibly with another User-Agent) has a real chance of working:
     * flaky connections, timeouts, refused requests and servers that answer with an HTML error page.
     */
    @OptIn(UnstableApi::class)
    fun isRetryable(error: PlaybackException): Boolean = when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED -> true
        else -> false
    }

    /** True when the server refused the request, which is the cue to try a different User-Agent. */
    @OptIn(UnstableApi::class)
    fun looksLikeRefusal(error: PlaybackException): Boolean {
        val http = error.cause as? HttpDataSource.InvalidResponseCodeException
        if (http != null) return http.responseCode in listOf(400, 401, 403, 404, 406, 429, 451, 503)
        return error.errorCode == PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE ||
            error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
    }
}
