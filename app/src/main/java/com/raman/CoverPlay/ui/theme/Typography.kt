package com.raman.CoverPlay.ui.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.raman.CoverPlay.R

val GoogleSansFlexRounded = FontFamily(
    Font(R.font.google_sans_flex_rounded_light,     weight = FontWeight.Light),
    Font(R.font.google_sans_flex_rounded_regular,   weight = FontWeight.Normal),
    Font(R.font.google_sans_flex_rounded_medium,    weight = FontWeight.Medium),
    Font(R.font.google_sans_flex_rounded_semibold,  weight = FontWeight.SemiBold),
    Font(R.font.google_sans_flex_rounded_bold,      weight = FontWeight.Bold),
    Font(R.font.google_sans_flex_rounded_extrabold, weight = FontWeight.ExtraBold),
)

val InterFontFamily = FontFamily(
    Font(R.font.inter_regular,  weight = FontWeight.Light),
    Font(R.font.inter_regular,  weight = FontWeight.Normal),
    Font(R.font.inter_medium,   weight = FontWeight.Medium),
    Font(R.font.inter_semibold, weight = FontWeight.SemiBold),
    Font(R.font.inter_semibold, weight = FontWeight.Bold),
    Font(R.font.inter_semibold, weight = FontWeight.ExtraBold),
)

val PlusJakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans_light,     weight = FontWeight.Light),
    Font(R.font.plus_jakarta_sans_regular,   weight = FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium,    weight = FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold,  weight = FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold,      weight = FontWeight.Bold),
    Font(R.font.plus_jakarta_sans_extrabold, weight = FontWeight.ExtraBold),
)

enum class AppFont(val label: String, val tagline: String, val family: FontFamily) {
    GOOGLE_SANS_FLEX("Google Sans Flex", "Rounded, friendly · default", GoogleSansFlexRounded),
    INTER("Inter", "Neutral and crisp", InterFontFamily),
    PLUS_JAKARTA("Plus Jakarta Sans", "Warm and geometric", PlusJakartaFontFamily),
    SYSTEM("System", "Your phone's font", FontFamily.Default);

    companion object {
        fun fromName(name: String?): AppFont = entries.firstOrNull { it.name == name } ?: GOOGLE_SANS_FLEX
    }
}

val HeadingFontFamily = GoogleSansFlexRounded
val ContentFontFamily = GoogleSansFlexRounded
val SingleAppFontFamily = GoogleSansFlexRounded

private val CenteredLines = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

private fun role(
    weight: FontWeight,
    size: Int,
    lineHeight: Int,
    tracking: Float,
    tabular: Boolean = false,
    family: FontFamily = GoogleSansFlexRounded,
    lineBreak: LineBreak = LineBreak.Simple
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking.sp,
    lineHeightStyle = CenteredLines,
    lineBreak = lineBreak,
    fontFeatureSettings = if (tabular) "tnum" else null
)

