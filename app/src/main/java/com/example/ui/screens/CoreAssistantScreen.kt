package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ChatMessageEntity
import com.example.data.preferences.JarvisPreferences
import com.example.security.PendingDeviceAction
import com.example.system.DeviceTelemetry
import com.example.system.ListeningMode
import com.example.ui.CoreAnimationState
import com.example.ui.components.JarvisCoreCanvas
import com.example.ui.components.SafeModeConfirmationCard
import com.example.ui.components.TelemetryHeaderStrip
import com.example.ui.theme.AmberGuard
import com.example.ui.theme.AzurePulse
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.DeepAzure
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudSurface
import com.example.ui.theme.HudSurfaceElevated
import com.example.ui.theme.IceWhite
import com.example.ui.theme.SlateCyan
import com.example.ui.theme.VoidBlack

private data class QuickPromptItem(
    val label: String,
    val prompt: String
)

private val quickPrompts = listOf(
    QuickPromptItem("Battery", "Battery kitni hai?"),
    QuickPromptItem("Torch ON", "Flashlight on karo"),
    QuickPromptItem("Time", "Abhi time aur date kya hai?"),
    QuickPromptItem("Weather", "Delhi ka mausam batao"),
    QuickPromptItem("News", "Aaj ki taaza khabar sunao"),
    QuickPromptItem("YouTube", "YouTube par Lo-fi study music search karo")
)

