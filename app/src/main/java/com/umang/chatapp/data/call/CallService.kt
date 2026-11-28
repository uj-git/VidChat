package com.umang.chatapp.data.call

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.umang.chatapp.domain.model.CallDirection
import com.umang.chatapp.domain.model.CallInfo
import com.umang.chatapp.domain.model.CallState
import com.umang.chatapp.domain.model.displayLabel
import com.umang.chatapp.domain.repository.CallRepository
import com.umang.chatapp.domain.repository.ContactRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Foreground service for the whole life of a call, ringing included.
 *
 * Type `phoneCall` from the start: it is the type that may be started from a high-priority push while
 * the app is in the background. Once the call is answered (the user is in CallActivity, so the app is
 * in the foreground) it is upgraded to also carry `microphone`, and `camera` for video, so capture
 * keeps working with the screen off or the app in the background.
 *
 * The service only renders [CallRepository.state]: incoming notification plus ringtone while ringing,
 * the ongoing-call notification afterwards, and it stops itself once the call is over.
 */
@AndroidEntryPoint
class CallService : Service() {

    @Inject lateinit var callRepository: CallRepository
    @Inject lateinit var contactRepository: ContactRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var ringer: Ringer
    private var observing = false
    private var sawCall = false
    private var currentTypes = 0
    private val names = mutableMapOf<String, String>()

    override fun onCreate() {
        super.onCreate()
        ringer = Ringer(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForeground must happen promptly on every start; draw what we know right now.
        val pushCallId = intent?.getStringExtra(EXTRA_CALL_ID)
        val pushCaller = intent?.getStringExtra(EXTRA_CALLER)
        val state = callRepository.state.value
        when {
            state is CallState.WithCall && state !is CallState.Ended -> render(state)
            pushCallId != null && pushCaller != null -> {
                val call = CallInfo(pushCallId, pushCaller, isVideo = false, direction = CallDirection.INCOMING)
                goForeground(CallNotifications.incoming(this, call, nameOf(pushCaller)), ringingTypes())
                ringer.start()
            }
            else -> goForeground(placeholder(), ringingTypes())
        }
        if (!observing) {
            observing = true
            scope.launch { callRepository.state.collect(::render) }
            // Started for a push whose call never materialised (already over on the server): don't linger.
            scope.launch {
                delay(START_GRACE_MILLIS)
                if (!sawCall && callRepository.state.value !is CallState.WithCall) stop()
            }
        }
        return START_NOT_STICKY
    }

    private fun render(state: CallState) {
        when (state) {
            CallState.Idle -> if (sawCall) stop()
            is CallState.Ended -> {
                sawCall = true
                ringer.stop()
            }
            is CallState.Ringing -> {
                sawCall = true
                if (state.call.direction == CallDirection.INCOMING) {
                    goForeground(CallNotifications.incoming(this, state.call, nameOf(state.call.peerPhoneNumber)), ringingTypes())
                    ringer.start()
                } else {
                    ringer.stop()
                    goForeground(CallNotifications.ongoing(this, state, nameOf(state.call.peerPhoneNumber)), inCallTypes(state.call))
                }
            }
            is CallState.Connecting, is CallState.Active -> {
                sawCall = true
                ringer.stop()
                goForeground(CallNotifications.ongoing(this, state, nameOf(state.call.peerPhoneNumber)), inCallTypes(state.call))
            }
        }
    }

    private fun goForeground(notification: Notification, types: Int) {
        try {
            ServiceCompat.startForeground(this, CallNotifications.NOTIFICATION_ID, notification, types)
            currentTypes = types
        } catch (e: Exception) {
            // Typically a while-in-use type (mic/camera) refused because we're in the background;
            // keep the call alive on the phoneCall type alone rather than losing the service.
            Log.w(TAG, "startForeground(types=$types) refused: $e")
            if (types != ringingTypes()) goForeground(notification, ringingTypes())
            else getSystemService(NotificationManager::class.java).notify(CallNotifications.NOTIFICATION_ID, notification)
        }
    }

    private fun ringingTypes(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL else 0

    private fun inCallTypes(call: CallInfo): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return ringingTypes()
        var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
        if (granted(Manifest.permission.RECORD_AUDIO)) types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        if (call.isVideo && granted(Manifest.permission.CAMERA)) types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        return types
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun placeholder(): Notification =
        CallNotifications.incoming(this, CallInfo("", "", false, CallDirection.INCOMING), "Incoming call")

    /** The contact's name if we have it; looked up once per number, the notification updates when it lands. */
    private fun nameOf(phoneNumber: String): String {
        names[phoneNumber]?.let { return it }
        names[phoneNumber] = phoneNumber
        scope.launch {
            contactRepository.getContacts().onSuccess { contacts ->
                contacts.firstOrNull { it.phoneNumber == phoneNumber }?.let {
                    names[phoneNumber] = it.displayLabel
                    val state = callRepository.state.value
                    if (state is CallState.WithCall && state !is CallState.Ended) render(state)
                }
            }
        }
        return phoneNumber
    }

    private fun stop() {
        ringer.stop()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        ringer.stop()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "VidChatCallService"
        private const val EXTRA_CALL_ID = "callId"
        private const val EXTRA_CALLER = "caller"
        private const val START_GRACE_MILLIS = 10_000L

        /** From a call push: rings with what the push told us until the replayed CALL_REQUEST arrives. */
        fun startForIncoming(context: Context, callId: String, callerPhoneNumber: String) {
            start(
                context,
                Intent(context, CallService::class.java)
                    .putExtra(EXTRA_CALL_ID, callId)
                    .putExtra(EXTRA_CALLER, callerPhoneNumber),
                fallback = CallInfo(callId, callerPhoneNumber, isVideo = false, direction = CallDirection.INCOMING)
            )
        }

        /**
         * Re-issue the start from a foreground activity once the user is in the call. A foreground
         * service started from the background (the push) is denied while-in-use access to the mic
         * and camera for as long as it runs; a start request made while the app is visible grants it.
         */
        fun refreshFromForeground(context: Context) {
            start(context, Intent(context, CallService::class.java), fallback = null)
        }

        /** For a call that began over the socket (outgoing, or incoming while we were connected). */
        fun startForCurrentCall(context: Context, state: CallState.WithCall) {
            start(
                context,
                Intent(context, CallService::class.java),
                fallback = state.call.takeIf { state is CallState.Ringing && it.direction == CallDirection.INCOMING }
            )
        }

        private fun start(context: Context, intent: Intent, fallback: CallInfo?) {
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                // Android 12+ refuses background FGS starts outside the push exemption. The full-screen
                // incoming notification still works without the service, so post it directly.
                Log.w(TAG, "could not start CallService: $e")
                fallback ?: return
                context.getSystemService(NotificationManager::class.java).notify(
                    CallNotifications.NOTIFICATION_ID,
                    CallNotifications.incoming(context, fallback, fallback.peerPhoneNumber)
                )
            }
        }
    }
}
