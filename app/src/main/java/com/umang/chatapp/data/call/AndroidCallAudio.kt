package com.umang.chatapp.data.call

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.PowerManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Call audio the way a phone call behaves: MODE_IN_COMMUNICATION with transient exclusive focus (other
 * apps pause, not duck), earpiece for voice and speaker for video by default, the proximity sensor
 * blanking the screen while a voice call is held to the ear, and a ringback tone while the callee's
 * phone rings. Everything is restored on [stop], which is safe to call more than once.
 */
@Singleton
class AndroidCallAudio @Inject constructor(
    @ApplicationContext private val context: Context,
) : CallAudio {

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private var focusRequest: AudioFocusRequest? = null
    private var previousMode = AudioManager.MODE_NORMAL
    private var ringback: ToneGenerator? = null
    private var proximityLock: PowerManager.WakeLock? = null
    private var active = false

    @Synchronized
    override fun start(isVideo: Boolean) {
        if (active) return
        active = true
        previousMode = audioManager.mode
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .build()
        audioManager.requestAudioFocus(request)
        focusRequest = request
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        setSpeakerOn(isVideo)
    }

    @Synchronized
    override fun setSpeakerOn(on: Boolean) {
        if (!active) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val wanted = if (on) AudioDeviceInfo.TYPE_BUILTIN_SPEAKER else AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
            // A connected headset wins over the earpiece; only force the speaker when asked to.
            val headset = audioManager.availableCommunicationDevices.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
            }
            val device = if (!on && headset != null) headset
            else audioManager.availableCommunicationDevices.firstOrNull { it.type == wanted }
            if (device != null) audioManager.setCommunicationDevice(device)
        } else {
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = on
        }
        updateProximity(earpiece = !on)
    }

    @Synchronized
    override fun setRingback(playing: Boolean) {
        if (playing && ringback == null) {
            ringback = runCatching {
                ToneGenerator(AudioManager.STREAM_VOICE_CALL, RINGBACK_VOLUME).apply {
                    startTone(ToneGenerator.TONE_SUP_RINGTONE)
                }
            }.getOrNull()
        } else if (!playing) {
            ringback?.stopTone()
            ringback?.release()
            ringback = null
        }
    }

    @Synchronized
    override fun stop() {
        setRingback(false)
        if (!active) return
        active = false
        updateProximity(earpiece = false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) audioManager.clearCommunicationDevice()
        else @Suppress("DEPRECATION") run { audioManager.isSpeakerphoneOn = false }
        audioManager.mode = previousMode
        focusRequest?.let(audioManager::abandonAudioFocusRequest)
        focusRequest = null
    }

    private fun updateProximity(earpiece: Boolean) {
        if (earpiece && proximityLock == null) {
            val power = context.getSystemService(PowerManager::class.java)
            if (power.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
                proximityLock = power.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "VidChat:proximity")
                    .apply { acquire(MAX_CALL_MILLIS) }
            }
        } else if (!earpiece) {
            proximityLock?.takeIf { it.isHeld }?.release()
            proximityLock = null
        }
    }

    private companion object {
        const val RINGBACK_VOLUME = 60
        const val MAX_CALL_MILLIS = 4 * 60 * 60 * 1_000L
    }
}
