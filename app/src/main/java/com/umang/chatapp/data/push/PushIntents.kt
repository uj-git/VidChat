package com.umang.chatapp.data.push

/**
 * Keys shared by FCM data payloads and the intents built from them. A tapped system-tray message
 * notification launches MainActivity with the FCM data keys as extras, so our own notifications use
 * the very same keys and MainActivity reads one shape.
 */
object PushIntents {
    const val KEY_TYPE = "type"
    const val KEY_SENDER = "senderPhoneNumber"
    const val KEY_CALL_ID = "callId"
    const val KEY_CALLER = "callerPhoneNumber"

    const val TYPE_CHAT = "CHAT"
    const val TYPE_CALL_REQUEST = "CALL_REQUEST"
}
