package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.remote.NewsHeadline
import com.example.data.remote.WeatherReport
import com.example.security.PendingDeviceAction
import com.example.system.DeviceTelemetry
import com.example.system.InstalledAppInfo
import com.example.ui.components.SafeModeConfirmationCard
import com.example.ui.theme.AmberGuard
import com.example.ui.theme.AzurePulse
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudSurface
import com.example.ui.theme.HudSurfaceElevated
import com.example.ui.theme.IceWhite
import com.example.ui.theme.SlateCyan
import com.example.ui.theme.VoidBlack
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemsControlScreen(
    telemetry: DeviceTelemetry,
    dateTimePair: Pair<String, String>,
    installedApps: List<InstalledAppInfo>,
    weatherReport: WeatherReport?,
    isWeatherLoading: Boolean,
    newsHeadlines: List<NewsHeadline>,
    isNewsLoading: Boolean,
    pendingAction: PendingDeviceAction?,
    onBackToCore: () -> Unit,
    onRefreshTelemetry: () -> Unit,
    onToggleTorch: (Boolean) -> Unit,
    onSetVolume: (Int) -> Unit,
    onOpenSoundSettings: () -> Unit,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onFetchWeather: (String) -> Unit,
    onUseLocationForWeather: () -> Unit,
    onFetchNews: (String?) -> Unit,
    onOpenUrl: (String, String) -> Unit,
    onApproveAction: () -> Unit,
    onDenyAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToCore)

    var cityQuery by rememberSaveable { mutableStateOf("New Delhi") }
    var newsTopic by rememberSaveable { mutableStateOf("") }
    var appFilter by rememberSaveable { mutableStateOf("") }
    var sliderVal by remember(telemetry.mediaVolumePercent) {
        mutableFloatStateOf(telemetry.mediaVolumePercent.toFloat())
    }

    val filteredApps = remember(installedApps, appFilter) {
        if (appFilter.isBlank()) installedApps.take(12)
        else installedApps.filter { it.label.contains(appFilter, ignoreCase = true) }.take(12)
    }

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
            if (pendingAction != null) {
                item {
                    SafeModeConfirmationCard(
                        action = pendingAction,
                        onApprove = onApproveAction,
                        onDeny = onDenyAction
                    )
                }
            }

            // 1. System Telemetry Panel
            item {
                HudPanelCard(title = "SYSTEM TELEMETRY", icon = Icons.Rounded.BatteryChargingFull) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = telemetry.deviceModel,
                                style = MaterialTheme.typography.titleMedium,
                                color = IceWhite
                            )
                            Text(
                                text = telemetry.androidVersion,
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateCyan
                            )
                        }
                        IconButton(
                            onClick = onRefreshTelemetry,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh system telemetry",
                                tint = ElectricCyan
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TelemetryStatBox(
                            label = "BATTERY",
                            value = "${telemetry.batteryPercent}%",
                            sub = "${telemetry.chargingSource} · ${"%.1f".format(telemetry.batteryTempC)}°C",
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryStatBox(
                            label = "NETWORK",
                            value = telemetry.networkType,
                            sub = if (telemetry.isOnline) "Connected" else "Offline Mode",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${dateTimePair.first} · ${dateTimePair.second}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanSoft
                        )
                    }
                }
            }

            // 2. Flashlight & Volume Controls
            item {
                HudPanelCard(title = "DEVICE CONTROLS", icon = Icons.Rounded.FlashlightOn) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Rear Flashlight / Torch",
                                style = MaterialTheme.typography.titleMedium,
                                color = IceWhite
                            )
                            Text(
                                text = if (telemetry.flashlightAvailable) {
                                    if (telemetry.flashlightOn) "Torch is currently ON" else "Torch is OFF"
                                } else {
                                    "Flash hardware unavailable on this device"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateCyan
                            )
                        }
                        Switch(
                            checked = telemetry.flashlightOn,
                            onCheckedChange = { onToggleTorch(it) },
                            enabled = telemetry.flashlightAvailable,
                            modifier = Modifier.testTag("flashlight_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VoidBlack,
                                checkedTrackColor = AmberGuard
                            )
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = HudBorder
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Media Volume: ${sliderVal.roundToInt()}%",
                                style = MaterialTheme.typography.titleMedium,
                                color = IceWhite
                            )
                        }
                        TextButton(onClick = onOpenSoundSettings) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("System Audio")
                        }
                    }

                    Slider(
                        value = sliderVal,
                        onValueChange = { sliderVal = it },
                        onValueChangeFinished = { onSetVolume(sliderVal.roundToInt()) },
                        valueRange = 0f..100f,
                        modifier = Modifier.testTag("volume_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricCyan,
                            activeTrackColor = ElectricCyan,
                            inactiveTrackColor = HudBorder
                        )
                    )
                }
            }

            // 3. Safe Installed App Launcher
            item {
                HudPanelCard(title = "SAFE APP LAUNCHER", icon = Icons.Rounded.Apps) {
                    OutlinedTextField(
                        value = appFilter,
                        onValueChange = { appFilter = it },
                        placeholder = { Text("Filter installed apps…") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_filter_input"),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = HudBorder
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (filteredApps.isEmpty()) {
                        Text(
                            text = "No matching launchable apps found.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateCyan
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filteredApps.forEach { app ->
                                AssistChip(
                                    onClick = { onLaunchApp(app) },
                                    label = {
                                        Text(
                                            text = app.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Launch,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = HudSurfaceElevated,
                                        labelColor = IceWhite,
                                        leadingIconContentColor = ElectricCyan
                                    ),
                                    border = BorderStroke(1.dp, HudBorder)
                                )
                            }
                        }
                    }
                }
            }

            // 4. Live Weather Panel
            item {
                HudPanelCard(title = "LIVE WEATHER", icon = Icons.Rounded.Cloud) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = cityQuery,
                            onValueChange = { cityQuery = it },
                            placeholder = { Text("City (e.g., Jaipur, Mumbai)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("weather_city_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricCyan,
                                unfocusedBorderColor = HudBorder
                            )
                        )
                        Button(
                            onClick = { onFetchWeather(cityQuery) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
                                contentColor = VoidBlack
                            ),
                            modifier = Modifier.testTag("fetch_weather_button")
                        ) {
                            Text("Check")
                        }
                        IconButton(
                            onClick = onUseLocationForWeather,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = "Use coarse location for weather",
                                tint = CyanSoft
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    when {
                        isWeatherLoading -> CircularProgressIndicator(
                            color = ElectricCyan,
                            modifier = Modifier.size(28.dp)
                        )
                        weatherReport != null -> {
                            Text(
                                text = "${weatherReport.cityName} ${weatherReport.country}".trim(),
                                style = MaterialTheme.typography.titleMedium,
                                color = ElectricCyan
                            )
                            Text(
                                text = "${weatherReport.temperatureC}°C · ${weatherReport.conditionText}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = IceWhite
                            )
                            Text(
                                text = "Feels like ${weatherReport.feelsLikeC}°C · Humidity ${weatherReport.humidityPercent}% · Wind ${weatherReport.windSpeedKmh} km/h · Low/High ${weatherReport.minTempC}°/${weatherReport.maxTempC}°",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateCyan
                            )
                        }
                        else -> Text(
                            text = if (telemetry.isOnline) {
                                "Tap 'Check' to fetch live weather."
                            } else {
                                "Connect to internet to view live weather."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateCyan
                        )
                    }
                }
            }

            // 5. Live Current News Feed
            item {
                HudPanelCard(title = "LIVE CURRENT NEWS", icon = Icons.Rounded.Newspaper) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newsTopic,
                            onValueChange = { newsTopic = it },
                            placeholder = { Text("Topic (blank = Top India News)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("news_topic_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricCyan,
                                unfocusedBorderColor = HudBorder
                            )
                        )
                        Button(
                            onClick = { onFetchNews(newsTopic.takeIf { it.isNotBlank() }) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AzurePulse,
                                contentColor = IceWhite
                            ),
                            modifier = Modifier.testTag("fetch_news_button")
                        ) {
                            Text("Load")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    when {
                        isNewsLoading -> CircularProgressIndicator(
                            color = ElectricCyan,
                            modifier = Modifier.size(28.dp)
                        )
                        newsHeadlines.isEmpty() -> Text(
                            text = "Tap 'Load' to retrieve latest news headlines.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateCyan
                        )
                        else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            newsHeadlines.forEach { item ->
                                Surface(
                                    color = HudSurfaceElevated,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, HudBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenUrl("Read News: ${item.source}", item.link) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = IceWhite
                                            )
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = "${item.source} · ${item.publishedAt}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CyanSoft
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = "Open article",
                                            tint = ElectricCyan,
                                            modifier = Modifier.size(18.dp)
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

@Composable
private fun HudPanelCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = HudSurface.copy(alpha = 0.9f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, HudBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun TelemetryStatBox(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = HudSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, HudBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = SlateCyan
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = EmeraldOnline,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = CyanSoft,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
