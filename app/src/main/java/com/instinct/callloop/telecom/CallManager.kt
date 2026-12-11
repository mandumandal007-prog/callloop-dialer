package com.instinct.callloop.telecom

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.VideoProfile
import com.instinct.callloop.model.CallUiState
import com.instinct.callloop.model.SimpleCallState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

/**
 * Central Telecom Call Manager.
 * Tracks multiple calls cleanly for call waiting:
 * - Never auto-opens full screen for incoming calls.
 * - Answering a waiting call puts the first call on hold.
 * - Declining a waiting call disconnects ONLY the incoming/waiting call.
 * - Tracks whether a call is loop-owned vs incoming/external so Auto-Cut NEVER cuts incoming calls.
 */
object CallManager {

    private var inCallServiceRef: WeakReference<InCallService>? = null
    private val trackedCalls = mutableListOf<Call>()
    private val callCallbacks = mutableMapOf<Call, Call.Callback>()

    // Set by CallLoopService right before placing a loop call
    @Volatile
    private var expectingLoopCallTimestamp: Long = 0L

    private var loopOwnedCall: Call? = null
    private var incomingCalls = mutableSetOf<Call>()

    private var currentMuted: Boolean = false
    private var currentSpeaker: Boolean = false

    private val _uiState = MutableStateFlow(CallUiState())
    val uiState: StateFlow<CallUiState> = _uiState.asStateFlow()

    var onLoopCallConnected: (() -> Unit)? = null
    var onLoopCallEnded: (() -> Unit)? = null
    var onIncomingCallArrived: ((String) -> Unit)? = null
    var onIncomingCallDismissed: (() -> Unit)? = null
    var onCallStateChanged: (() -> Unit)? = null

    fun attachService(service: InCallService) {
        inCallServiceRef = WeakReference(service)
    }

    fun detachService() {
        inCallServiceRef = null
    }

    fun markExpectingLoopOutgoingCall() {
        expectingLoopCallTimestamp = System.currentTimeMillis()
    }

    fun onCallAdded(call: Call) {
        if (!trackedCalls.contains(call)) {
            trackedCalls.add(call)
        }

        val isIncoming = isCallIncoming(call)
        if (isIncoming) {
            incomingCalls.add(call)
            val caller = extractNumber(call)
            onIncomingCallArrived?.invoke(caller)
        } else {
            // Check if this outgoing call was just placed by CallLoopService (within 8s)
            val now = System.currentTimeMillis()
            if (now - expectingLoopCallTimestamp <= 8_000L) {
                loopOwnedCall = call
                expectingLoopCallTimestamp = 0L
            }
        }

        val callback = object : Call.Callback() {
            override fun onStateChanged(c: Call, state: Int) {
                if (c == loopOwnedCall && state == Call.STATE_ACTIVE) {
                    onLoopCallConnected?.invoke()
                }
                if (state != Call.STATE_RINGING && getRingingCall() == null) {
                    inCallServiceRef?.get()?.let { IncomingRinger.stop(it) }
                }
                if (state == Call.STATE_DISCONNECTED) {
                    handleCallDisconnected(c)
                }
                publishState()
                onCallStateChanged?.invoke()
            }

            override fun onDetailsChanged(c: Call, details: Call.Details) {
                publishState()
            }
        }

        callCallbacks[call] = callback
        call.registerCallback(callback)
        publishState()
        onCallStateChanged?.invoke()
    }

    fun onCallRemoved(call: Call) {
        handleCallDisconnected(call)
        callCallbacks.remove(call)?.let { call.unregisterCallback(it) }
        trackedCalls.remove(call)
        publishState()
        onCallStateChanged?.invoke()
    }

    private fun handleCallDisconnected(call: Call) {
        val wasLoopCall = (call == loopOwnedCall)
        val wasIncoming = incomingCalls.remove(call)

        if (wasLoopCall) {
            loopOwnedCall = null
            onLoopCallEnded?.invoke()
        }
        if (wasIncoming) {
            if (getRingingCall() == null) {
                onIncomingCallDismissed?.invoke()
            }
        }
    }

