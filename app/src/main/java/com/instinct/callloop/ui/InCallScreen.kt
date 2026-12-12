package com.instinct.callloop.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.instinct.callloop.model.CallUiState
import com.instinct.callloop.model.LoopRuntimeState
import com.instinct.callloop.model.SimpleCallState
import com.instinct.callloop.model.formatCountdown
import com.instinct.callloop.ui.theme.AccentBlue
import com.instinct.callloop.ui.theme.AccentGreen
import com.instinct.callloop.ui.theme.DangerRed
import com.instinct.callloop.ui.theme.DarkBgBottom
import com.instinct.callloop.ui.theme.DarkBgMid
import com.instinct.callloop.ui.theme.DarkBgTop

@Composable
fun InCallScreen(
    callState: CallUiState,
    loopState: LoopRuntimeState,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleHold: () -> Unit,
    onCutCall: () -> Unit,
    onStopLoop: () -> Unit,
    onDtmfDigit: (Char) -> Unit
) {
    var showKeypad by remember { mutableStateOf(false) }
    var dtmfEntered by remember { mutableStateOf("") }
    var honestNoticeTitle by remember { mutableStateOf<String?>(null) }
    var honestNoticeBody by remember { mutableStateOf<String?>(null) }

    val bgBrush = Brush.verticalGradient(listOf(DarkBgTop, DarkBgMid, DarkBgBottom))

    // Pulse animation behind number when loop is active
    val infiniteTransition = rememberInfiniteTransition(label = "loopPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.24f,
        targetValue = 0.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Box(modifier = Modifier.fillMaxSize().background(bgBrush)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // =====================================================================
            // TOP HEADER: Label + Pulse Ring + Big Number + Status Dot + Countdown
            // =====================================================================
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 18.dp)
            ) {
                Text(
                    text = if (loopState.isRunning) "CALL LOOP" else "ACTIVE CALL",
                    color = AccentBlue,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                Box(contentAlignment = Alignment.Center) {
                    if (loopState.isRunning) {
                        Box(
                            modifier = Modifier
                                .size(164.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(AccentBlue.copy(alpha = pulseAlpha))
                        )
                        Box(
                            modifier = Modifier
                                .size(124.dp)
                                .clip(CircleShape)
                                .background(AccentBlue.copy(alpha = 0.08f))
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = callState.displayNumber.ifBlank { "Dialing..." },
                            color = Color.White,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        val statusLabel = when (callState.callState) {
                            SimpleCallState.DIALING -> "Call lag rahi hai..."
                            SimpleCallState.HOLDING -> "Call hold par hai"
                            SimpleCallState.ACTIVE -> "Call chalu hai"
                            else -> "Call chalu hai"
                        }
                        val dotColor = when (callState.callState) {
                            SimpleCallState.HOLDING -> Color(0xFFF59E0B)
                            else -> AccentGreen
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = statusLabel,
                                color = Color(0xFFE2E8F0),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        if (loopState.isRunning) {
                            Spacer(modifier = Modifier.height(6.dp))
                            val nextText = if (loopState.secondsRemaining > 0) {
                                "Agli call ${formatCountdown(loopState.secondsRemaining)} me (#${loopState.callCount + 1})"
                            } else {
                                loopState.statusText
                            }
                            Text(
                                text = nextText,
                                color = AccentBlue,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // =====================================================================
            // MIDDLE: EITHER 8-BUTTON GRID (2 LINES OF 4) OR IN-CALL DTMF KEYPAD
            // =====================================================================
            if (showKeypad) {
                InCallKeypad(
                    enteredDigits = dtmfEntered,
                    onDigitClick = { digit ->
                        dtmfEntered += digit
                        onDtmfDigit(digit)
                    },
                    onClose = { showKeypad = false }
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Line 1: Mute, Speaker, Keypad, Hold
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        RoundActionButton(
                            icon = if (callState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            label = if (callState.isMuted) "Unmute" else "Mute",
                            isActive = callState.isMuted,
                            onClick = onToggleMute
                        )
                        RoundActionButton(
                            icon = Icons.Rounded.VolumeUp,
                            label = "Speaker",
                            isActive = callState.isSpeakerOn,
                            onClick = onToggleSpeaker
                        )
                        RoundActionButton(
                            icon = Icons.Rounded.Dialpad,
                            label = "Keypad",
                            isActive = showKeypad,
                            onClick = { showKeypad = true }
                        )
                        RoundActionButton(
                            icon = Icons.Rounded.Pause,
                            label = "Hold",
                            isActive = callState.isOnHold,
                            onClick = onToggleHold
                        )
                    }

                    // Line 2: Recording, Video, Add call, More (Honest system-dialer explanations)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        RoundActionButton(
                            icon = Icons.Rounded.FiberManualRecord,
                            label = "Recording",
                            isActive = false,
                            onClick = {
                                honestNoticeTitle = "Call Recording"
                                honestNoticeBody =
                                    "Android 10 ke baad kisi bhi third-party app ke liye call recording band hai. Call record karne ke liye phone ka system dialer chahiye."
                            }
                        )
                        RoundActionButton(
                            icon = Icons.Rounded.Videocam,
                            label = "Video",
                            isActive = false,
                            onClick = {
                                honestNoticeTitle = "Video Call"
                                honestNoticeBody =
                                    "Chalu voice call ke beech video add nahi ho sakta. Video call ke liye system dialer ya alag video app chahiye."
                            }
                        )
                        RoundActionButton(
                            icon = Icons.Rounded.Call,
                            label = "Add call",
                            isActive = false,
                            onClick = {
                                honestNoticeTitle = "Add Call / Call Waiting"
                                honestNoticeBody =
                                    "Multi-call merge ke liye system dialer behtar hota hai. Call waiting ke liye aapki SIM (jaise Jio) ki line par Call Waiting ON hona zaroori hai — app khud on nahi kar sakta."
                            }
                        )
                        RoundActionButton(
                            icon = Icons.Rounded.MoreHoriz,
                            label = "More",
                            isActive = false,
                            onClick = {
                                honestNoticeTitle = "Call & Loop Info"
                                honestNoticeBody =
                                    "Active calls: ${callState.activeCallCount}\n" +
                                        "Loop status: ${if (loopState.isRunning) "ON (Call #${loopState.callCount})" else "OFF"}\n\n" +
                                        "Note: Recording aur Video upgrade Android restriction ki wajah se sirf system dialer me hi chalti hai."
                            }
                        )
                    }
                }
            }

            // =====================================================================
            // BOTTOM: Bada Laal Cut Button (with soft red glow) + "Loop band karo"
            // =====================================================================
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    // Soft red glow halo
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        DangerRed.copy(alpha = 0.42f),
                                        DangerRed.copy(alpha = 0.0f)
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .clip(CircleShape)
                            .background(DangerRed)
                            .clickable(onClick = onCutCall),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CallEnd,
                            contentDescription = "Cut Call",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

            }
        }
        if (loopState.isRunning) {
            LoopStopPill(
                onClick = onStopLoop,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 8.dp, end = 16.dp)
            )
        }
    }


    // Honest system-dialer explanation dialog
    if (honestNoticeTitle != null && honestNoticeBody != null) {
        AlertDialog(
            onDismissRequest = {
                honestNoticeTitle = null
                honestNoticeBody = null
            },
            title = { Text(honestNoticeTitle!!) },
            text = { Text(honestNoticeBody!!) },
            confirmButton = {
                Button(onClick = {
                    honestNoticeTitle = null
                    honestNoticeBody = null
                }) {
                    Text("Samajh gaya")
                }
            }
        )
    }
}

@Composable
private fun RoundActionButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val bgColor = if (isActive) AccentBlue else Color(0xFF1B2740)
    val iconColor = if (isActive) Color(0xFF07131F) else Color(0xFFF1F5F9)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(74.dp)
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(bgColor)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconColor,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = if (isActive) AccentBlue else Color(0xFFCBD5E1),
            fontSize = 12.sp,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun LoopStopPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = DangerRed,
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Loop band karo",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun InCallKeypad(
    enteredDigits: String,
    onDigitClick: (Char) -> Unit,
    onClose: () -> Unit
) {
    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
        listOf('*', '0', '#')
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = enteredDigits.ifEmpty { "Keypad (DTMF)" },
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 2.sp
        )
        Spacer(modifier = Modifier.height(12.dp))

        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.padding(vertical = 6.dp)
            ) {
                row.forEach { digit ->
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1B2740))
                            .clickable { onDigitClick(digit) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = digit.toString(),
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = onClose,
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Hide Keypad")
        }
    }
}
