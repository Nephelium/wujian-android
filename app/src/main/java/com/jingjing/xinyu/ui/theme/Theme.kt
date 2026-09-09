package com.jingjing.xinyu.ui.theme

import androidx.compose.ui.unit.dp
import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.jingjing.xinyu.data.settings.ThemePreference

private val LightColors = lightColorScheme(
    primary = InkBlue,
    onPrimary = Paper,
    primaryContainer = SkyMist,
    onPrimaryContainer = DuskDeep,
    secondary = Sage,
    onSecondary = Paper,
    secondaryContainer = SageMist,
    onSecondaryContainer = Ink,
    tertiary = Plum,
    onTertiary = Paper,
    tertiaryContainer = RoseMist,
    onTertiaryContainer = Ink,
    background = Paper,
    onBackground = Ink,
    surface = PaperWhite,
    onSurface = Ink,
    surfaceVariant = PaperWarm,
    onSurfaceVariant = InkSoft,
    outline = InkSoft,
    outlineVariant = Hairline,
    surfaceContainerLowest = PaperWhite,
    surfaceContainerLow = Paper,
    surfaceContainer = PaperWarm,
    surfaceContainerHigh = LavenderMist,
    surfaceContainerHighest = SkyMist,
    error = androidx.compose.ui.graphics.Color(0xFFAD4F65),
    errorContainer = RoseMist,
    onErrorContainer = androidx.compose.ui.graphics.Color(0xFF713449),
)

private val DarkColors = darkColorScheme(
    primary = androidx.compose.ui.graphics.Color(0xFFBBC4F3),
    onPrimary = androidx.compose.ui.graphics.Color(0xFF252B4B),
    primaryContainer = androidx.compose.ui.graphics.Color(0xFF343B62),
    onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFE7E9FF),
    secondary = ColorTokens.sageLight,
    onSecondary = Night,
    secondaryContainer = ColorTokens.sageDark,
    onSecondaryContainer = NightInk,
    tertiary = ColorTokens.plumLight,
    onTertiary = Night,
    tertiaryContainer = ColorTokens.roseDark,
    onTertiaryContainer = NightInk,
    background = Night,
    onBackground = NightInk,
    surface = NightSurface,
    onSurface = NightInk,
    surfaceVariant = NightSurfaceHigh,
    onSurfaceVariant = NightInkSoft,
    outline = ColorTokens.outlineDark,
    outlineVariant = androidx.compose.ui.graphics.Color(0xFF44526A),
    surfaceContainerLowest = Night,
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightSurface,
    surfaceContainerHigh = NightSurfaceHigh,
    surfaceContainerHighest = androidx.compose.ui.graphics.Color(0xFF404D63),
    error = androidx.compose.ui.graphics.Color(0xFFF1B5C1),
    errorContainer = ColorTokens.roseDark,
    onErrorContainer = NightInk,
)

private object ColorTokens {
    val outlineLight = Hairline
    val outlineDark = androidx.compose.ui.graphics.Color(0xFF5E676D)
    val sageLight = androidx.compose.ui.graphics.Color(0xFFB6D1C1)
    val sageDark = androidx.compose.ui.graphics.Color(0xFF33463D)
    val plumLight = androidx.compose.ui.graphics.Color(0xFFD8BDC9)
    val roseDark = androidx.compose.ui.graphics.Color(0xFF5C3741)
}

@Composable
fun XinyuTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themePreference) {
        ThemePreference.SYSTEM -> systemDark
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = WujianTypography,
        shapes = androidx.compose.material3.Shapes(
            small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
            medium = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
            large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
            extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        ),
        content = content,
    )
}
