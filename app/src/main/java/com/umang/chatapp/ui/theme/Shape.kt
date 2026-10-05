package com.umang.chatapp.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes

/*
 * ============================================================================
 *  SHAPES — M3's shape scale, derived from the Radius tokens in Dimens.kt.
 *
 *  Wiring these into MaterialTheme means Card/Button/TextField/Dialog all pick
 *  up the app's corner language by default, so screens stop passing
 *  `shape = RoundedCornerShape(12.dp)` to every component individually.
 * ============================================================================
 */
val Shapes = Shapes(
    extraSmall = RoundedCornerShape(Radius.ExtraSmall),
    small = RoundedCornerShape(Radius.Small),
    medium = RoundedCornerShape(Radius.Medium),
    large = RoundedCornerShape(Radius.Large),
    extraLarge = RoundedCornerShape(Radius.ExtraLarge)
)

/** Asymmetric bubble shapes — the "tail" corner is tightened on the sender's side. */
val OutgoingBubbleShape = RoundedCornerShape(
    topStart = Radius.Large,
    topEnd = Radius.Large,
    bottomStart = Radius.Large,
    bottomEnd = Radius.ExtraSmall
)

val IncomingBubbleShape = RoundedCornerShape(
    topStart = Radius.Large,
    topEnd = Radius.Large,
    bottomStart = Radius.ExtraSmall,
    bottomEnd = Radius.Large
)
