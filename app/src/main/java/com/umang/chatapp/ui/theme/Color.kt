package com.umang.chatapp.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * ============================================================================
 *  PALETTE — the raw, named colour ramps.
 *
 *  This is the ONLY file in the app allowed to contain a hex colour literal.
 *  Nothing in `presentation/` may reference these names either: screens read
 *  colours through `MaterialTheme.colorScheme.*` (the M3 roles, see Theme.kt)
 *  or `VidChatTheme.colors.*` (the app-specific roles defined below).
 *
 *  Brand: Sky Blue is the primary, White is the secondary.
 * ============================================================================
 */

// --- Brand ramp: Sky Blue -----------------------------------------------------
val SkyBlue50 = Color(0xFFF0F9FF)
val SkyBlue100 = Color(0xFFE0F2FE)
val SkyBlue200 = Color(0xFFBAE6FD)
val SkyBlue300 = Color(0xFF7DD3FC)
val SkyBlue400 = Color(0xFF38BDF8)
val SkyBlue500 = Color(0xFF0EA5E9) // brand anchor
val SkyBlue600 = Color(0xFF0284C7)
val SkyBlue700 = Color(0xFF0369A1)
val SkyBlue800 = Color(0xFF075985)
val SkyBlue900 = Color(0xFF0C4A6E)

// --- Neutral ramp: pure white through slate ----------------------------------
val White = Color(0xFFFFFFFF)
val Neutral50 = Color(0xFFF8FAFC)
val Neutral100 = Color(0xFFF1F5F9)
val Neutral200 = Color(0xFFE2E8F0)
val Neutral300 = Color(0xFFCBD5E1)
val Neutral400 = Color(0xFF94A3B8)
val Neutral500 = Color(0xFF64748B)
val Neutral600 = Color(0xFF475569)
val Neutral700 = Color(0xFF334155)
val Neutral800 = Color(0xFF1E293B)
val Neutral900 = Color(0xFF0F172A)
val Black = Color(0xFF000000)

// --- Accent ramp: Teal (tertiary) --------------------------------------------
val Teal200 = Color(0xFF99F6E4)
val Teal400 = Color(0xFF2DD4BF)
val Teal500 = Color(0xFF14B8A6)
val Teal900 = Color(0xFF134E4A)

// --- Feedback ramps -----------------------------------------------------------
val Green400 = Color(0xFF4ADE80)
val Green500 = Color(0xFF22C55E)

val Amber400 = Color(0xFFFBBF24)
val Amber500 = Color(0xFFF59E0B)

val Red100 = Color(0xFFFEE2E2)
val Red400 = Color(0xFFF87171)
val Red500 = Color(0xFFEF4444)
val Red900 = Color(0xFF7F1D1D)

/*
 * ============================================================================
 *  OPACITY — named alpha steps.
 *
 *  Use these instead of inline float literals so "muted text" means the same
 *  thing on every screen.
 * ============================================================================
 */
object Opacity {
    const val Full = 1f
    const val Emphasis = 0.87f
    const val Subtle = 0.72f
    const val Muted = 0.60f
    const val Disabled = 0.38f
    const val Border = 0.50f
    const val Scrim = 0.45f
    const val HeavyScrim = 0.65f
}

/*
 * ============================================================================
 *  EXTENDED ROLES — app-specific colour roles M3's ColorScheme has no slot for.
 *
 *  Chat bubbles, presence dots, the in-call chrome and the story progress bar
 *  are all VidChat concepts, not Material ones. Rather than reach for a raw
 *  palette name at the call site (which is how hardcoded colours creep back
 *  in), every such need gets a named role here and is read through
 *  `VidChatTheme.colors`.
 * ============================================================================
 */
