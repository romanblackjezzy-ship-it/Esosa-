package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.AppThemeMode
import com.example.data.model.ChatWallpaper

@Immutable
data class EsosaDmColors(
    val isDark: Boolean,
    val topBarContainer: Color,
    val onTopBar: Color,
    val onTopBarMuted: Color,
    val chatCanvas: Color,
    val surface: Color,
    val surfaceSecondary: Color,
    val surfaceHighest: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentBlue: Color,
    val outgoingGradientStart: Color,
    val outgoingGradientMid: Color,
    val outgoingGradientEnd: Color,
    val outgoingBubble: Color,
    val onOutgoingBubble: Color,
    val outgoingMeta: Color,
    val checkTint: Color,
    val incomingBubble: Color,
    val onIncomingBubble: Color,
    val incomingMeta: Color,
    val datePillContainer: Color,
    val onDatePill: Color,
    val unreadBadge: Color,
    val onUnreadBadge: Color,
    val pinnedTint: Color,
    val divider: Color,
    val composerBar: Color,
    val composerInput: Color,
    val composerBorder: Color,
    val cameraButtonBg: Color,
    val reactionPill: Color,
    val reactionPillBorder: Color,
    val sendFab: Color,
    val onSendFab: Color,
    val onlineDot: Color,
    val callDarkSurface: Color,
    val callDarkSurfaceAlt: Color,
    val callAcceptGreen: Color,
    val callEndRed: Color
)

@Immutable
data class EsosaGlassColors(
    val isDark: Boolean,
    val backdropScrim: Color,
    val surfaceTop: Color,
    val surfaceBottom: Color,
    val specularBorder: Color,
    val innerSectionSurface: Color,
    val ambientGlowPrimary: Color,
    val ambientGlowSecondary: Color,
    val recommendedAccent: Color,
    val criticalAccent: Color,
    val successAccent: Color
)

private val EsosaLightGlassTokens = EsosaGlassColors(
    isDark = false,
    backdropScrim = EsosaGlassBackdropDay,
    surfaceTop = EsosaGlassSurfaceTopDay,
    surfaceBottom = EsosaGlassSurfaceBottomDay,
    specularBorder = EsosaGlassBorderDay,
    innerSectionSurface = EsosaGlassInnerCardDay,
    ambientGlowPrimary = EsosaGlassGlowPrimaryDay,
    ambientGlowSecondary = EsosaGlassGlowSecondaryDay,
    recommendedAccent = EsosaWarningAmber,
    criticalAccent = EsosaCallEndRed,
    successAccent = EsosaCallAcceptGreen
)

private val EsosaDarkGlassTokens = EsosaGlassColors(
    isDark = true,
    backdropScrim = EsosaGlassBackdropNight,
    surfaceTop = EsosaGlassSurfaceTopNight,
    surfaceBottom = EsosaGlassSurfaceBottomNight,
    specularBorder = EsosaGlassBorderNight,
    innerSectionSurface = EsosaGlassInnerCardNight,
    ambientGlowPrimary = EsosaGlassGlowPrimaryNight,
    ambientGlowSecondary = EsosaGlassGlowSecondaryNight,
    recommendedAccent = EsosaWarningAmberDark,
    criticalAccent = EsosaCallEndRed,
    successAccent = EsosaSecondaryLight
)

private val DmLightTokens = EsosaDmColors(
    isDark = false,
    topBarContainer = DmTopBarLight,
    onTopBar = DmOnTopBarLight,
    onTopBarMuted = DmOnTopBarMutedLight,
    chatCanvas = DmCanvasLight,
    surface = DmSurfaceLight,
    surfaceSecondary = DmSurfaceSecondaryLight,
    surfaceHighest = DmSurfaceHighestLight,
    textPrimary = DmTextPrimaryLight,
    textSecondary = DmTextSecondaryLight,
    accentBlue = DmAccentBlue,
    outgoingGradientStart = DmOutgoingGradientStartLight,
    outgoingGradientMid = DmOutgoingGradientMidLight,
    outgoingGradientEnd = DmOutgoingGradientEndLight,
    outgoingBubble = DmOutgoingBubbleLight,
    onOutgoingBubble = DmOnOutgoingBubbleLight,
    outgoingMeta = DmOutgoingMetaLight,
    checkTint = DmAccentBlue,
    incomingBubble = DmIncomingBubbleLight,
    onIncomingBubble = DmOnIncomingBubbleLight,
    incomingMeta = DmIncomingMetaLight,
    datePillContainer = DmDatePillLight,
    onDatePill = DmTextSecondaryLight,
    unreadBadge = DmAccentBlue,
    onUnreadBadge = Color.White,
    pinnedTint = DmPinnedTint,
    divider = DmDividerLight,
    composerBar = DmSurfaceLight,
    composerInput = DmComposerInputLight,
    composerBorder = DmComposerBorderLight,
    cameraButtonBg = DmAccentBlue,
    reactionPill = DmReactionPillLight,
    reactionPillBorder = DmReactionPillBorderLight,
    sendFab = DmAccentBlue,
    onSendFab = Color.White,
    onlineDot = EsosaOnlineGreen,
    callDarkSurface = EsosaCallDarkSurface,
    callDarkSurfaceAlt = EsosaCallDarkSurfaceAlt,
    callAcceptGreen = EsosaCallAcceptGreen,
    callEndRed = EsosaCallEndRed
)

