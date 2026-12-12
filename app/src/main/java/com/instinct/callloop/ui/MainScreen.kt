package com.instinct.callloop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.instinct.callloop.model.LoopConfig
import com.instinct.callloop.model.LoopRuntimeState
import com.instinct.callloop.model.LoopScreenMode
import com.instinct.callloop.model.ThemeMode
import com.instinct.callloop.model.TimerMode
import com.instinct.callloop.command.CommandParser
import com.instinct.callloop.model.formatCountdown
import com.instinct.callloop.ui.theme.AccentGreen
import com.instinct.callloop.ui.theme.DangerRed
import com.instinct.callloop.ui.theme.DarkBgBottom
import com.instinct.callloop.ui.theme.DarkBgMid
import com.instinct.callloop.ui.theme.DarkBgTop
import com.instinct.callloop.ui.theme.LightBgBottom
import com.instinct.callloop.ui.theme.LightBgTop

/** Parser keys this app can actually change. Others are dropped before the preview. */
private val DIALER_COMMAND_KEYS = setOf("dataCheck", "autoCut", "mute", "speaker", "hold", "boot")

@Composable
fun MainScreen(
    config: LoopConfig,
    loopState: LoopRuntimeState,
    isDefaultDialer: Boolean,
    onToggleLoop: () -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onUpdateConfig: ((LoopConfig) -> LoopConfig) -> Unit
) {
    val isDark = when (config.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(DarkBgTop, DarkBgMid, DarkBgBottom))
    } else {
        Brush.verticalGradient(listOf(LightBgTop, LightBgBottom))
    }

    var intervalInput by remember(config.intervalMinutes) {
        mutableStateOf(
            if (config.intervalMinutes % 1.0 == 0.0) config.intervalMinutes.toInt().toString()
            else config.intervalMinutes.toString()
        )
    }
    var maxCallsInput by remember(config.maxCalls) {
        mutableStateOf(config.maxCalls.toString())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // =====================================================================
        // PINNED TOP SECTION: Bada START / STOP button hamesha dikhe (no scroll)
        // =====================================================================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = "Call Loop",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(10.dp))

            val buttonColor = if (loopState.isRunning) DangerRed else AccentGreen
            Button(
                onClick = onToggleLoop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .shadow(
                        elevation = if (loopState.isRunning) 14.dp else 8.dp,
                        shape = RoundedCornerShape(18.dp),
                        ambientColor = buttonColor,
                        spotColor = buttonColor
                    ),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonColor,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = if (loopState.isRunning) Icons.Rounded.Stop else Icons.Rounded.Call,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (loopState.isRunning) "STOP LOOP" else "START LOOP",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Status Line right below sticky button for instant visibility
            val liveStatus = when {
                loopState.isRunning && loopState.secondsRemaining > 0 ->
                    "Agli call ${formatCountdown(loopState.secondsRemaining)} me (#${loopState.callCount + 1})"
                else -> loopState.statusText
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(if (loopState.isRunning) AccentGreen else MaterialTheme.colorScheme.onSurfaceVariant)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = liveStatus,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        // =====================================================================
        // SCROLLABLE SETTINGS BODY
        // =====================================================================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Default Dialer Card (Turant neeche)
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isDefaultDialer) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = if (isDefaultDialer) AccentGreen else Color(0xFFF59E0B),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Default dialer: ${if (isDefaultDialer) "ON" else "OFF"}",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Button(
                        onClick = onRequestDefaultDialer,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDefaultDialer) AccentGreen else MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        )
                    ) {
                        Text(if (isDefaultDialer) "Active" else "Set as default dialer")
                    }
                }
                if (!isDefaultDialer) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Call dekhna, uthana, mute, speaker aur hold tabhi kaam karega jab ye default phone app ho.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 2. Number, Interval & Max Calls
            SectionCard {
                OutlinedTextField(
                    value = config.phoneNumber,
                    onValueChange = { num -> onUpdateConfig { it.copy(phoneNumber = num) } },
                    label = { Text("Phone Number") },
                    placeholder = { Text("+91 9876543210") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = intervalInput,
                        onValueChange = { raw ->
                            intervalInput = raw
                            raw.toDoubleOrNull()?.takeIf { it > 0.0 }?.let { mins ->
                                onUpdateConfig { it.copy(intervalMinutes = mins) }
                            }
                        },
                        label = { Text("Interval (min)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = maxCallsInput,
                        onValueChange = { raw ->
                            maxCallsInput = raw.filter { it.isDigit() }
                            val parsed = maxCallsInput.toIntOrNull() ?: 0
                            onUpdateConfig { it.copy(maxCalls = parsed) }
                        },
                        label = { Text("Kitni call (0=∞)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // 3. Timer Mode (Default b: Call lagane ke saath timer shuru)
            SectionCard {
                Text(
                    text = "Timer mode",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))

                TimerRadioRow(
                    selected = config.timerMode == TimerMode.ON_CALL_START,
                    title = "Call lagane ke saath timer shuru (Default)",
                    onClick = { onUpdateConfig { it.copy(timerMode = TimerMode.ON_CALL_START) } }
                )
                TimerRadioRow(
                    selected = config.timerMode == TimerMode.AFTER_CALL_END,
                    title = "Call ke baad timer shuru",
                    onClick = { onUpdateConfig { it.copy(timerMode = TimerMode.AFTER_CALL_END) } }
                )
            }

            // 4. Switches
            SectionCard {
                Text(
                    text = "Loop Controls",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))

                SettingSwitchRow(
                    title = "Data check",
                    subtitle = "Internet data chal raha ho to hi call lage",
                    checked = config.dataCheckEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(dataCheckEnabled = v) } }
                )
                SettingSwitchRow(
                    title = "Auto-cut",
                    subtitle = "Timer poora hone par loop call apne aap kate (incoming par nahi)",
                    checked = config.autoCutEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(autoCutEnabled = v) } }
                )
                SettingSwitchRow(
                    title = "Mute",
                    subtitle = "Loop call connect hote hi mic mute ho jaye",
                    checked = config.autoMuteEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(autoMuteEnabled = v) } }
                )
                SettingSwitchRow(
                    title = "Speaker",
                    subtitle = "Loop call connect hote hi speaker on ho jaye",
                    checked = config.autoSpeakerEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(autoSpeakerEnabled = v) } }
                )
                SettingSwitchRow(
                    title = "Hold",
                    subtitle = "Loop call connect hote hi hold par jaye",
                    checked = config.autoHoldEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(autoHoldEnabled = v) } }
                )
                SettingSwitchRow(
                    title = "Restart ke baad khud chalu",
                    subtitle = "Phone reboot hone par active loop apne aap shuru ho",
                    checked = config.autoStartOnBoot,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(autoStartOnBoot = v) } }
                )
            }

            // 4b. Command Box (offline)
            CommandBoxCard(
                config = config,
                loopState = loopState,
                onUpdateConfig = onUpdateConfig
            )

            // 5. Screen Behavior (Rule 4: Fixed single line — Calls: notification only)
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Calls: notification only",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Fixed",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "In-call card khud nahi khulta — notification par tap karne par hi khulega.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 6. Theme Selector (Sabse neeche: System / Dark / Light)
            SectionCard {
                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        ThemeMode.SYSTEM to "System",
                        ThemeMode.DARK to "Dark",
                        ThemeMode.LIGHT to "Light"
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = config.themeMode == mode,
                            onClick = { onUpdateConfig { it.copy(themeMode = mode) } },
                            label = { Text(label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}

@Composable
private fun TimerRadioRow(
    selected: Boolean,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun CommandBoxCard(
    config: LoopConfig,
    loopState: LoopRuntimeState,
    onUpdateConfig: ((LoopConfig) -> LoopConfig) -> Unit
) {
    var text by remember { mutableStateOf(config.commandBoxText) }
    var preview by remember { mutableStateOf<CommandParser.Result?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var noteIsError by remember { mutableStateOf(false) }

    SectionCard {
        Text(
            text = "Command box (offline)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Likh kar setting badlo. Sab kuch phone me hi hota hai - internet, key ya mic nahi lagta.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        SettingSwitchRow(
            title = "Command box",
            subtitle = "Hinglish command se number, interval, call limit, timer aur switches badlo",
            checked = config.commandBoxEnabled,
            onCheckedChange = { v -> onUpdateConfig { it.copy(commandBoxEnabled = v) } }
        )

        if (config.commandBoxEnabled) {
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { typed ->
                    text = typed
                    onUpdateConfig { it.copy(commandBoxText = typed) }
                },
                label = { Text("Command") },
                placeholder = { Text("jaise: 1991 par har 5 minute, 10 call, speaker on") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    val parsed = CommandParser.parse(text)
                    @Suppress("UNCHECKED_CAST")
                    (parsed.switches as MutableMap<String, Boolean>).keys.retainAll(DIALER_COMMAND_KEYS)
                    if (parsed.isEmpty) {
                        preview = null
                        noteIsError = true
                        note = "samajh nahi aaya. Aise likho: 1991 par har 5 minute, 10 call, speaker on"
                    } else {
                        preview = parsed
                        noteIsError = false
                        note = "samajh gaya: " + parsed.summary()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Samajh lo")
            }

            note?.let { line ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (noteIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            if (preview != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val p = preview
                            if (p == null) {
                                Unit
                            } else if (loopState.isRunning) {
                                noteIsError = true
                                note = "Loop chal raha hai - pehle band karo, phir setting lagao"
                            } else {
                                var c = config
                                p.phone?.let { c = c.copy(phoneNumber = it) }
                                p.gapValue?.let { gap ->
                                    c = c.copy(
                                        intervalMinutes = if (p.gapIsMinutes == true) gap else gap / 60.0
                                    )
                                }
                                p.maxCalls?.let { calls -> c = c.copy(maxCalls = calls) }
                                p.timerMode?.let { mode ->
                                    c = c.copy(
                                        timerMode = if (mode == 1) TimerMode.AFTER_CALL_END
                                        else TimerMode.ON_CALL_START
                                    )
                                }
                                p.switches.forEach { (key, value) ->
                                    c = when (key) {
                                        "dataCheck" -> c.copy(dataCheckEnabled = value)
                                        "autoCut" -> c.copy(autoCutEnabled = value)
                                        "mute" -> c.copy(autoMuteEnabled = value)
                                        "speaker" -> c.copy(autoSpeakerEnabled = value)
                                        "hold" -> c.copy(autoHoldEnabled = value)
                                        "boot" -> c.copy(autoStartOnBoot = value)
                                        else -> c
                                    }
                                }
                                val done = p.summary()
                                onUpdateConfig { c }
                                preview = null
                                noteIsError = false
                                note = "lag gaya: " + done
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Apply")
                    }
                    Button(
                        onClick = {
                            preview = null
                            note = null
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}
