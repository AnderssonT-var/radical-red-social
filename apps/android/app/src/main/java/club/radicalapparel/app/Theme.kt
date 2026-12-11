package club.radicalapparel.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.em

object C {
    val Bg = Color(0xFF0B0B0D)
    val Bg2 = Color(0xFF101013)
    val Card = Color(0xFF151519)
    val Card2 = Color(0xFF1D1D22)
    val Line = Color(0xFF26262C)
    val Line2 = Color(0xFF33333B)
    val Text = Color(0xFFF5F5F7)
    val Mut = Color(0xFF9A9AA5)
    val Mut2 = Color(0xFF6E6E79)
    val Orange = Color(0xFFFF5A1F)
    val Orange2 = Color(0xFFFF7A2E)
    val OrangeD = Color(0xFFC2410C)
    val OrangeA = Color(0x24FF5A1F)
    val Green = Color(0xFF34D27B)
    val Amber = Color(0xFFF5A524)
    val Red = Color(0xFFFF4D4F)
    val Grad = Brush.linearGradient(listOf(Color(0xFFFF7A2E), Color(0xFFFF5A1F), Color(0xFFF03C0A)))
}

val Inter = FontFamily(
    Font(R.font.inter_medium, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_semibold, FontWeight.Bold),
    Font(R.font.inter_extrabold, FontWeight.ExtraBold),
    Font(R.font.inter_extrabold, FontWeight.Black),
)

private fun t(size: Int, w: FontWeight, lh: Int = size + 6, ls: Double = 0.0) =
    TextStyle(fontFamily = Inter, fontWeight = w, fontSize = size.sp, lineHeight = (lh.toFloat() / size).em, letterSpacing = ls.sp, color = C.Text)

private val RadicalType = Typography(
    displayLarge = t(40, FontWeight.ExtraBold, 44, -1.0),
    headlineLarge = t(30, FontWeight.ExtraBold, 34, -0.8),
    headlineMedium = t(24, FontWeight.ExtraBold, 28, -0.5),
    headlineSmall = t(20, FontWeight.ExtraBold, 24, -0.4),
    titleLarge = t(18, FontWeight.ExtraBold, 22, -0.3),
    titleMedium = t(16, FontWeight.Bold, 21),
    titleSmall = t(14, FontWeight.Bold, 19),
    bodyLarge = t(16, FontWeight.Medium, 23),
    bodyMedium = t(14, FontWeight.Medium, 20),
    bodySmall = t(12, FontWeight.Medium, 16),
    labelLarge = t(14, FontWeight.Bold, 18),
    labelMedium = t(12, FontWeight.SemiBold, 16),
    labelSmall = t(11, FontWeight.SemiBold, 14, 0.3),
)

private val Scheme: ColorScheme = darkColorScheme(
    primary = C.Orange, onPrimary = Color.White,
    secondary = C.Orange2, onSecondary = Color.White,
    background = C.Bg, onBackground = C.Text,
    surface = C.Card, onSurface = C.Text,
    surfaceVariant = C.Card2, onSurfaceVariant = C.Mut,
    outline = C.Line2, outlineVariant = C.Line,
    error = C.Red,
)

@Composable
fun RadicalTheme(content: @Composable () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val dark = isSystemInDarkTheme() // la marca siempre es oscura
    MaterialTheme(colorScheme = Scheme, typography = RadicalType, content = content)
}
