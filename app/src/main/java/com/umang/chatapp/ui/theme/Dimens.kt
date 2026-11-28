package com.umang.chatapp.ui.theme

import androidx.compose.ui.unit.dp

/*
 * ============================================================================
 *  DIMENSIONS — the app's spacing, sizing and elevation scale.
 *
 *  Same rule as Color.kt: this is the only place `.dp` literals are declared.
 *  Screens compose layouts out of these names so padding stays on a 4dp grid
 *  and "a small gap" is the same gap everywhere.
 * ============================================================================
 */

/** 4dp-based spacing scale, used for padding, margins and gaps. */
object Spacing {
    val None = 0.dp
    val Hairline = 1.dp
    val Tiny = 2.dp
    val ExtraSmall = 4.dp
    val Small = 8.dp
    val Medium = 12.dp
    val Default = 16.dp
    val Large = 20.dp
    val ExtraLarge = 24.dp
    val Huge = 32.dp
    val Giant = 40.dp
    val Massive = 56.dp
}

/** Corner radii. `Full` is a stand-in for "pill"; prefer CircleShape for circles. */
object Radius {
    val None = 0.dp
    val ExtraSmall = 4.dp
    val Small = 8.dp
    val Medium = 12.dp
    val Large = 16.dp
    val ExtraLarge = 24.dp
    val Full = 999.dp
}

/** Icon box sizes. */
object IconSize {
    val Small = 16.dp
    val Default = 24.dp
    val Medium = 28.dp
    val Large = 34.dp
    val ExtraLarge = 48.dp
}

/** Fixed component footprints — anything whose size is part of the design, not the content. */
object ComponentSize {
    val AvatarSmall = 32.dp
    val AvatarDefault = 48.dp
    val AvatarLarge = 56.dp
    val AvatarHero = 128.dp

    val PresenceDot = 10.dp
    val UnreadBadge = 22.dp

    val ButtonHeight = 56.dp
    val InputMinHeight = 56.dp

    val IconButton = 44.dp
    val CallControl = 56.dp
    val CallControlPrimary = 68.dp

    val LogoSmall = 48.dp
    val LogoLarge = 112.dp

    val PipWidth = 112.dp
    val PipHeight = 152.dp

    val StoryProgressHeight = 4.dp

    /**
     * A chat bubble may occupy at most this fraction of the row; the remaining
     * [BubbleGutterFraction] is the empty gutter on the opposite side. The two
     * must sum to 1 — `Row` normalises weights, so a lone weight would fill.
     */
    const val BubbleMaxWidthFraction = 0.82f
    const val BubbleGutterFraction = 0.18f
}

/** Tonal/shadow elevation steps. */
object Elevation {
    val None = 0.dp
    val Level1 = 1.dp
    val Level2 = 3.dp
    val Level3 = 6.dp
    val Level4 = 8.dp
}

/** Stroke widths for borders and dividers. */
object BorderWidth {
    val Hairline = 1.dp
    val Thin = 2.dp
    val Thick = 3.dp
}
