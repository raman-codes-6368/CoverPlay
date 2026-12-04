@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.raman.CoverPlay.update

import android.widget.Toast
import com.raman.CoverPlay.ui.theme.SmoothCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.raman.CoverPlay.R
import com.raman.CoverPlay.formatSize
import com.raman.CoverPlay.ui.theme.CoverPlayDialog
import com.raman.CoverPlay.ui.theme.CoverPlayDialogButton
import com.raman.CoverPlay.ui.theme.CoverPlayDialogButtonStyle
import com.raman.CoverPlay.ui.theme.CoverPlayUiPrefs
import com.raman.CoverPlay.ui.theme.LocalAppUiSettings
import kotlinx.coroutines.delay

/** Turns GitHub-flavoured markdown release notes into calm plain text. */
private fun plainNotes(md: String): String =
    md.lines().joinToString("\n") { line ->
        line.trim()
            .replace(Regex("^#{1,6}\\s*"), "")
            .replace(Regex("^[-*]\\s+"), "• ")
            .replace("**", "").replace("__", "").replace("`", "")
            .replace(Regex("\\[([^\\]]+)\\]\\([^)]*\\)"), "$1")
    }.replace(Regex("\n{3,}"), "\n\n").trim()

@Composable
fun CoverPlayUpdateDialog(info: UpdateInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val ui = LocalAppUiSettings.current
    var downloadId by remember { mutableStateOf<Long?>(null) }
    var state by remember { mutableStateOf<DownloadState>(DownloadState.Idle) }
    var waitingForPermission by remember { mutableStateOf(false) }
    var autoInstallStarted by remember { mutableStateOf(false) }

    fun startInstall(file: java.io.File) {
        if (!UpdateInstaller.canInstall(context)) {
            waitingForPermission = true
            Toast.makeText(context, "Allow CoverPlay to install apps, then tap Install again", Toast.LENGTH_LONG).show()
            UpdateInstaller.openInstallPermissionSettings(context)
        } else if (!UpdateInstaller.install(context, file)) {
            state = DownloadState.Error("Couldn't open the installer")
        }
    }

    LaunchedEffect(downloadId) {
        val id = downloadId ?: return@LaunchedEffect
        while (true) {
            val s = UpdateInstaller.progress(context, id, info)
            state = s
            if (s is DownloadState.Done) {
                if (!autoInstallStarted) { autoInstallStarted = true; startInstall(s.file) }
                break
            }
            if (s is DownloadState.Error) break
            delay(250)
        }
    }

    CoverPlayDialog(
        onDismiss = {
            // Closing mid-download cancels it so we never leave a half-file behind.
            if (state is DownloadState.Running) downloadId?.let { UpdateInstaller.cancel(context, it) }
            onDismiss()
        },
        title = "Update available",
        icon = painterResource(R.drawable.ic_updates)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VersionChip("v${UpdateChecker.installedVersion(context)}", highlighted = false)
            Text("→", style = MaterialTheme.typography.titleMedium, color = ui.palette.textTertiary, modifier = Modifier.padding(top = 4.dp))
            VersionChip("v${info.versionName}", highlighted = true)
            if (info.apkSize > 0) {
                Spacer(Modifier.weight(1f))
                Text(
                    formatSize(info.apkSize),
                    style = MaterialTheme.typography.labelMedium,
                    color = ui.palette.textTertiary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        val notes = remember(info.notes) { plainNotes(info.notes) }
        if (notes.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Text("What's new", style = MaterialTheme.typography.labelLarge, color = ui.accent)
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 190.dp)
                    .clip(SmoothCornerShape(16.dp))
                    .background(ui.palette.containerHighest.copy(alpha = 0.6f))
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                Text(notes, style = MaterialTheme.typography.bodyMedium, color = ui.palette.textSecondary)
            }
        }

        val s = state
        if (s is DownloadState.Running) {
            Spacer(Modifier.height(16.dp))
            LinearWavyProgressIndicator(
                progress = { s.fraction },
                modifier = Modifier.fillMaxWidth(),
                color = ui.accent,
                trackColor = ui.accent.copy(alpha = 0.18f)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (s.total > 0) "${formatSize(s.downloaded)} of ${formatSize(s.total)}" else "Starting download…",
                style = MaterialTheme.typography.labelMedium,
                color = ui.palette.textTertiary
            )
        } else if (s is DownloadState.Error) {
            Spacer(Modifier.height(12.dp))
            Text(s.reason, style = MaterialTheme.typography.bodySmall, color = ui.palette.textSecondary)
        }

        Spacer(Modifier.height(18.dp))
        val hasApk = info.apkUrl != null
        val primaryText = when {
            !hasApk -> "View release"
            s is DownloadState.Running -> "Downloading…"
            s is DownloadState.Done || waitingForPermission -> "Install"
            s is DownloadState.Error -> "Try again"
            else -> "Download & install"
        }
        CoverPlayDialogButton(
            text = primaryText,
            enabled = s !is DownloadState.Running,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                when {
                    !hasApk -> { UpdateInstaller.openReleasePage(context, info.pageUrl); onDismiss() }
                    s is DownloadState.Done -> startInstall(s.file)
                    else -> {
                        autoInstallStarted = false
                        state = DownloadState.Running(0f, 0L, info.apkSize)
                        runCatching { UpdateInstaller.start(context, info) }
                            .onSuccess { downloadId = it }
                            .onFailure { state = DownloadState.Error(it.message ?: "Couldn't start the download") }
                    }
                }
            }
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            CoverPlayDialogButton(
                text = "Later",
                style = CoverPlayDialogButtonStyle.Secondary,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (state is DownloadState.Running) downloadId?.let { UpdateInstaller.cancel(context, it) }
                    onDismiss()
                }
            )
            CoverPlayDialogButton(
                text = "Skip version",
                style = CoverPlayDialogButtonStyle.Secondary,
                modifier = Modifier.weight(1f),
                enabled = s !is DownloadState.Running,
                onClick = {
                    CoverPlayUiPrefs.skippedUpdateVersion = info.versionName
                    onDismiss()
                }
            )
        }
        if (hasApk) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Prefer the browser? Open the release page instead.",
                style = MaterialTheme.typography.labelSmall,
                color = ui.accent,
                modifier = Modifier
                    .clip(SmoothCornerShape(8.dp))
                    .clickable { UpdateInstaller.openReleasePage(context, info.pageUrl) }
                    .padding(vertical = 6.dp, horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun VersionChip(text: String, highlighted: Boolean) {
    val ui = LocalAppUiSettings.current
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (highlighted) ui.accent.copy(alpha = 0.20f) else ui.palette.containerHighest)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (highlighted) ui.accent else ui.palette.textSecondary
        )
    }
}
