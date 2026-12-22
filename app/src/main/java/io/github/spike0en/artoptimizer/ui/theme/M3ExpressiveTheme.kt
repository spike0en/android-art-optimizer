package io.github.spike0en.artoptimizer.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object M3ExpressiveTokens {
    val CornerNone = RoundedCornerShape(0.dp)
    val CornerExtraSmall = RoundedCornerShape(4.dp)
    val CornerSmall = RoundedCornerShape(8.dp)
    val CornerMedium = RoundedCornerShape(12.dp)
    val CornerLarge = RoundedCornerShape(16.dp)
    val CornerLargeIncreased = RoundedCornerShape(20.dp)
    val CornerExtraLarge = RoundedCornerShape(28.dp)
    val CornerExtraLargeIncreased = RoundedCornerShape(32.dp)
    val CornerExtraExtraLarge = RoundedCornerShape(48.dp)
    val CornerFull = CircleShape

    /** Optical roundness for nested containers: inner = outer - padding. */
    fun nestedCorner(outer: Dp, padding: Dp): RoundedCornerShape {
        val inner = (outer - padding).coerceAtLeast(0.dp)
        return RoundedCornerShape(inner)
    }

    fun <T> spatialDefault() = spring<T>(dampingRatio = 0.8f, stiffness = 380f)
    fun <T> spatialFast() = spring<T>(dampingRatio = 0.6f, stiffness = 800f)
    fun <T> spatialSlow() = spring<T>(dampingRatio = 0.8f, stiffness = 200f)

    // Effects springs use damping 1.0 so color and opacity never overshoot.
    fun <T> effectsDefault() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1600f)
    fun <T> effectsFast() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 3800f)
    fun <T> effectsSlow() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 800f)
}

@Immutable
data class EmphasizedTypography(
    val headlineLargeEmphasized: TextStyle = TextStyle(
        fontSize = 32.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp
    ),
    val headlineMediumEmphasized: TextStyle = TextStyle(
        fontSize = 28.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp
    ),
    val headlineSmallEmphasized: TextStyle = TextStyle(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp
    ),
    val titleLargeEmphasized: TextStyle = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp
    ),
    val titleMediumEmphasized: TextStyle = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.15.sp
    ),
    val titleSmallEmphasized: TextStyle = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.1.sp
    ),
    val bodyLargeEmphasized: TextStyle = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.15.sp
    ),
    val bodyMediumEmphasized: TextStyle = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.25.sp
    ),
    val bodySmallEmphasized: TextStyle = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp
    ),
    val labelLargeEmphasized: TextStyle = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.1.sp
    ),
    val labelMediumEmphasized: TextStyle = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp
    ),
    val labelSmallEmphasized: TextStyle = TextStyle(
        fontSize = 11.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp
    ),
)

@Immutable
data class ExpressiveStatusColors(
    val connected: Color,
    val searching: Color,
    val warning: Color,
    val error: Color,
    val muted: Color,
)

private val DarkStatusColors = ExpressiveStatusColors(
    connected = Color(0xFF7FD991),
    searching = Color(0xFFFFCA61),
    warning = Color(0xFFFFB86B),
    error = Color(0xFFF2B8B5),
    muted = Color(0xFF938F99),
)

private val LightStatusColors = ExpressiveStatusColors(
    connected = Color(0xFF1E7E3E),
    searching = Color(0xFF9A6700),
    warning = Color(0xFFB35A00),
    error = Color(0xFFB3261E),
    muted = Color(0xFF79747E),
)

@Immutable
data class AdaptiveLayoutInfo(
    val isTv: Boolean = false,
    val windowWidthDp: Dp = 360.dp,
    val isCompact: Boolean = true,
    val isMedium: Boolean = false,
    val isExpanded: Boolean = false,
    val useRail: Boolean = false,
    val expandRail: Boolean = false,
    val useTwoPane: Boolean = false,
    val gridColumns: Int = 1,
) {
    companion object {
        fun from(width: Dp, isTv: Boolean): AdaptiveLayoutInfo {
            val compact = width < 600.dp
            val medium = width >= 600.dp && width < 840.dp
            val expanded = width >= 840.dp
            val rail = isTv || width >= 600.dp
            val expandRail = (isTv && width >= 800.dp) || width >= 1000.dp
            val twoPane = width >= 760.dp
            return AdaptiveLayoutInfo(
                isTv = isTv,
                windowWidthDp = width,
                isCompact = compact,
                isMedium = medium,
                isExpanded = expanded,
                useRail = rail,
                expandRail = expandRail,
                useTwoPane = twoPane,
                gridColumns = if (twoPane) 2 else 1,
            )
        }
    }
}