    fun onAudioStateChanged(audioState: CallAudioState) {
        currentMuted = audioState.isMuted
        currentSpeaker = (audioState.route == CallAudioState.ROUTE_SPEAKER)
        publishState()
        onCallStateChanged?.invoke()
    }

    fun toggleMute() {
        setMuted(!currentMuted)
    }

    fun setMuted(muted: Boolean) {
        inCallServiceRef?.get()?.setMuted(muted)
        currentMuted = muted
        publishState()
        onCallStateChanged?.invoke()
    }

    fun toggleSpeaker() {
        setSpeaker(!currentSpeaker)
    }

    fun setSpeaker(enabled: Boolean) {
        val route = if (enabled) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_WIRED_OR_EARPIECE
        inCallServiceRef?.get()?.setAudioRoute(route)
        currentSpeaker = enabled
        publishState()
        onCallStateChanged?.invoke()
    }

    fun toggleHold() {
        val primary = getPrimaryNonRingingCall() ?: return
        if (primary.state == Call.STATE_HOLDING) {
            primary.unhold()
        } else if (primary.state == Call.STATE_ACTIVE) {
            primary.hold()
        }
    }

    fun setHold(hold: Boolean) {
        val primary = getPrimaryNonRingingCall() ?: return
        if (hold && primary.state == Call.STATE_ACTIVE) {
            primary.hold()
        } else if (!hold && primary.state == Call.STATE_HOLDING) {
            primary.unhold()
        }
    }