@Composable
fun CoreAssistantScreen(
    coreState: CoreAnimationState,
    rmsLevel: Float,
    partialTranscript: String,
    listeningMode: ListeningMode,
    telemetry: DeviceTelemetry,
    preferences: JarvisPreferences,
    messages: List<ChatMessageEntity>,
    streamingReply: String?,
    pendingAction: PendingDeviceAction?,
    statusBanner: String?,
    onDismissBanner: () -> Unit,
    onMicTap: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleVoice: () -> Unit,
    onToggleTorch: () -> Unit,
    onSubmitText: (String) -> Unit,
    onApproveAction: () -> Unit,
    onDenyAction: () -> Unit,
    onOpenActionUrl: (String, String) -> Unit,
    onSpeakMessage: (String) -> Unit,
    onClearChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    val itemCount = messages.size + if (streamingReply != null) 1 else 0
    LaunchedEffect(itemCount, streamingReply) {
        if (itemCount > 0) {
            listState.animateScrollToItem(itemCount - 1)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TelemetryHeaderStrip(
                telemetry = telemetry,
                safeModeEnabled = preferences.safeModeEnabled,
                voiceEnabled = preferences.voiceOutputEnabled,
                onToggleVoice = onToggleVoice,
                onToggleTorch = onToggleTorch
            )

            // Compact Hero Core + Wake Word Control
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = HudSurface.copy(alpha = 0.68f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, HudBorder.copy(alpha = 0.7f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp, horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    JarvisCoreCanvas(
                        state = coreState,
                        rmsLevel = rmsLevel,
                        isOnline = telemetry.isOnline,
                        onCoreTap = onMicTap,
                        coreSize = 148.dp
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = preferences.wakeWordEnabled,
                            onClick = { onToggleWakeWord(!preferences.wakeWordEnabled) },
                            modifier = Modifier.testTag("wake_word_chip"),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Hearing,
                                    contentDescription = stringResource(R.string.cd_wake_toggle),
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (preferences.wakeWordEnabled) {
                                        "Wake: \"Hello Radhe Radhe Bhai\""
                                    } else {
                                        "Enable \"Hello Radhe Radhe Bhai\""
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldOnline.copy(alpha = 0.16f),
                                selectedLabelColor = EmeraldOnline,
                                selectedLeadingIconColor = EmeraldOnline
                            )
                        )

                        IconButton(
                            onClick = onClearChat,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = stringResource(R.string.cd_clear_chat),
                                tint = SlateCyan
                            )
                        }
                    }

                    AnimatedVisibility(visible = partialTranscript.isNotBlank()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            color = ElectricCyan.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "“$partialTranscript”",
                                style = MaterialTheme.typography.bodySmall,
                                color = CyanSoft,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Status / Error Banner
            AnimatedVisibility(visible = !statusBanner.isNullOrBlank()) {
                Surface(
                    color = AmberGuard.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AmberGuard.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = statusBanner.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberGuard,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissBanner) {
                            Text("OK", color = AmberGuard)
                        }
                    }
                }
            }

            // Pending Safe Mode Action Confirmation Card
            AnimatedVisibility(visible = pendingAction != null) {
                pendingAction?.let { action ->
                    SafeModeConfirmationCard(
                        action = action,
                        onApprove = onApproveAction,
                        onDeny = onDenyAction
                    )
                }
            }

            // Conversation History
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("chat_message_list"),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    ChatMessageBubble(
                        message = msg,
                        onOpenUrl = { url, label -> onOpenActionUrl(label, url) },
                        onSpeak = { onSpeakMessage(msg.text) }
                    )
                }

                if (streamingReply != null) {
                    item(key = "streaming_item") {
                        ChatMessageBubble(
                            message = ChatMessageEntity(
                                id = -1L,
                                sender = "JARVIS",
                                text = streamingReply.ifBlank { "Thinking…" },
                                sourceTag = "GEMINI STREAM"
                            ),
                            onOpenUrl = { _, _ -> },
                            onSpeak = {}
                        )
                    }
                }
            }

            // Quick Command Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(quickPrompts) { item ->
                    AssistChip(
                        onClick = { onSubmitText(item.prompt) },
                        label = {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = HudSurfaceElevated,
                            labelColor = CyanSoft
                        ),
                        border = BorderStroke(1.dp, HudBorder)
                    )
                }
            }

            // Input Bar + Glowing Mic Orb
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field"),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.input_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank()) {
                                onSubmitText(inputText)
                                inputText = ""
                            }
                        }
                    ),
                    trailingIcon = {
                        if (inputText.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    onSubmitText(inputText)
                                    inputText = ""
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("send_message_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = stringResource(R.string.cd_send_button),
                                    tint = ElectricCyan
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = HudBorder,
                        focusedContainerColor = HudSurface,
                        unfocusedContainerColor = HudSurface,
                        focusedTextColor = IceWhite,
                        unfocusedTextColor = IceWhite,
                        focusedPlaceholderColor = SlateCyan,
                        unfocusedPlaceholderColor = SlateCyan
                    )
                )

                val isCommandListening = listeningMode == ListeningMode.COMMAND
                Surface(
                    onClick = onMicTap,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .testTag("mic_action_button"),
                    shape = CircleShape,
                    color = if (isCommandListening) CoralAlert else ElectricCyan
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = if (isCommandListening) {
                                        listOf(CoralAlert, CoralAlert.copy(alpha = 0.7f))
                                    } else {
                                        listOf(ElectricCyan, AzurePulse)
                                    }
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isCommandListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = stringResource(R.string.cd_mic_button),
                            tint = VoidBlack,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessageEntity,
    onOpenUrl: (String, String) -> Unit,
    onSpeak: () -> Unit
) {
    val isUser = message.sender == "USER"
    val bubbleColor = when {
        message.isError -> CoralAlert.copy(alpha = 0.14f)
        isUser -> DeepAzure.copy(alpha = 0.55f)
        else -> HudSurfaceElevated.copy(alpha = 0.92f)
    }
    val borderColor = when {
        message.isError -> CoralAlert.copy(alpha = 0.6f)
        isUser -> AzurePulse.copy(alpha = 0.7f)
        else -> ElectricCyan.copy(alpha = 0.35f)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 520.dp),
            color = bubbleColor,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isUser) "YOU" else "DESI JARVIS · ${message.sourceTag}",
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            message.isError -> CoralAlert
                            isUser -> CyanSoft
                            else -> ElectricCyan
                        },
                        fontWeight = FontWeight.Bold
                    )

                    if (!isUser && !message.isError && message.id > 0L) {
                        IconButton(
                            onClick = onSpeak,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeUp,
                                contentDescription = "Speak reply",
                                tint = SlateCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = IceWhite
                )

                if (!message.actionUrl.isNullOrBlank() && !message.actionLabel.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    AssistChip(
                        onClick = { onOpenUrl(message.actionUrl, message.actionLabel) },
                        label = { Text(message.actionLabel) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = ElectricCyan.copy(alpha = 0.16f),
                            labelColor = ElectricCyan,
                            leadingIconContentColor = ElectricCyan
                        ),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f))
                    )
                }
            }
        }
    }
}
