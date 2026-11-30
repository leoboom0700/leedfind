package app.leadfinder

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

private val Light = lightColorScheme(
    primary = Color(0xFF2B4C6F), onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE5EF), onPrimaryContainer = Color(0xFF1B3550),
    background = Color(0xFFF6F7F9), onBackground = Color(0xFF1C2024),
    surface = Color.White, onSurface = Color(0xFF1C2024), onSurfaceVariant = Color(0xFF5B636C),
    outline = Color(0xFFD3D8DE), outlineVariant = Color(0xFFE4E7EB), error = Color(0xFFB3261E),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8FB0D1), onPrimary = Color(0xFF10253A),
    primaryContainer = Color(0xFF243C54), onPrimaryContainer = Color(0xFFDCE5EF),
    background = Color(0xFF14171A), onBackground = Color(0xFFE3E6EA),
    surface = Color(0xFF1B1F23), onSurface = Color(0xFFE3E6EA), onSurfaceVariant = Color(0xFF9AA3AD),
    outline = Color(0xFF3A4148), outlineVariant = Color(0xFF2A3036), error = Color(0xFFF2B8B5),
)

/** Табличные цифры для телефонов, рейтингов, счётчиков и координат. */
val Num = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(2.dp), small = RoundedCornerShape(4.dp),
            medium = RoundedCornerShape(4.dp), large = RoundedCornerShape(6.dp),
        ),
        content = content,
    )
}
