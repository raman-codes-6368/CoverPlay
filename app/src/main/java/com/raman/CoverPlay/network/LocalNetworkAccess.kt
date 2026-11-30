package com.raman.CoverPlay.network

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Android 17 (targetSdk 37) blocks every connection to a local-network address unless the app holds
 * ACCESS_LOCAL_NETWORK. The failure looks like a plain TCP timeout, so a blocked LAN stream surfaces as
 * "network connection timeout". Internet hosts are unaffected.
 */
object LocalNetwork {
    const val PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"

    fun needsPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= 37 &&
            ContextCompat.checkSelfPermission(context, PERMISSION) != PackageManager.PERMISSION_GRANTED

    fun isIpLiteral(host: String?): Boolean {
        val h = host?.trim('[', ']') ?: return false
        return IPV4.matches(h) || (':' in h && h.all { it.isLetterOrDigit() || it == ':' || it == '.' || it == '%' })
    }

    /** True for hosts that live on the user's LAN: RFC1918 / link-local IPs, ULA IPv6, .local names and bare hostnames. */
    fun isLocalHost(host: String?): Boolean {
        val h = host?.trim()?.trim('[', ']')?.lowercase().orEmpty()
        if (h.isEmpty() || h == "localhost" || h.startsWith("127.") || h == "::1") return false
        IPV4.matchEntire(h)?.let { m ->
            val a = m.groupValues[1].toInt(); val b = m.groupValues[2].toInt()
            return a == 10 || (a == 172 && b in 16..31) || (a == 192 && b == 168) || (a == 169 && b == 254)
        }
        if (':' in h) return h.startsWith("fc") || h.startsWith("fd") ||
            h.startsWith("fe8") || h.startsWith("fe9") || h.startsWith("fea") || h.startsWith("feb")
        return h.endsWith(".local") || h.endsWith(".lan") || h.endsWith(".home.arpa") || '.' !in h
    }

    /** Pulls the host out of a possibly scheme-less user-typed URL. */
    fun hostOf(raw: String): String {
        val noScheme = raw.trim().substringAfter("://")
        val authority = noScheme.substringBefore('/').substringBefore('?').substringBefore('#').substringAfterLast('@')
        return if (authority.startsWith("[")) authority.substringBefore(']').trimStart('[')
        else authority.substringBefore(':')
    }

    private val IPV4 = Regex("""(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})""")
}

class LocalNetworkAccess internal constructor(
    private val context: Context,
    private val launch: () -> Unit
) {
    internal var pending: (() -> Unit)? = null

    /** Runs [then] once local-network access is settled (granted, denied, or not needed for this host). */
    fun ensure(host: String?, then: () -> Unit) {
        if (!LocalNetwork.isLocalHost(host) || !LocalNetwork.needsPermission(context)) { then(); return }
        pending = then
        launch()
    }
}

@Composable
fun rememberLocalNetworkAccess(): LocalNetworkAccess {
    val context = LocalContext.current
    val holder = remember { arrayOfNulls<LocalNetworkAccess>(1) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        val next = holder[0]?.pending
        holder[0]?.pending = null
        next?.invoke()
    }
    return remember {
        LocalNetworkAccess(context) { launcher.launch(LocalNetwork.PERMISSION) }.also { holder[0] = it }
    }
}
