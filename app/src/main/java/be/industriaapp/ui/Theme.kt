package be.industriaapp.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Navy = Color(0xFF092059)
val NavyBright = Color(0xFF2747A8)

/** The red of the logo, a little brighter so that it also stands out on black. */
val LogoRed = Color(0xFFD23850)

private val light = lightColorScheme(
    primary = Navy, onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE4FB), onPrimaryContainer = Navy,
    secondary = Color(0xFF3F5387), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDE4FB), onSecondaryContainer = Navy,
    tertiary = Color(0xFF9D2E42), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFBDDE2), onTertiaryContainer = Color(0xFF5A1722),
    background = Color(0xFFF6F7FC), onBackground = Color(0xFF141A2B),
    surface = Color(0xFFF6F7FC), onSurface = Color(0xFF141A2B),
    surfaceVariant = Color(0xFFE6E9F4), onSurfaceVariant = Color(0xFF4C556F),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFEEF0F9), surfaceContainerHigh = Color(0xFFE8EBF5),
    surfaceContainerHighest = Color(0xFFE2E6F2), outlineVariant = Color(0xFFD3D8E8),
)

/** Black and neutral greys, with colour only for accents. */
private val dark = darkColorScheme(
    primary = Color(0xFF82A8FF), onPrimary = Color(0xFF06122E),
    primaryContainer = Color(0xFF2A2A2A), onPrimaryContainer = Color(0xFFF1F1F1),
    secondary = Color(0xFFC8C8C8), onSecondary = Color(0xFF1C1C1C),
    secondaryContainer = Color(0xFF303030), onSecondaryContainer = Color(0xFFF1F1F1),
    tertiary = Color(0xFFFF8A9A), onTertiary = Color(0xFF3D0010),
    tertiaryContainer = Color(0xFF5A1722), onTertiaryContainer = Color(0xFFFFDADF),
    background = Color.Black, onBackground = Color(0xFFEDEDED),
    surface = Color.Black, onSurface = Color(0xFFEDEDED), surfaceTint = Color.White,
    surfaceVariant = Color(0xFF262626), onSurfaceVariant = Color(0xFFB8B8B8),
    surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF161616),
    surfaceContainer = Color.Black, surfaceContainerHigh = Color(0xFF202020),
    surfaceContainerHighest = Color(0xFF2A2A2A), outline = Color(0xFF8C8C8C), outlineVariant = Color(0xFF3A3A3A),
)

/** The background of banners: Industria's blue, or grey in dark mode. */
val banner: Color
    @Composable get() = if (MaterialTheme.colorScheme.background == Color.Black) Color(0xFF1C1C1C) else Navy
val bannerBright: Color
    @Composable get() = if (MaterialTheme.colorScheme.background == Color.Black) Color(0xFF3A3A3A) else NavyBright

private val base = Typography()
private val type = base.copy(
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    // Material spaces letters widely, which makes long texts hard to read and labels too wide.
    bodyLarge = base.bodyLarge.copy(letterSpacing = 0.1.sp),
    bodyMedium = base.bodyMedium.copy(letterSpacing = 0.1.sp),
    bodySmall = base.bodySmall.copy(letterSpacing = 0.1.sp),
    labelMedium = base.labelMedium.copy(letterSpacing = 0.sp),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
)

@Composable
fun IndustriaTheme(darkMode: Boolean = false, content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (darkMode) dark else light,
    typography = type,
    shapes = Shapes(medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(24.dp)),
    content = content,
)