@Immutable
data class VidChatColors(
    // Auth / onboarding backdrop
    val authGradientTop: Color,
    val authGradientBottom: Color,
    val onAuthGradient: Color,
    val onAuthGradientMuted: Color,

    // Top app bar — brand-coloured in light, elevated surface in dark
    val topBarContainer: Color,
    val onTopBarContainer: Color,
    val onTopBarContainerMuted: Color,

    // Conversation bubbles
    val bubbleOutgoing: Color,
    val onBubbleOutgoing: Color,
    val bubbleIncoming: Color,
    val onBubbleIncoming: Color,
    val bubbleBorder: Color,
    val bubbleTimestamp: Color,

    // Feedback beyond M3's single `error` role
    val success: Color,
    val onSuccess: Color,
    val warning: Color,
    val favoriteActive: Color,
    val iconMuted: Color,

    // Presence
    val online: Color,
    val offline: Color,

    // In-call chrome — intentionally dark in both themes
    val callBackdrop: Color,
    val callSurface: Color,
    val onCallBackdrop: Color,
    val onCallBackdropMuted: Color,
    val callControlIdle: Color,
    val callControlActive: Color,
    val callEndAction: Color,
    val onCallEndAction: Color,
    val callOverlayScrim: Color,

    // Bottom navigation
    val navBarContainer: Color,
    val navItemSelected: Color,
    val navItemUnselected: Color,
    val navIndicator: Color,

    // Misc
    val avatarRing: Color,
    val blockingScrim: Color,
    val storyBackdrop: Color,
    val storyProgressActive: Color,
    val storyProgressTrack: Color
)

val LightVidChatColors = VidChatColors(
    authGradientTop = SkyBlue400,
    authGradientBottom = SkyBlue700,
    onAuthGradient = White,
    onAuthGradientMuted = SkyBlue100,

    topBarContainer = SkyBlue500,
    onTopBarContainer = White,
    onTopBarContainerMuted = SkyBlue100,

    bubbleOutgoing = SkyBlue500,
    onBubbleOutgoing = White,
    bubbleIncoming = White,
    onBubbleIncoming = Neutral800,
    bubbleBorder = Neutral200,
    bubbleTimestamp = Neutral400,

    success = Green500,
    onSuccess = White,
    warning = Amber500,
    favoriteActive = Amber500,
    iconMuted = Neutral400,

    online = Green500,
    offline = Neutral400,

    callBackdrop = Neutral900,
    callSurface = Neutral800,
    onCallBackdrop = White,
    onCallBackdropMuted = Neutral400,
    callControlIdle = Neutral700,
    callControlActive = SkyBlue600,
    callEndAction = Red500,
    onCallEndAction = White,
    callOverlayScrim = Black,

    navBarContainer = White,
    navItemSelected = SkyBlue600,
    navItemUnselected = Neutral400,
    navIndicator = SkyBlue100,

    avatarRing = SkyBlue200,
    blockingScrim = Neutral900,
    storyBackdrop = Black,
    storyProgressActive = SkyBlue400,
    storyProgressTrack = Neutral700
)

val DarkVidChatColors = VidChatColors(
    authGradientTop = SkyBlue700,
    authGradientBottom = Neutral900,
    onAuthGradient = White,
    onAuthGradientMuted = SkyBlue200,

    topBarContainer = Neutral800,
    onTopBarContainer = Neutral50,
    onTopBarContainerMuted = Neutral400,

    bubbleOutgoing = SkyBlue600,
    onBubbleOutgoing = White,
    bubbleIncoming = Neutral700,
    onBubbleIncoming = Neutral50,
    bubbleBorder = Neutral600,
    bubbleTimestamp = Neutral400,

    success = Green400,
    onSuccess = Neutral900,
    warning = Amber400,
    favoriteActive = Amber400,
    iconMuted = Neutral500,

    online = Green400,
    offline = Neutral600,

    callBackdrop = Neutral900,
    callSurface = Neutral800,
    onCallBackdrop = White,
    onCallBackdropMuted = Neutral400,
    callControlIdle = Neutral700,
    callControlActive = SkyBlue600,
    callEndAction = Red500,
    onCallEndAction = White,
    callOverlayScrim = Black,

    navBarContainer = Neutral800,
    navItemSelected = SkyBlue300,
    navItemUnselected = Neutral500,
    navIndicator = SkyBlue800,

    avatarRing = SkyBlue700,
    blockingScrim = Black,
    storyBackdrop = Black,
    storyProgressActive = SkyBlue300,
    storyProgressTrack = Neutral700
)

/** Defaults to light so a stray read outside [ChatAppTheme] renders sanely rather than throwing. */
val LocalVidChatColors = staticCompositionLocalOf { LightVidChatColors }
