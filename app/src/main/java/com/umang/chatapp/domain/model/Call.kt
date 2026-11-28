package com.umang.chatapp.domain.model

enum class CallDirection { INCOMING, OUTGOING }

data class CallInfo(
    val callId: String,
    val peerPhoneNumber: String,
    val isVideo: Boolean,
    val direction: CallDirection,
)

/** Why a call ended, as shown to the user. */
enum class CallEndReason {
    /** We hung up, or cancelled our own outgoing call. */
    HUNG_UP,

    /** The other side hung up. */
    REMOTE_HUNG_UP,

    /** We declined the incoming call. */
    DECLINED,

    /** The callee declined. */
    REJECTED,

    /** The callee is already in a call (server-generated CALL_REJECT "busy"). */
    BUSY,

    /** Nobody answered in time (server CALL_END "missed", or our own ring timeout). */
    MISSED,

    /** The other side's connection dropped (server CALL_END "peer disconnected"). */
    PEER_DISCONNECTED,

    /** Our own connection to the server dropped; the server ends every call we're in when that happens. */
    CONNECTION_LOST,

    /** Media could not be established or failed mid-call. */
    MEDIA_FAILED,

    /** The server refused a call frame (ERROR), or we couldn't set the call up locally. */
    ERROR,
}

sealed interface CallState {
    data object Idle : CallState

    /** Any state with a call in it. */
    sealed interface WithCall : CallState {
        val call: CallInfo
    }

    data class Ringing(override val call: CallInfo) : WithCall

    /** Accepted; offer/answer and ICE in progress. */
    data class Connecting(override val call: CallInfo) : WithCall

    data class Active(override val call: CallInfo, val connectedAtMillis: Long) : WithCall

    /** Terminal; shown briefly, then the manager returns to [Idle]. */
    data class Ended(override val call: CallInfo, val reason: CallEndReason, val detail: String? = null) : WithCall
}

/** In-call toggles. Speaker defaults on for video and off (earpiece) for voice, like a phone call. */
data class CallControls(
    val microphoneMuted: Boolean = false,
    val cameraOn: Boolean = true,
    val speakerOn: Boolean = false,
    val frontCamera: Boolean = true,
)