private val DmDarkTokens = EsosaDmColors(
    isDark = true,
    topBarContainer = DmTopBarDark,
    onTopBar = DmOnTopBarDark,
    onTopBarMuted = DmOnTopBarMutedDark,
    chatCanvas = DmCanvasDark,
    surface = DmSurfaceDark,
    surfaceSecondary = DmSurfaceSecondaryDark,
    surfaceHighest = DmSurfaceHighestDark,
    textPrimary = DmTextPrimaryDark,
    textSecondary = DmTextSecondaryDark,
    accentBlue = DmAccentBlue,
    outgoingGradientStart = DmOutgoingGradientStartDark,
    outgoingGradientMid = DmOutgoingGradientMidDark,
    outgoingGradientEnd = DmOutgoingGradientEndDark,
    outgoingBubble = DmOutgoingBubbleDark,
    onOutgoingBubble = DmOnOutgoingBubbleDark,
    outgoingMeta = DmOutgoingMetaDark,
    checkTint = EsosaPrimaryLight,
    incomingBubble = DmIncomingBubbleDark,
    onIncomingBubble = DmOnIncomingBubbleDark,
    incomingMeta = DmIncomingMetaDark,
    datePillContainer = DmDatePillDark,
    onDatePill = DmTextSecondaryDark,
    unreadBadge = DmAccentBlue,
    onUnreadBadge = Color.White,
    pinnedTint = DmPinnedTint,
    divider = DmDividerDark,
    composerBar = DmSurfaceDark,
    composerInput = DmComposerInputDark,
    composerBorder = DmComposerBorderDark,
    cameraButtonBg = DmAccentBlue,
    reactionPill = DmReactionPillDark,
    reactionPillBorder = DmReactionPillBorderDark,
    sendFab = DmAccentBlue,
    onSendFab = Color.White,
    onlineDot = EsosaOnlineGreen,
    callDarkSurface = EsosaCallDarkSurface,
    callDarkSurfaceAlt = EsosaCallDarkSurfaceAlt,
    callAcceptGreen = EsosaCallAcceptGreen,
    callEndRed = EsosaCallEndRed
)

val LocalDmColors = staticCompositionLocalOf { DmLightTokens }
val LocalEsosaGlassColors = staticCompositionLocalOf { EsosaLightGlassTokens }

fun wallpaperCanvasAndPattern(wallpaper: ChatWallpaper, isDark: Boolean): Pair<Color, Color> {
    return if (isDark) Color(0xFF000000) to Color.Transparent else Color(0xFFFFFFFF) to Color.Transparent
}

val MaterialTheme.dmColors: EsosaDmColors
    @Composable
    @ReadOnlyComposable
    get() = LocalDmColors.current

typealias TelegramColors = EsosaDmColors

val MaterialTheme.telegramColors: TelegramColors
    @Composable
    @ReadOnlyComposable
    get() = LocalDmColors.current

val MaterialTheme.esosaGlassColors: EsosaGlassColors
    @Composable
    @ReadOnlyComposable
    get() = LocalEsosaGlassColors.current

private val EsosaDarkColorScheme = darkColorScheme(
    primary = InstagramBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF003B66),
    onPrimaryContainer = Color(0xFFD6EBFF),
    secondary = InstagramBlueSoft,
    onSecondary = Color(0xFF00243D),
    secondaryContainer = Color(0xFF262626),
    onSecondaryContainer = Color(0xFFF5F5F5),
    tertiary = InstagramHeartRed,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF331418),
    onTertiaryContainer = Color(0xFFFFD8D6),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF5F5F5),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF5F5F5),
    surfaceVariant = Color(0xFF262626),
    onSurfaceVariant = Color(0xFFA8A8A8),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF121212),
    surfaceContainer = Color(0xFF1C1C1C),
    surfaceContainerHigh = Color(0xFF262626),
    surfaceContainerHighest = Color(0xFF323232),
    outline = Color(0xFF383838),
    outlineVariant = Color(0xFF262626),
    error = InstagramHeartRed,
    onError = Color.White,
    errorContainer = EsosaErrorContainerDark,
    onErrorContainer = Color(0xFFFFD8D6)
)

private val EsosaLightColorScheme = lightColorScheme(
    primary = InstagramBlue,
    onPrimary = Color.White,
    primaryContainer = InstagramBlueSoft,
    onPrimaryContainer = Color(0xFF00325A),
    secondary = InstagramBlueDeep,
    onSecondary = Color.White,
    secondaryContainer = InstagramChipGray,
    onSecondaryContainer = InstagramInk,
    tertiary = InstagramHeartRed,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEBEE),
    onTertiaryContainer = Color(0xFF6B0B10),
    background = InstagramWhite,
    onBackground = InstagramBlack,
    surface = InstagramWhite,
    onSurface = InstagramInk,
    surfaceVariant = InstagramChipGray,
    onSurfaceVariant = InstagramMutedText,
    surfaceContainerLowest = InstagramWhite,
    surfaceContainerLow = InstagramOffWhite,
    surfaceContainer = InstagramChipGray,
    surfaceContainerHigh = Color(0xFFE8E8E8),
    surfaceContainerHighest = Color(0xFFDADADA),
    outline = Color(0xFFC7C7CC),
    outlineVariant = InstagramHairline,
    error = InstagramHeartRed,
    onError = Color.White,
    errorContainer = EsosaErrorContainerLight,
    onErrorContainer = Color(0xFF6B0B10)
)

val EsosaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun EsosaTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    darkTheme: Boolean = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    },
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) EsosaDarkColorScheme else EsosaLightColorScheme
    val dmTokens = if (darkTheme) DmDarkTokens else DmLightTokens
    val glassTokens = if (darkTheme) EsosaDarkGlassTokens else EsosaLightGlassTokens

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val window = activity.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalDmColors provides dmTokens,
        LocalEsosaGlassColors provides glassTokens
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EsosaTypography,
            shapes = EsosaShapes,
            content = content
        )
    }
}
