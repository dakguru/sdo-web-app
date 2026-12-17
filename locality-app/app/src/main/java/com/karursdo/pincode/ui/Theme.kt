package com.karursdo.pincode.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.karursdo.pincode.R

/* India Post–inspired palette: postal red, deep navy, warm gold, soft greys. */
object C {
    val Red = Color(0xFFC8102E)
    val RedDeep = Color(0xFF9E0B23)
    val RedSoft = Color(0xFFFFF1F3)
    val Navy = Color(0xFF0F1F3D)
    val Navy2 = Color(0xFF1B3260)
    val Navy3 = Color(0xFF2B4C8C)
    val Gold = Color(0xFFE0B44C)
    val GoldSoft = Color(0xFFFFF7E3)
    val Bg = Color(0xFFF5F6F9)
    val Card = Color.White
    val Line = Color(0xFFE6E9EF)
    val Line2 = Color(0xFFF0F2F6)
    val Ink = Color(0xFF101828)
    val Ink2 = Color(0xFF344054)
    val Muted = Color(0xFF667085)
    val Faint = Color(0xFF98A2B3)
    val Ok = Color(0xFF12B76A)
    val OkDeep = Color(0xFF067647)
    val OkSoft = Color(0xFFECFDF3)
    val Warn = Color(0xFFF79009)
    val WarnDeep = Color(0xFFB54708)
    val WarnSoft = Color(0xFFFFFAEB)
    val Bad = Color(0xFFD92D20)
    val BadSoft = Color(0xFFFEF3F2)
    val Blue = Color(0xFF2E5BDB)
    val BlueSoft = Color(0xFFEEF4FF)
    val Violet = Color(0xFF5925DC)
    val VioletSoft = Color(0xFFF4F3FF)

    val HeroBrush = Brush.linearGradient(listOf(Color(0xFF1B3260), Color(0xFF0F1F3D), Color(0xFF0A1630)))
    val RedBrush = Brush.linearGradient(listOf(Color(0xFFE11D48), Color(0xFFC8102E), Color(0xFF9E0B23)))
    val GoldBrush = Brush.horizontalGradient(listOf(Color(0xFFC8102E), Color(0xFFE0B44C)))
}

@OptIn(ExperimentalTextApi::class)
private fun jakarta(w: Int) = Font(R.font.jakarta, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
@OptIn(ExperimentalTextApi::class)
private fun inter(w: Int) = Font(R.font.inter, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val Display = FontFamily(listOf(500, 600, 700, 800).map { jakarta(it) })
val Body = FontFamily(listOf(400, 500, 600, 700).map { inter(it) })

private val T = Typography(
    displaySmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.6).sp),
    headlineSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 23.sp, lineHeight = 29.sp, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, lineHeight = 25.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 19.sp),
    bodyLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 13.5.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 10.5.sp, lineHeight = 13.sp, letterSpacing = 0.6.sp),
)

/** Big, tabular PIN digits. */
val PinStyle = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp,
    fontFeatureSettings = "tnum")

@Composable
fun PinTheme(content: @Composable () -> Unit) {
    // Auto-compact: the layout is designed for a 411 dp-wide phone. On a narrower screen (a small phone, or a
    // large "Display size" setting) everything — cards, icons, spacing and text — is scaled down together so
    // the layout fits exactly as designed; tablets get a slightly roomier scale. A very large system font
    // size is capped so labels never overflow their cards.
    val sys = androidx.compose.ui.platform.LocalDensity.current
    val dm = androidx.compose.ui.platform.LocalContext.current.resources.displayMetrics
    androidx.compose.ui.platform.LocalConfiguration.current            // recompose on rotation / display changes
    val widthDp = minOf(dm.widthPixels, dm.heightPixels) / sys.density
    val scale = when {
        widthDp >= 600f -> 1.1f
        else -> (widthDp / 411f).coerceIn(.66f, 1f)
    }
    val density = androidx.compose.ui.unit.Density(density = sys.density * scale, fontScale = sys.fontScale.coerceIn(.85f, 1.3f))
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides density) { PinThemeInner(content) }
}

@Composable
private fun PinThemeInner(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = C.Red, onPrimary = Color.White, primaryContainer = C.RedSoft, onPrimaryContainer = C.RedDeep,
            secondary = C.Navy, onSecondary = Color.White, secondaryContainer = Color(0xFFE8EDF7), onSecondaryContainer = C.Navy,
            tertiary = C.Gold, background = C.Bg, onBackground = C.Ink, surface = C.Card, onSurface = C.Ink,
            surfaceVariant = C.Line2, onSurfaceVariant = C.Muted, outline = C.Line, outlineVariant = C.Line2,
            error = C.Bad, surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerLow = C.Bg,
        ),
        typography = T,
        content = content,
    )
}
