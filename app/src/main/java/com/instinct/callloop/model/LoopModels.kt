package com.instinct.callloop.model

enum class TimerMode {
    AFTER_CALL_END,   // (a) Call ke baad timer shuru
    ON_CALL_START     // (b) Call lagane ke saath timer shuru (Default)
}

enum class LoopScreenMode {
    FULL_CARD,        // Full in-call screen for loop calls
    NOTIFICATION_ONLY // Sirf notification
}

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

data class LoopConfig(
    val phoneNumber: String = "",
    val intervalMinutes: Double = 3.0,
    val timerMode: TimerMode = TimerMode.ON_CALL_START,
    val maxCalls: Int = 0, // 0 = kabhi nahi rukna
    val dataCheckEnabled: Boolean = false,
    val autoCutEnabled: Boolean = false,
    val autoMuteEnabled: Boolean = false,
    val autoSpeakerEnabled: Boolean = false,
    val autoHoldEnabled: Boolean = false,
    val autoStartOnBoot: Boolean = false,
    val loopScreenMode: LoopScreenMode = LoopScreenMode.FULL_CARD,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val commandBoxEnabled: Boolean = false,
    val commandBoxText: String = ""
)

data class LoopRuntimeState(
    val isRunning: Boolean = false,
    val callCount: Int = 0,
    val secondsRemaining: Long = 0L,
    val statusText: String = "Loop band hai",
    val isPausedForIncoming: Boolean = false,
    val isWaitingForData: Boolean = false
)

enum class SimpleCallState {
    IDLE,
    DIALING,
    RINGING,
    ACTIVE,
    HOLDING,
    DISCONNECTED
}

data class CallUiState(
    val hasActiveCall: Boolean = false,
    val displayNumber: String = "",
    val callState: SimpleCallState = SimpleCallState.IDLE,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isOnHold: Boolean = false,
    val isIncomingRinging: Boolean = false,
    val incomingNumber: String = "",
    val isExternalOrIncomingActive: Boolean = false,
    val isLoopOwnedCall: Boolean = false,
    val activeCallCount: Int = 0
)

fun formatCountdown(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val mins = safe / 60
    val secs = safe % 60
    return String.format("%02d:%02d", mins, secs)
}
