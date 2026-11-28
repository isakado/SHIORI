package jp.isakado.shiori.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

private val ShioriColors = lightColorScheme(
    primary = Color(0xFF405447),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4E6DD),
    onPrimaryContainer = Color(0xFF202A23),
    secondary = Color(0xFF80683F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFECE5D7),
    onSecondaryContainer = Color(0xFF302818),
    tertiary = Color(0xFF805344),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEBDDD4),
    onTertiaryContainer = Color(0xFF33221B),
    background = Color(0xFFF4F0E7),
    onBackground = Color(0xFF29271F),
    surface = Color(0xFFFAF8F2),
    onSurface = Color(0xFF29271F),
    surfaceVariant = Color(0xFFE9E3D8),
    onSurfaceVariant = Color(0xFF504C42),
    outline = Color(0xFF817A6B),
    outlineVariant = Color(0xFFD4CDBF),
)

private val ShioriTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = FontFamily.Serif),
        displayMedium = displayMedium.copy(fontFamily = FontFamily.Serif),
        displaySmall = displaySmall.copy(fontFamily = FontFamily.Serif),
        headlineLarge = headlineLarge.copy(fontFamily = FontFamily.Serif),
        headlineMedium = headlineMedium.copy(fontFamily = FontFamily.Serif),
        headlineSmall = headlineSmall.copy(fontFamily = FontFamily.Serif),
        titleLarge = titleLarge.copy(fontFamily = FontFamily.Serif),
        titleMedium = titleMedium.copy(fontFamily = FontFamily.Serif),
        titleSmall = titleSmall.copy(fontFamily = FontFamily.Serif),
    )
}

private val ShioriShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
)

@Composable
fun ShioriTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ShioriColors,
        typography = ShioriTypography,
        shapes = ShioriShapes,
        content = content,
    )
}