/**
 * Type scale tuned for a media app: a clear jump between levels (display > headline > title > body > label),
 * slightly larger reading sizes than before, generous line height on body text, tighter tracking on big
 * sizes and open tracking on small ones, and sensible line breaking (balanced headings, calm paragraphs).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun cinematicTypography(font: AppFont? = null): Typography {
    val family = font?.family ?: GoogleSansFlexRounded
    val heading = LineBreak.Heading
    val paragraph = LineBreak.Paragraph
    val base = Typography(
        displayLarge  = role(FontWeight.SemiBold, 46, 54, -1.2f, tabular = true, family = family, lineBreak = heading),
        displayMedium = role(FontWeight.SemiBold, 38, 46, -1.0f, tabular = true, family = family, lineBreak = heading),
        displaySmall  = role(FontWeight.SemiBold, 32, 40, -0.8f, tabular = true, family = family, lineBreak = heading),

        headlineLarge  = role(FontWeight.Bold,     30, 38, -0.6f, family = family, lineBreak = heading),
        headlineMedium = role(FontWeight.Bold,     26, 33, -0.4f, family = family, lineBreak = heading),
        headlineSmall  = role(FontWeight.SemiBold, 22, 29, -0.3f, family = family, lineBreak = heading),

        titleLarge  = role(FontWeight.SemiBold, 19, 26, -0.2f, family = family, lineBreak = heading),
        titleMedium = role(FontWeight.SemiBold, 16, 22, 0.0f,  family = family, lineBreak = heading),
        titleSmall  = role(FontWeight.Medium,   14, 20, 0.1f,  family = family, lineBreak = heading),

        bodyLarge  = role(FontWeight.Normal, 16, 24, 0.1f,  family = family, lineBreak = paragraph),
        bodyMedium = role(FontWeight.Normal, 14, 21, 0.15f, family = family, lineBreak = paragraph),
        bodySmall  = role(FontWeight.Normal, 12, 18, 0.25f, family = family, lineBreak = paragraph),

        labelLarge  = role(FontWeight.SemiBold, 14, 20, 0.1f, family = family),
        labelMedium = role(FontWeight.Medium,   12, 16, 0.4f, family = family),
        labelSmall  = role(FontWeight.Medium,   11, 16, 0.5f, tabular = true, family = family),
    )
    // Material 3 Expressive "emphasized" styles: same size and metrics, one step heavier. Components such as
    // ButtonGroup, toggle buttons and the loading indicator read these, so they must come from the same family.
    fun TextStyle.bolder(w: FontWeight = FontWeight.Bold) = copy(fontWeight = w)
    return base.copy(
        displayLargeEmphasized = base.displayLarge.bolder(),
        displayMediumEmphasized = base.displayMedium.bolder(),
        displaySmallEmphasized = base.displaySmall.bolder(),
        headlineLargeEmphasized = base.headlineLarge.bolder(FontWeight.ExtraBold),
        headlineMediumEmphasized = base.headlineMedium.bolder(FontWeight.ExtraBold),
        headlineSmallEmphasized = base.headlineSmall.bolder(),
        titleLargeEmphasized = base.titleLarge.bolder(),
        titleMediumEmphasized = base.titleMedium.bolder(),
        titleSmallEmphasized = base.titleSmall.bolder(FontWeight.SemiBold),
        bodyLargeEmphasized = base.bodyLarge.bolder(FontWeight.SemiBold),
        bodyMediumEmphasized = base.bodyMedium.bolder(FontWeight.SemiBold),
        bodySmallEmphasized = base.bodySmall.bolder(FontWeight.SemiBold),
        labelLargeEmphasized = base.labelLarge.bolder(),
        labelMediumEmphasized = base.labelMedium.bolder(FontWeight.SemiBold),
        labelSmallEmphasized = base.labelSmall.bolder(FontWeight.SemiBold),
    )
}

val CinematicTypography: Typography get() = cinematicTypography()

val Typography.labelXs: TextStyle get() = labelSmall
val Typography.labelSm: TextStyle get() = labelSmall
val Typography.bodySm: TextStyle get() = bodySmall
val Typography.bodyMd: TextStyle get() = bodyMedium
val Typography.bodyLg: TextStyle get() = bodyLarge
val Typography.titleSm: TextStyle get() = titleSmall
val Typography.titleMd: TextStyle get() = titleMedium
val Typography.titleLg: TextStyle get() = titleLarge
val Typography.displaySm: TextStyle get() = displaySmall
val Typography.displayMd: TextStyle get() = displayMedium

val Typography.sectionOverline: TextStyle
    get() = labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, lineHeight = 16.sp)

val Typography.screenTitle: TextStyle
    get() = headlineLarge.copy(letterSpacing = (-0.5).sp)

val Typography.captionBadge: TextStyle
    get() = labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp)

val Typography.splashTagline: TextStyle
    get() = bodySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 3.5.sp)

val Typography.timeCode: TextStyle
    get() = labelMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp, fontFeatureSettings = "tnum")

val Typography.gestureFeedback: TextStyle
    get() = labelLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp, fontFeatureSettings = "tnum")
