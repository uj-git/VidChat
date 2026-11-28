package com.umang.chatapp.presentation.common.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.umang.chatapp.domain.model.DeliveryStatus
import com.umang.chatapp.ui.theme.BorderWidth
import com.umang.chatapp.ui.theme.ComponentSize
import com.umang.chatapp.ui.theme.IconSize
import com.umang.chatapp.ui.theme.IncomingBubbleShape
import com.umang.chatapp.ui.theme.Opacity
import com.umang.chatapp.ui.theme.OutgoingBubbleShape
import com.umang.chatapp.ui.theme.Radius
import com.umang.chatapp.ui.theme.Spacing
import com.umang.chatapp.ui.theme.VidChatTheme
import com.umang.chatapp.domain.model.Presence
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/*
 * Pieces shared by every conversation surface (1:1 today, group chat if it ever
 * comes back in scope). They live here rather than in one of the chat screens so
 * neither screen has to import the other's internals.
 */

private val ClockTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** Wall-clock time in the viewer's own zone; blank when the server sent no timestamp. */
fun Instant?.toClockTime(): String =
    this?.atZone(ZoneId.systemDefault())?.format(ClockTimeFormatter).orEmpty()

private val DayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")

/** "14:05" for today, "3 Nov" otherwise: the chat list's timestamp column. */
fun Instant?.toListTime(): String {
    val zoned = this?.atZone(ZoneId.systemDefault()) ?: return ""
    return if (zoned.toLocalDate() == LocalDate.now()) zoned.format(ClockTimeFormatter) else zoned.format(DayFormatter)
}

/** Header subtitle from presence; null when there's nothing to say (not a contact, blocked, never seen). */
fun Presence?.toPresenceLabel(): String? = when {
    this == null -> null
    online -> "online"
    lastSeenAt != null -> {
        val zoned = lastSeenAt.atZone(ZoneId.systemDefault())
        if (zoned.toLocalDate() == LocalDate.now()) {
            "last seen today at ${zoned.format(ClockTimeFormatter)}"
        } else {
            "last seen ${zoned.format(DayFormatter)} at ${zoned.format(ClockTimeFormatter)}"
        }
    }
    else -> null
}

/**
 * One message bubble. Outgoing is filled with the brand colour; incoming is a
 * surface card outlined so it separates from the screen background.
 *
 * [status] is only rendered for outgoing messages — delivery state is
 * server-authoritative and meaningless on a message someone sent to you.
 */
@Composable
fun MessageBubble(
    text: String,
    timeLabel: String,
    isMine: Boolean,
    status: DeliveryStatus? = null,
    leading: @Composable (() -> Unit)? = null
) {
    val container = if (isMine) {
        VidChatTheme.colors.bubbleOutgoing
    } else {
        VidChatTheme.colors.bubbleIncoming
    }
    val content = if (isMine) {
        VidChatTheme.colors.onBubbleOutgoing
    } else {
        VidChatTheme.colors.onBubbleIncoming
    }
    val shape = if (isMine) OutgoingBubbleShape else IncomingBubbleShape

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom
    ) {
        // The gutter weight is what caps the bubble at BubbleMaxWidthFraction;
        // `fill = false` on the bubble lets a short message stay short.
        if (isMine) Spacer(modifier = Modifier.weight(ComponentSize.BubbleGutterFraction))
        if (leading != null) {
            leading()
            Spacer(modifier = Modifier.width(Spacing.Small))
        }
        Column(
            modifier = Modifier
                .weight(ComponentSize.BubbleMaxWidthFraction, fill = false)
                .clip(shape)
                .background(container)
                // Outgoing reuses its own fill as the border colour, i.e. no
                // visible outline; incoming needs one to read against surface.
                .border(
                    width = BorderWidth.Hairline,
                    color = if (isMine) container else VidChatTheme.colors.bubbleBorder,
                    shape = shape
                )
                .padding(horizontal = Spacing.Medium, vertical = Spacing.Small)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = content
            )
            Row(
                modifier = Modifier.align(Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (timeLabel.isNotBlank()) {
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = content.copy(alpha = Opacity.Muted)
                    )
                }
                if (isMine && status != null) {
                    Spacer(modifier = Modifier.width(Spacing.ExtraSmall))
                    DeliveryTicks(status = status, tint = content)
                }
            }
        }
        if (!isMine) Spacer(modifier = Modifier.weight(ComponentSize.BubbleGutterFraction))
    }
}

/** A clock while unacked, one tick for SENT, two for DELIVERED, two at full strength for SEEN. */
@Composable
private fun DeliveryTicks(status: DeliveryStatus, tint: Color) {
    Icon(
        imageVector = when (status) {
            DeliveryStatus.PENDING -> Icons.Default.Schedule
            DeliveryStatus.SENT -> Icons.Default.Check
            DeliveryStatus.DELIVERED, DeliveryStatus.SEEN -> Icons.Default.DoneAll
        },
        contentDescription = status.name,
        tint = tint.copy(
            alpha = if (status == DeliveryStatus.SEEN) Opacity.Full else Opacity.Muted
        ),
        modifier = Modifier.size(IconSize.Small)
    )
}

/** Pill-shaped composer with a circular send button that stays disabled while blank. */
@Composable
fun MessageInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = Spacing.Medium, vertical = Spacing.Small),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
        verticalAlignment = Alignment.Bottom
    ) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            placeholder = {
                Text(
                    text = "Message",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            textStyle = MaterialTheme.typography.bodyLarge,
            maxLines = 4,
            shape = RoundedCornerShape(Radius.ExtraLarge),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent
            )
        )
        FilledIconButton(
            onClick = onSend,
            enabled = value.isNotBlank(),
            modifier = Modifier.size(ComponentSize.IconButton),
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = "Send",
                modifier = Modifier.size(IconSize.Default)
            )
        }
    }
}
