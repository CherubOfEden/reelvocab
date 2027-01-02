package app.reelvocab.core.designsystem.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import app.reelvocab.core.domain.model.CustomTheme

private fun ReelColors.toMaterialScheme(dark: Boolean) = if (dark) {
    darkColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentMuted,
        onPrimaryContainer = textPrimary,
        secondary = secondary,
        onSecondary = onAccent,
        secondaryContainer = elevated,
        onSecondaryContainer = textPrimary,
        tertiary = secondary,
        onTertiary = onAccent,
        background = base,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = elevated,
        onSurfaceVariant = textSecondary,
        surfaceContainerLowest = base,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = elevated,
        surfaceContainerHighest = elevated,
        outline = strokeSubtle,
        outlineVariant = strokeSubtle,
        error = error,
        onError = onAccent,
        inverseSurface = textPrimary,
        inverseOnSurface = base,
        scrim = this.scrim.copy(alpha = 1f),
    )
} else {
    lightColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentMuted,
        onPrimaryContainer = textPrimary,
        secondary = secondary,
        onSecondary = onAccent,
        secondaryContainer = elevated,
        onSecondaryContainer = textPrimary,
        tertiary = secondary,
        onTertiary = onAccent,
        background = base,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = elevated,
        onSurfaceVariant = textSecondary,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surface,
        surfaceContainer = elevated,
        surfaceContainerHigh = elevated,
        surfaceContainerHighest = strokeSubtle,
        outline = strokeSubtle,
        outlineVariant = strokeSubtle,
        error = error,
        onError = onAccent,
        inverseSurface = textPrimary,
        inverseOnSurface = surface,
        scrim = this.scrim.copy(alpha = 1f),
    )
}

object ReelThemeRuntime {
    @Volatile
    var colors: ReelColors = ReelDarkColors
}

val LocalReelColors = staticCompositionLocalOf { ReelDarkColors }
val LocalReelMotion = staticCompositionLocalOf { ReelMotion.Standard }
val LocalReelHaptics = staticCompositionLocalOf<ReelHaptics> { NoopReelHaptics }

@Composable
fun ReelTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    hapticsEnabled: Boolean = true,
    reduceMotion: Boolean = false,
    comboId: String? = null,
    comboEdits: Map<String, List<Long>> = emptyMap(),
    customThemes: List<CustomTheme> = emptyList(),
    reeliFollowTheme: Map<String, Boolean> = emptyMap(),
    content: @Composable () -> Unit,
) {
    val advancedIndex = comboId?.takeIf { it.startsWith("adv_") }?.removePrefix("adv_")?.toIntOrNull()
    val advanced = advancedIndex?.let { AdvancedThemes.getOrNull(it) }
    val combo = remember(comboId, comboEdits, customThemes, darkTheme) {
        if (advanced != null) null
        else comboId?.let { id ->
            val base = Combos.firstOrNull { it.id == id }
                ?: customThemes.firstOrNull { it.id == id }?.let { Combo(it.id, it.name, it.colors) }
            base?.let { b ->
                val edited = comboEdits[id]
                if (edited.isNullOrEmpty()) b.copy(colors = b.colors) else b.copy(colors = edited)
            }
        }
    }
    val reelColors = remember(combo, advanced, darkTheme, reeliFollowTheme) {
        when {
            advanced != null -> {
                val follow = comboId?.let { reeliFollowTheme[it] } ?: true
                val edited = comboId?.let { comboEdits[it] }
                val adv = if (edited != null) advanced.copy(dark = edited, light = edited) else advanced
                advancedToReelColors(adv, darkTheme, follow)
            }
            combo != null -> {
                val follow = reeliFollowTheme[combo.id] ?: false
                comboReelColors(Combo(combo.id, combo.name, combo.colors), darkTheme, follow)
            }
            else -> if (darkTheme) ReelDarkColors else ReelLightColors
        }
    }
    val scheme = remember(reelColors, darkTheme) { reelColors.toMaterialScheme(darkTheme) }
    val motion = rememberReelMotion(reduceMotion)
    val haptics = rememberReelHaptics(hapticsEnabled)
    SideEffect {
        ReelThemeRuntime.colors = if (combo != null) reelColors else ReelDarkColors
    }

    CompositionLocalProvider(
        LocalReelColors provides reelColors,
        LocalReelMotion provides motion,
        LocalReelHaptics provides haptics,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = ReelTypography.toMaterialTypography(),
            shapes = ReelShapes,
            content = content,
        )
    }
}

object ReelTheme {
    val colors: ReelColors
        @Composable @ReadOnlyComposable get() = LocalReelColors.current

    val motion: ReelMotion
        @Composable @ReadOnlyComposable get() = LocalReelMotion.current

    val haptics: ReelHaptics
        @Composable @ReadOnlyComposable get() = LocalReelHaptics.current

    val spacing: ReelSpacing get() = DefaultReelSpacing

    val radius: ReelRadius get() = DefaultReelRadius

    val type: ReelType get() = ReelTypography
}

fun systemAnimationsDisabled(context: Context): Boolean = runCatching {
    listOf(
        Settings.Global.ANIMATOR_DURATION_SCALE,
        Settings.Global.TRANSITION_ANIMATION_SCALE,
        Settings.Global.WINDOW_ANIMATION_SCALE,
    ).any { key ->
        Settings.Global.getFloat(context.contentResolver, key, 1f) == 0f
    }
}.getOrDefault(false)

@Composable
fun rememberReelMotion(reduceMotion: Boolean = false): ReelMotion {
    val context = LocalContext.current
    val systemReduced = remember(context) { systemAnimationsDisabled(context) }
    return if (reduceMotion || systemReduced) ReelMotion.Reduced else ReelMotion.Standard
}

@Composable
fun rememberReelHaptics(enabled: Boolean = true): ReelHaptics {
    val view = LocalView.current
    return remember(view, enabled) {
        if (enabled) ReelHaptics(view) else NoopReelHaptics
    }
}

val NoopReelHaptics = ReelHaptics(null, enabled = false)