    /**
     * Answers incoming/waiting call.
     * Call Waiting rule: if another call is active, put it on hold first so user doesn't lose it.
     * Includes TelecomManager.acceptRingingCall() fallback so Answer always works from notification.
     */
    fun answerIncomingCall(context: Context? = null) {
        val ctx = context ?: inCallServiceRef?.get()
        ctx?.let { IncomingRinger.stop(it) }

        val ringing = getRingingCall()
        if (ringing != null) {
            val existingActive = trackedCalls.firstOrNull {
                it != ringing && it.state == Call.STATE_ACTIVE
            }
            existingActive?.hold()
            ringing.answer(VideoProfile.STATE_AUDIO_ONLY)
        } else if (ctx != null) {
            // Fallback via TelecomManager if InCallService call list was empty
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ANSWER_PHONE_CALLS)
                == PackageManager.PERMISSION_GRANTED
            ) {
                try {
                    val tm = ctx.getSystemService(TelecomManager::class.java)
                    @Suppress("DEPRECATION")
                    tm?.acceptRingingCall()
                } catch (_: Throwable) {
                }
            }
        }

        onIncomingCallDismissed?.invoke()
        publishState()
        onCallStateChanged?.invoke()
    }

    /**
     * Declines ONLY the incoming/waiting call.
     * Existing active call & loop remain untouched.
     */
    fun declineIncomingCall(context: Context? = null) {
        val ctx = context ?: inCallServiceRef?.get()
        ctx?.let { IncomingRinger.stop(it) }

        val ringing = getRingingCall()
        if (ringing != null) {
            ringing.reject(false, null)
        } else if (ctx != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ANSWER_PHONE_CALLS)
                == PackageManager.PERMISSION_GRANTED
            ) {
                try {
                    val tm = ctx.getSystemService(TelecomManager::class.java)
                    @Suppress("DEPRECATION")
                    tm?.endCall()
                } catch (_: Throwable) {
                }
            }
        }

        onIncomingCallDismissed?.invoke()
        publishState()
        onCallStateChanged?.invoke()
    }

    /**
     * Disconnects the active/primary call (Cut button).
     */
    fun disconnectPrimaryCall() {
        val target = getPrimaryNonRingingCall() ?: trackedCalls.firstOrNull() ?: return
        target.disconnect()
    }

    /**
     * Disconnects ONLY the loop-owned call (used by Auto-Cut).
     * Strictly refuses to cut if any incoming/external call is active!
     */
    fun disconnectLoopCallIfSafe(): Boolean {
        if (hasAnyIncomingOrExternalCall()) return false
        val target = loopOwnedCall ?: return false
        if (target.state != Call.STATE_DISCONNECTED && target.state != Call.STATE_DISCONNECTING) {
            target.disconnect()
            return true
        }
        return false
    }

    fun playDtmf(digit: Char) {
        val primary = getPrimaryNonRingingCall() ?: return
        primary.playDtmfTone(digit)
        primary.stopDtmfTone()
    }

    fun hasAnyIncomingOrExternalCall(): Boolean {
        return incomingCalls.any {
            it.state != Call.STATE_DISCONNECTED && it.state != Call.STATE_DISCONNECTING
        }
    }

    fun hasActiveLoopCall(): Boolean {
        val c = loopOwnedCall ?: return false
        return c.state != Call.STATE_DISCONNECTED && c.state != Call.STATE_DISCONNECTING
    }

    private fun getRingingCall(): Call? {
        return trackedCalls.lastOrNull { it.state == Call.STATE_RINGING }
            ?: incomingCalls.lastOrNull {
                it.state == Call.STATE_RINGING ||
                    it.state == Call.STATE_NEW ||
                    it.state == Call.STATE_SELECT_PHONE_ACCOUNT
            }
    }

    private fun getPrimaryNonRingingCall(): Call? {
        return trackedCalls.firstOrNull { it.state == Call.STATE_ACTIVE }
            ?: trackedCalls.firstOrNull { it.state == Call.STATE_DIALING || it.state == Call.STATE_CONNECTING }
            ?: trackedCalls.firstOrNull { it.state == Call.STATE_HOLDING }
    }

    private fun isCallIncoming(call: Call): Boolean {
        if (call.state == Call.STATE_RINGING) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return call.details.callDirection == Call.Details.DIRECTION_INCOMING
        }
        return false
    }

    private fun extractNumber(call: Call): String {
        val handle = call.details?.handle
        val num = handle?.schemeSpecificPart
        return if (!num.isNullOrBlank()) num else "Unknown Number"
    }

    private fun mapState(state: Int): SimpleCallState = when (state) {
        Call.STATE_DIALING, Call.STATE_CONNECTING -> SimpleCallState.DIALING
        Call.STATE_RINGING -> SimpleCallState.RINGING
        Call.STATE_ACTIVE -> SimpleCallState.ACTIVE
        Call.STATE_HOLDING -> SimpleCallState.HOLDING
        Call.STATE_DISCONNECTED, Call.STATE_DISCONNECTING -> SimpleCallState.DISCONNECTED
        else -> SimpleCallState.IDLE
    }

    private fun publishState() {
        val primary = getPrimaryNonRingingCall()
        val ringing = getRingingCall()
        val activeCount = trackedCalls.count {
            it.state != Call.STATE_DISCONNECTED && it.state != Call.STATE_DISCONNECTING
        }

        _uiState.value = CallUiState(
            hasActiveCall = primary != null,
            displayNumber = primary?.let { extractNumber(it) } ?: "",
            callState = primary?.let { mapState(it.state) } ?: SimpleCallState.IDLE,
            isMuted = currentMuted,
            isSpeakerOn = currentSpeaker,
            isOnHold = primary?.state == Call.STATE_HOLDING,
            isIncomingRinging = ringing != null,
            incomingNumber = ringing?.let { extractNumber(it) } ?: "",
            isExternalOrIncomingActive = hasAnyIncomingOrExternalCall(),
            isLoopOwnedCall = (primary != null && primary == loopOwnedCall),
            activeCallCount = activeCount
        )
    }
}
