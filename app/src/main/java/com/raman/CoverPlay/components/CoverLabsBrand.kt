package com.raman.CoverPlay.components

import android.content.Intent
import com.raman.CoverPlay.ui.theme.SmoothCornerShape
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raman.CoverPlay.R
import com.raman.CoverPlay.ui.theme.LocalAppUiSettings

const val COVERLABS_TAGLINE = "DIGITAL EXPERIENCES, REFINED."
private const val COVERLABS_URL = "https://github.com/raman-codes-6368"

private fun openCoverLabs(context: android.content.Context) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(COVERLABS_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** The CoverLabs spectrum "C". [mono] draws a single-colour version tinted with [tint]. */
@Composable
fun CoverLabsLogo(modifier: Modifier = Modifier, size: Dp = 48.dp, mono: Boolean = false, tint: Color = Color.White) {
    if (mono) {
        Icon(painterResource(R.drawable.ic_coverlabs_logo_mono), contentDescription = "CoverLabs", tint = tint, modifier = modifier.size(size))
    } else {
        Image(painterResource(R.drawable.ic_coverlabs_logo), contentDescription = "CoverLabs", modifier = modifier.size(size))
    }
}

@Composable
fun CoverLabsWordmark(modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.titleLarge, color: Color = LocalAppUiSettings.current.palette.textPrimary) {
    Row(modifier = modifier) {
        Text("Cover", style = style.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp), color = color)
        Text("Labs", style = style.copy(fontWeight = FontWeight.Medium, letterSpacing = (-0.3).sp), color = color.copy(alpha = 0.72f))
    }
}

/** Centered "Made by CoverLabs" signature for footers and splash: logo on top, credit line below. */
@Composable
fun CoverLabsMadeBy(modifier: Modifier = Modifier, showTagline: Boolean = true, clickable: Boolean = true) {
    val context = LocalContext.current
    val p = LocalAppUiSettings.current.palette
    Column(
        modifier = modifier
            .clip(SmoothCornerShape(16.dp))
            .then(if (clickable) Modifier.clickable { openCoverLabs(context) } else Modifier)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CoverLabsLogo(size = 44.dp)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Made by",
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.2.sp),
                color = p.textTertiary
            )
            CoverLabsWordmark(style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
        }
        if (showTagline) {
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(modifier = Modifier.width(24.dp), color = p.outlineMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                COVERLABS_TAGLINE,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 2.2.sp, fontWeight = FontWeight.Medium),
                color = p.textTertiary.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Brand header for Settings → About App. */
@Composable
fun CoverLabsBrandCard(appName: String, version: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val ui = LocalAppUiSettings.current
    val p = ui.palette
    CoverPlaySelectableCard(modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp), onClick = { openCoverLabs(context) }) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CoverLabsLogo(size = 76.dp)
            Spacer(Modifier.height(16.dp))
            CoverLabsWordmark(style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(6.dp))
            Text(
                COVERLABS_TAGLINE,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold),
                color = p.textTertiary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    appName,
                    style = MaterialTheme.typography.labelLarge,
                    color = ui.accent,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(ui.accent.copy(alpha = 0.16f)).padding(horizontal = 14.dp, vertical = 6.dp)
                )
                Text(
                    "v$version",
                    style = MaterialTheme.typography.labelLarge,
                    color = p.textSecondary,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(p.containerHighest).padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(20.dp))
            HorizontalDivider(modifier = Modifier.width(48.dp), color = p.outlineFaint)
            Spacer(Modifier.height(16.dp))
            Text("Made by CoverLabs", style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                "A product studio building refined, fast and thoughtful Android apps.",
                style = MaterialTheme.typography.bodySmall,
                color = p.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "DEVELOPER",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold),
                color = p.textTertiary
            )
            Spacer(Modifier.height(2.dp))
            Text("Raman Singh", style = MaterialTheme.typography.titleSmall, color = p.textPrimary)
        }
    }
}
