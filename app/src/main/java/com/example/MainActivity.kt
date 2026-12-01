package com.example

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.security.configureAppCheck
import com.example.ui.JarvisTab
import com.example.ui.JarvisViewModel
import com.example.ui.screens.CoreAssistantScreen
import com.example.ui.screens.SecurityVoiceScreen
import com.example.ui.screens.SystemsControlScreen
import com.example.ui.theme.DeepSpaceNavy
import com.example.ui.theme.DesiJarvisTheme
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HudSurface
import com.example.ui.theme.HudSurfaceElevated
import com.example.ui.theme.SlateCyan
import com.example.ui.theme.VoidBlack

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            DesiJarvisTheme {
                DesiJarvisApp()
            }
        }
    }
}

private data class NavTabMeta(
    val tab: JarvisTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navTabs = listOf(
    NavTabMeta(
        tab = JarvisTab.CORE,
        labelRes = R.string.tab_core,
        selectedIcon = Icons.Rounded.GraphicEq,
        unselectedIcon = Icons.Outlined.GraphicEq,
        testTag = "nav_tab_core"
    ),
    NavTabMeta(
        tab = JarvisTab.SYSTEMS,
        labelRes = R.string.tab_controls,
        selectedIcon = Icons.Rounded.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_tab_systems"
    ),
    NavTabMeta(
        tab = JarvisTab.SECURITY,
        labelRes = R.string.tab_security,
        selectedIcon = Icons.Rounded.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        testTag = "nav_tab_security"
    )
)

@Composable
fun DesiJarvisApp(
    viewModel: JarvisViewModel = viewModel()
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val coreState by viewModel.coreState.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.rmsLevel.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val listeningMode by viewModel.listeningMode.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val pendingAction by viewModel.pendingAction.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val weatherReport by viewModel.weatherReport.collectAsStateWithLifecycle()
    val isWeatherLoading by viewModel.isWeatherLoading.collectAsStateWithLifecycle()
    val newsHeadlines by viewModel.newsHeadlines.collectAsStateWithLifecycle()
    val isNewsLoading by viewModel.isNewsLoading.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val availableVoices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val activeVoiceLabel by viewModel.activeVoiceLabel.collectAsStateWithLifecycle()
    val actionLogs by viewModel.actionLogs.collectAsStateWithLifecycle()

    var pendingWakeWordAfterGrant by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (pendingWakeWordAfterGrant) {
                pendingWakeWordAfterGrant = false
                viewModel.toggleWakeWord(true, hasPermission = true, requestPermission = {})
            } else {
                viewModel.onMicButtonTapped(hasPermission = true, requestPermission = {})
            }
        } else {
            pendingWakeWordAfterGrant = false
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.loadWeatherPanel("")
        } else {
            viewModel.loadWeatherPanel("New Delhi")
        }
    }

    val backgroundBrush = remember {
        Brush.verticalGradient(
            colors = listOf(VoidBlack, DeepSpaceNavy, VoidBlack)
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = HudSurface.copy(alpha = 0.96f),
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        navTabs.forEach { item ->
                            val selected = selectedTab == item.tab
                            val label = stringResource(item.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                modifier = Modifier.testTag(item.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = HudSurfaceElevated,
                                    unselectedIconColor = SlateCyan,
                                    unselectedTextColor = SlateCyan
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = HudSurface.copy(alpha = 0.96f)
                    ) {
                        navTabs.forEach { item ->
                            val selected = selectedTab == item.tab
                            val label = stringResource(item.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                modifier = Modifier.testTag(item.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = HudSurfaceElevated,
                                    unselectedIconColor = SlateCyan,
                                    unselectedTextColor = SlateCyan
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        JarvisTab.CORE -> CoreAssistantScreen(
                            coreState = coreState,
                            rmsLevel = rmsLevel,
                            partialTranscript = partialTranscript,
                            listeningMode = listeningMode,
                            telemetry = telemetry,
                            preferences = preferences,
                            messages = messages,
                            streamingReply = streamingReply,
                            pendingAction = pendingAction,
                            statusBanner = statusBanner,
                            onDismissBanner = viewModel::clearBanner,
                            onMicTap = {
                                viewModel.onMicButtonTapped(
                                    hasPermission = viewModel.voiceManager.hasRecordAudioPermission(),
                                    requestPermission = {
                                        pendingWakeWordAfterGrant = false
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                )
                            },
                            onToggleWakeWord = { enable ->
                                viewModel.toggleWakeWord(
                                    enabled = enable,
                                    hasPermission = viewModel.voiceManager.hasRecordAudioPermission(),
                                    requestPermission = {
                                        pendingWakeWordAfterGrant = true
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                )
                            },
                            onToggleVoice = viewModel::toggleVoiceOutput,
                            onToggleTorch = { viewModel.requestFlashlightToggle(!telemetry.flashlightOn) },
                            onSubmitText = viewModel::submitQuery,
                            onApproveAction = viewModel::approvePendingAction,
                            onDenyAction = viewModel::denyPendingAction,
                            onOpenActionUrl = viewModel::requestOpenUrl,
                            onSpeakMessage = viewModel::speakMessage,
                            onClearChat = viewModel::clearChatHistory
                        )

                        JarvisTab.SYSTEMS -> SystemsControlScreen(
                            telemetry = telemetry,
                            dateTimePair = viewModel.deviceControl.formattedDateTime(),
                            installedApps = installedApps,
                            weatherReport = weatherReport,
                            isWeatherLoading = isWeatherLoading,
                            newsHeadlines = newsHeadlines,
                            isNewsLoading = isNewsLoading,
                            pendingAction = pendingAction,
                            onBackToCore = { viewModel.selectTab(JarvisTab.CORE) },
                            onRefreshTelemetry = {
                                viewModel.deviceControl.refreshAllTelemetry()
                                viewModel.refreshInstalledApps()
                            },
                            onToggleTorch = viewModel::requestFlashlightToggle,
                            onSetVolume = viewModel::requestVolumeSet,
                            onOpenSoundSettings = { viewModel.deviceControl.openSoundSettings() },
                            onLaunchApp = viewModel::requestOpenApp,
                            onFetchWeather = viewModel::loadWeatherPanel,
                            onUseLocationForWeather = {
                                if (viewModel.deviceControl.hasCoarseLocationPermission()) {
                                    viewModel.loadWeatherPanel("")
                                } else {
                                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            },
                            onFetchNews = viewModel::loadNewsPanel,
                            onOpenUrl = viewModel::requestOpenUrl,
                            onApproveAction = viewModel::approvePendingAction,
                            onDenyAction = viewModel::denyPendingAction
                        )

                        JarvisTab.SECURITY -> SecurityVoiceScreen(
                            preferences = preferences,
                            availableVoices = availableVoices,
                            activeVoiceLabel = activeVoiceLabel,
                            actionLogs = actionLogs,
                            onBackToCore = { viewModel.selectTab(JarvisTab.CORE) },
                            onSetSafeMode = viewModel::setSafeMode,
                            onSetRequireConfirmation = viewModel::setRequireConfirmation,
                            onSetVoiceOutput = { enabled ->
                                if (enabled != preferences.voiceOutputEnabled) {
                                    viewModel.toggleVoiceOutput()
                                }
                            },
                            onSetWakeWord = { enable ->
                                viewModel.toggleWakeWord(
                                    enabled = enable,
                                    hasPermission = viewModel.voiceManager.hasRecordAudioPermission(),
                                    requestPermission = {
                                        pendingWakeWordAfterGrant = true
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                )
                            },
                            onSetLanguage = viewModel::setLanguage,
                            onSelectVoice = viewModel::setPreferredVoice,
                            onSetPitch = viewModel::setSpeechPitch,
                            onSetRate = viewModel::setSpeechRate,
                            onTestVoice = {
                                viewModel.speakMessage("Radhe Radhe Bhai! Main Desi Jarvis hoon, aapka personal AI assistant.")
                            },
                            onClearLogs = viewModel::clearActionLogs
                        )
                    }
                }
            }
        }
    }
}
