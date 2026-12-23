package kz.sozup.app.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Violet = Color(0xFF6C5CE7)
val VioletLight = Color(0xFF8B7CF6)
val Ink = Color(0xFF191A2E)
val Amber = Color(0xFFFFB84D)

private val LightColors = lightColorScheme(
    primary = Violet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9E6FF),
    onPrimaryContainer = Color(0xFF3B2FA6),
    secondary = VioletLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9E6FF),
    onSecondaryContainer = Color(0xFF3B2FA6),
    tertiary = Color(0xFF9A5B00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEFD6),
    onTertiaryContainer = Color(0xFF6B3F00),
    background = Color(0xFFF7F8FC),
    onBackground = Ink,
    surface = Color(0xFFF7F8FC),
    onSurface = Ink,
    surfaceVariant = Color(0xFFECEDF5),
    onSurfaceVariant = Color(0xFF5C5E78),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFECEDF5),
    outline = Color(0xFF8487A3),
    outlineVariant = Color(0xFFDEE0EC),
    error = Color(0xFFC62F4B),
    onError = Color.White,
    errorContainer = Color(0xFFFFE3E8),
    onErrorContainer = Color(0xFF8C1730),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA99DFF),
    onPrimary = Color(0xFF1D1452),
    primaryContainer = Color(0xFF3A3180),
    onPrimaryContainer = Color(0xFFE6E1FF),
    secondary = VioletLight,
    onSecondary = Color(0xFF1D1452),
    secondaryContainer = Color(0xFF3A3180),
    onSecondaryContainer = Color(0xFFE6E1FF),
    tertiary = Amber,
    onTertiary = Color(0xFF442900),
    tertiaryContainer = Color(0xFF4A3412),
    onTertiaryContainer = Color(0xFFFFDDAE),
    background = Color(0xFF12131F),
    onBackground = Color(0xFFECECF6),
    surface = Color(0xFF12131F),
    onSurface = Color(0xFFECECF6),
    surfaceVariant = Color(0xFF2A2C40),
    onSurfaceVariant = Color(0xFFB3B5CC),
    surfaceContainerLowest = Color(0xFF1C1E2E),
    surfaceContainerLow = Color(0xFF1C1E2E),
    surfaceContainer = Color(0xFF1C1E2E),
    surfaceContainerHigh = Color(0xFF242639),
    surfaceContainerHighest = Color(0xFF2A2C40),
    outline = Color(0xFF7F829E),
    outlineVariant = Color(0xFF34364C),
    error = Color(0xFFFF8FA0),
    onError = Color(0xFF55071A),
    errorContainer = Color(0xFF5B1C2B),
    onErrorContainer = Color(0xFFFFD9DF),
)

/** Цвет успеха: в палитре Material 3 его нет. */
@Immutable
data class ExtraColors(val success: Color, val successContainer: Color, val onSuccessContainer: Color)

private val LightExtra = ExtraColors(
    success = Color(0xFF14805C),
    successContainer = Color(0xFFD9F5EA),
    onSuccessContainer = Color(0xFF0B573E),
)
private val DarkExtra = ExtraColors(
    success = Color(0xFF5FD6AC),
    successContainer = Color(0xFF14463A),
    onSuccessContainer = Color(0xFFC3F5E2),
)

private val LocalExtraColors = staticCompositionLocalOf { LightExtra }

val MaterialTheme.extraColors: ExtraColors
    @Composable get() = LocalExtraColors.current

private val SozUpShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun SozUpTheme(isDark: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalExtraColors provides if (isDark) DarkExtra else LightExtra) {
        MaterialTheme(
            colorScheme = if (isDark) DarkColors else LightColors,
            typography = SozUpTypography,
            shapes = SozUpShapes,
            content = content,
        )
    }
}
