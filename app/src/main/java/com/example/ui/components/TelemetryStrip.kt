package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.DeviceTelemetry
import com.example.ui.theme.AmberGuard
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudSurface
import com.example.ui.theme.SlateCyan

@Composable
fun TelemetryHeaderStrip(
    telemetry: DeviceTelemetry,
    safeModeEnabled: Boolean,
    voiceEnabled: Boolean,
    onToggleVoice: () -> Unit,
    onToggleTorch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = HudSurface.copy(alpha = 0.92f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, HudBorder.copy(alpha = 0.8f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "DESI JARVIS",
                        style = MaterialTheme.typography.titleLarge,
                        color = ElectricCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (telemetry.isOnline) EmeraldOnline else AmberGuard)
                        )
                        Text(
                            text = if (telemetry.isOnline) {
                                "${stringResource(R.string.status_online)} · ${telemetry.networkType}"
                            } else {
                                stringResource(R.string.status_offline)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (telemetry.isOnline) EmeraldOnline else AmberGuard
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (telemetry.flashlightAvailable) {
                        IconButton(
                            onClick = onToggleTorch,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (telemetry.flashlightOn) {
                                    Icons.Rounded.FlashlightOn
                                } else {
                                    Icons.Rounded.FlashlightOff
                                },
                                contentDescription = "Toggle flashlight",
                                tint = if (telemetry.flashlightOn) AmberGuard else SlateCyan
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleVoice,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (voiceEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                            contentDescription = stringResource(R.string.cd_voice_toggle),
                            tint = if (voiceEnabled) ElectricCyan else CoralAlert
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    icon = {
                        Icon(
                            imageVector = if (telemetry.isCharging) {
                                Icons.Rounded.BatteryChargingFull
                            } else {
                                Icons.Rounded.BatteryStd
                            },
                            contentDescription = null,
                            tint = if (telemetry.batteryPercent > 20) ElectricCyan else CoralAlert,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    text = "${telemetry.batteryPercent}%",
                    tint = if (telemetry.batteryPercent > 20) ElectricCyan else CoralAlert
                )

                StatusPill(
                    icon = {
                        Icon(
                            imageVector = if (telemetry.isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = if (telemetry.isOnline) EmeraldOnline else AmberGuard,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    text = telemetry.networkType.uppercase(),
                    tint = if (telemetry.isOnline) EmeraldOnline else AmberGuard
                )

                StatusPill(
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (safeModeEnabled) EmeraldOnline else AmberGuard,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    text = if (safeModeEnabled) "SAFE" else "CUSTOM",
                    tint = if (safeModeEnabled) EmeraldOnline else AmberGuard
                )
            }
        }
    }
}

@Composable
private fun StatusPill(
    icon: @Composable () -> Unit,
    text: String,
    tint: Color
) {
    Surface(
        color = tint.copy(alpha = 0.12f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
