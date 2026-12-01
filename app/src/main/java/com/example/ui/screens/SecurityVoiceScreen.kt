package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ActionLogEntity
import com.example.data.preferences.AssistantLanguage
import com.example.data.preferences.JarvisPreferences
import com.example.system.VoiceOption
import com.example.ui.theme.AmberGuard
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudSurface
import com.example.ui.theme.HudSurfaceElevated
import com.example.ui.theme.IceWhite
import com.example.ui.theme.SlateCyan
import com.example.ui.theme.VoidBlack
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val securityInvariants = listOf(
    "Safe Mode ON by default with explicit confirmation cards",
    "Zero API keys stored in APK or GitHub (Firebase AI Logic + App Check)",
    "No Root access, No Bootloader unlock, No Android OS modification",
    "No hidden background surveillance — wake word runs visibly on toggle",
    "No access or deletion of personal photos, files, contacts, or SMS"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecurityVoiceScreen(
    preferences: JarvisPreferences,
    availableVoices: List<VoiceOption>,
    activeVoiceLabel: String,
    actionLogs: List<ActionLogEntity>,
    onBackToCore: () -> Unit,
    onSetSafeMode: (Boolean) -> Unit,
    onSetRequireConfirmation: (Boolean) -> Unit,
    onSetVoiceOutput: (Boolean) -> Unit,
    onSetWakeWord: (Boolean) -> Unit,
    onSetLanguage: (AssistantLanguage) -> Unit,
    onSelectVoice: (String) -> Unit,
    onSetPitch: (Float) -> Unit,
    onSetRate: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToCore)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Security & Safe Mode System
            item {
                Surface(
                    color = HudSurface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, EmeraldOnline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = EmeraldOnline,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "SECURITY & SAFE MODE SYSTEM",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldOnline,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        SettingSwitchRow(
                            title = "Safe Mode Protection",
                            subtitle = "Enforces strict action policies & permission prompts before phone controls.",
                            checked = preferences.safeModeEnabled,
                            onCheckedChange = onSetSafeMode,
                            testTag = "safe_mode_switch"
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        SettingSwitchRow(
                            title = "Require Confirmation Prompt",
                            subtitle = "Show Allow/Cancel card before opening apps, changing volume, or external links.",
                            checked = preferences.requireConfirmationForActions,
                            onCheckedChange = onSetRequireConfirmation,
                            testTag = "confirm_actions_switch"
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = HudBorder
                        )

                        securityInvariants.forEach { rule ->
                            Row(
                                modifier = Modifier.padding(vertical = 3.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = EmeraldOnline,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = rule,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateCyan
                                )
                            }
                        }
                    }
                }
            }

            // 2. Voice & Wake Word Configuration
            item {
                Surface(
                    color = HudSurface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "VOICE & WAKE WORD ENGINE",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricCyan,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        SettingSwitchRow(
                            title = "Spoken AI Voice Output",
                            subtitle = "Active voice: $activeVoiceLabel",
                            checked = preferences.voiceOutputEnabled,
                            onCheckedChange = onSetVoiceOutput,
                            testTag = "voice_output_switch"
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        SettingSwitchRow(
                            title = "Wake Word: \"Hello Radhe Radhe Bhai\"",
                            subtitle = "Foreground-only voice listener while app is open. Never records silently in background.",
                            checked = preferences.wakeWordEnabled,
                            onCheckedChange = onSetWakeWord,
                            testTag = "wake_word_switch"
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = HudBorder
                        )

                        Text(
                            text = "Conversation Language Mode",
                            style = MaterialTheme.typography.titleMedium,
                            color = IceWhite
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistantLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = preferences.language == lang,
                                    onClick = { onSetLanguage(lang) },
                                    label = { Text(lang.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricCyan.copy(alpha = 0.18f),
                                        selectedLabelColor = ElectricCyan
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Voice Pitch: ${"%.2f".format(preferences.speechPitch)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CyanSoft
                        )
                        Slider(
                            value = preferences.speechPitch,
                            onValueChange = onSetPitch,
                            valueRange = 0.65f..1.25f,
                            colors = SliderDefaults.colors(
                                thumbColor = ElectricCyan,
                                activeTrackColor = ElectricCyan
                            )
                        )

                        Text(
                            text = "Voice Speed: ${"%.2f".format(preferences.speechRate)}x",
                            style = MaterialTheme.typography.bodySmall,
                            color = CyanSoft
                        )
                        Slider(
                            value = preferences.speechRate,
                            onValueChange = onSetRate,
                            valueRange = 0.7f..1.4f,
                            colors = SliderDefaults.colors(
                                thumbColor = ElectricCyan,
                                activeTrackColor = ElectricCyan
                            )
                        )

                        if (availableVoices.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Available Hindi / Indian English Voices",
                                style = MaterialTheme.typography.titleMedium,
                                color = IceWhite
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = preferences.preferredVoiceName.isBlank(),
                                    onClick = { onSelectVoice("") },
                                    label = { Text("Auto Hindi Male") }
                                )
                                availableVoices.take(6).forEach { voice ->
                                    FilterChip(
                                        selected = preferences.preferredVoiceName == voice.name,
                                        onClick = { onSelectVoice(voice.name) },
                                        label = { Text(voice.displayLabel) }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onTestVoice,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
                                contentColor = VoidBlack
                            ),
                            modifier = Modifier.testTag("test_voice_button")
                        ) {
                            Text("Test Hindi Male Voice", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 3. Transparent Action Audit Log
            item {
                Surface(
                    color = HudSurface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "ACTION AUDIT LOG",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricCyan,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (actionLogs.isNotEmpty()) {
                                IconButton(
                                    onClick = onClearLogs,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Clear audit log",
                                        tint = SlateCyan
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        if (actionLogs.isEmpty()) {
                            Text(
                                text = "No device actions executed yet. Every action and permission decision is logged here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateCyan
                            )
                        } else {
                            val fmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                actionLogs.take(15).forEach { log ->
                                    val statusColor = when (log.status) {
                                        "EXECUTED", "CONFIRMED" -> EmeraldOnline
                                        "CANCELLED" -> AmberGuard
                                        else -> CoralAlert
                                    }
                                    Surface(
                                        color = HudSurfaceElevated,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, HudBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = log.actionTitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = IceWhite,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Text(
                                                    text = "${log.category} · ${fmt.format(Date(log.timestamp))}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SlateCyan
                                                )
                                            }
                                            Text(
                                                text = log.status,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = statusColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = IceWhite
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SlateCyan
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidBlack,
                checkedTrackColor = ElectricCyan
            )
        )
    }
}
