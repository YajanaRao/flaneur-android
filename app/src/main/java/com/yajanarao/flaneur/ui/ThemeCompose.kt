package com.yajanarao.flaneur.ui

import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import com.yajanarao.flaneur.core.FlaneurPalette
import com.yajanarao.flaneur.core.FlaneurTheme

@Immutable
data class FlaneurColors(
    val bg: Color,
    val wallpaperTop: Color,
    val wallpaperMid: Color,
    val wallpaperBottom: Color,
    val surface: Color,
    val surfaceSolid: Color,
    val surfaceRecessed: Color,
    val text: Color,
    val muted: Color,
    val placeholder: Color,
    val rule: Color,
    val row: Color,
    val rowHover: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val trunk: Color,
    val trunkActive: Color,
    val monoIcons: Boolean,
    val isDark: Boolean,
)

fun FlaneurPalette.toComposeColors(): FlaneurColors = FlaneurColors(
    bg = Color(bg),
    wallpaperTop = Color(wallpaperTop),
    wallpaperMid = Color(wallpaperMid),
    wallpaperBottom = Color(wallpaperBottom),
    surface = Color(surface),
    surfaceSolid = Color(surfaceSolid),
    surfaceRecessed = Color(surfaceRecessed),
    text = Color(text),
    muted = Color(muted),
    placeholder = Color(placeholder),
    rule = Color(rule),
    row = Color(row),
    rowHover = Color(rowHover),
    accent = Color(accent),
    accentSoft = Color(accentSoft),
    onAccent = Color(onAccent),
    trunk = Color(trunk),
    trunkActive = Color(trunkActive),
    monoIcons = monoIcons,
    isDark = isDark,
)

object FlaneurMotion {
    val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    const val PRESS_MS = 130
    const val TOAST_ENTER_MS = 160
    const val TOAST_EXIT_MS = 120
    const val SHEET_ENTER_MS = 190
    const val SHEET_EXIT_MS = 150
    const val SNAP_BACK_MS = 180
}

val LocalFlaneurColors = staticCompositionLocalOf {
    FlaneurTheme.OBSIDIAN.palette.toComposeColors()
}

@Composable
fun FlaneurComposeTheme(
    theme: FlaneurTheme,
    content: @Composable () -> Unit,
) {
    val palette = theme.palette.toComposeColors()
    val colors = if (theme == FlaneurTheme.OBSIDIAN && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val accent = colorResource(android.R.color.system_accent1_200)
        palette.copy(accent = accent, accentSoft = accent.copy(alpha = 0.16f), trunkActive = accent)
    } else palette
    val materialScheme = if (colors.isDark) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.bg,
            onBackground = colors.text,
            surface = colors.surfaceSolid,
            onSurface = colors.text,
            outline = colors.rule,
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.bg,
            onBackground = colors.text,
            surface = colors.surfaceSolid,
            onSurface = colors.text,
            outline = colors.rule,
        )
    }

    CompositionLocalProvider(LocalFlaneurColors provides colors) {
        MaterialTheme(
            colorScheme = materialScheme,
            content = content,
        )
    }
}