val LocalEmphasizedTypography = staticCompositionLocalOf { EmphasizedTypography() }
val LocalExpressiveStatusColors = staticCompositionLocalOf { DarkStatusColors }
val LocalIsTv = staticCompositionLocalOf { false }
val LocalAdaptiveLayout = staticCompositionLocalOf { AdaptiveLayoutInfo() }

val AmoledDarkColorScheme = darkColorScheme(
    primary = Color(0xFFD0BCFF),
    onPrimary = Color(0xFF381E72),
    primaryContainer = Color(0xFF4F378B),
    onPrimaryContainer = Color(0xFFEADDFF),
    secondary = Color(0xFFCCC2DC),
    onSecondary = Color(0xFF332D41),
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFE8DEF8),
    tertiary = Color(0xFFEFB8C8),
    onTertiary = Color(0xFF492532),
    tertiaryContainer = Color(0xFF633B48),
    onTertiaryContainer = Color(0xFFFFD8E4),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    background = Color(0xFF000000),
    onBackground = Color(0xFFE6E1E5),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFE6E1E5),
    surfaceVariant = Color(0xFF1A1920),
    onSurfaceVariant = Color(0xFFCAC4D0),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0F0E13),
    surfaceContainer = Color(0xFF15141A),
    surfaceContainerHigh = Color(0xFF1F1D26),
    surfaceContainerHighest = Color(0xFF2A2833),
    outline = Color(0xFF938F99),
    outlineVariant = Color(0xFF49454F),
)

val ExpressiveLightColorScheme = lightColorScheme(
    primary = Color(0xFF6750A4),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEADDFF),
    onPrimaryContainer = Color(0xFF21005D),
    secondary = Color(0xFF625B71),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8DEF8),
    onSecondaryContainer = Color(0xFF1D192B),
    tertiary = Color(0xFF7D5260),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD8E4),
    onTertiaryContainer = Color(0xFF31111D),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFFEF7FF),
    onBackground = Color(0xFF1D1B20),
    surface = Color(0xFFFEF7FF),
    onSurface = Color(0xFF1D1B20),
    surfaceVariant = Color(0xFFE7E0EC),
    onSurfaceVariant = Color(0xFF49454F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F2FA),
    surfaceContainer = Color(0xFFF3EDF7),
    surfaceContainerHigh = Color(0xFFECE6F0),
    surfaceContainerHighest = Color(0xFFE6E0E9),
    outline = Color(0xFF79747E),
    outlineVariant = Color(0xFFCAC4D0),
)

@Composable
fun M3ExpressiveTheme(
    isDark: Boolean,
    context: Context,
    content: @Composable () -> Unit,
) {
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = when {
        supportsDynamic && isDark -> dynamicDarkColorScheme(context).copy(
            background = Color(0xFF000000),
            surface = Color(0xFF000000),
            surfaceContainerLowest = Color(0xFF000000),
            surfaceContainerLow = Color(0xFF0F0E13),
            surfaceContainer = Color(0xFF15141A),
            surfaceContainerHigh = Color(0xFF1F1D26),
            surfaceContainerHighest = Color(0xFF2A2833),
        )
        supportsDynamic && !isDark -> dynamicLightColorScheme(context)
        isDark -> AmoledDarkColorScheme
        else -> ExpressiveLightColorScheme
    }

    val statusColors = if (isDark) DarkStatusColors else LightStatusColors
    val emphasizedTypography = EmphasizedTypography()
    val shapes = Shapes(
        extraSmall = M3ExpressiveTokens.CornerExtraSmall,
        small = M3ExpressiveTokens.CornerSmall,
        medium = M3ExpressiveTokens.CornerMedium,
        large = M3ExpressiveTokens.CornerLarge,
        extraLarge = M3ExpressiveTokens.CornerExtraLarge,
    )

    CompositionLocalProvider(
        LocalEmphasizedTypography provides emphasizedTypography,
        LocalExpressiveStatusColors provides statusColors,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = shapes,
            typography = Typography(),
            content = content,
        )
    }
}
