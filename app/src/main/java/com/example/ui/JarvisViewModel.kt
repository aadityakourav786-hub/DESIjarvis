package com.example.ui

import android.app.Application
import android.media.AudioManager
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AssistantIntentType
import com.example.data.ai.GeminiAssistantRepository
import com.example.data.ai.OfflineCommandProcessor
import com.example.data.ai.ParsedCommand
import com.example.data.local.ActionLogEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.JarvisDatabase
import com.example.data.local.JarvisLocalRepository
import com.example.data.preferences.AssistantLanguage
import com.example.data.preferences.JarvisPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.NewsHeadline
import com.example.data.remote.OnlineServices
import com.example.data.remote.WeatherReport
import com.example.security.PendingDeviceAction
import com.example.security.SafeModePolicy
import com.example.security.VolumeOperation
import com.example.system.DeviceControlManager
import com.example.system.DeviceTelemetry
import com.example.system.InstalledAppInfo
import com.example.system.ListeningMode
import com.example.system.VoiceAssistantManager
import com.example.system.VoiceOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "JarvisViewModel"

enum class CoreAnimationState {
    IDLE,
    WAKE_STANDBY,
    LISTENING,
    THINKING,
    SPEAKING
}

enum class JarvisTab {
    CORE,
    SYSTEMS,
    SECURITY
}

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val localRepo = JarvisLocalRepository(
        JarvisDatabase.getInstance(application).jarvisDao()
    )
    private val prefsRepo = UserPreferencesRepository(application)
    private val onlineServices = OnlineServices()
    private val geminiRepo = GeminiAssistantRepository()
    val deviceControl = DeviceControlManager(application)

    private val _isThinking = MutableStateFlow(false)
    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _pendingAction = MutableStateFlow<PendingDeviceAction?>(null)
    val pendingAction: StateFlow<PendingDeviceAction?> = _pendingAction.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _weatherReport = MutableStateFlow<WeatherReport?>(null)
    val weatherReport: StateFlow<WeatherReport?> = _weatherReport.asStateFlow()

    private val _isWeatherLoading = MutableStateFlow(false)
    val isWeatherLoading: StateFlow<Boolean> = _isWeatherLoading.asStateFlow()

    private val _newsHeadlines = MutableStateFlow<List<NewsHeadline>>(emptyList())
    val newsHeadlines: StateFlow<List<NewsHeadline>> = _newsHeadlines.asStateFlow()

    private val _isNewsLoading = MutableStateFlow(false)
    val isNewsLoading: StateFlow<Boolean> = _isNewsLoading.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _selectedTab = MutableStateFlow(JarvisTab.CORE)
    val selectedTab: StateFlow<JarvisTab> = _selectedTab.asStateFlow()

    val preferences: StateFlow<JarvisPreferences> = prefsRepo.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = JarvisPreferences()
    )

    val messages: StateFlow<List<ChatMessageEntity>> = localRepo.messages.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val actionLogs: StateFlow<List<ActionLogEntity>> = localRepo.actionLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val telemetry: StateFlow<DeviceTelemetry> = deviceControl.telemetry

    val voiceManager = VoiceAssistantManager(
        context = application,
        onCommandRecognized = { text ->
            submitQuery(text)
        },
        onWakeWordTriggered = { trailingCommand ->
            handleWakeWordDetected(trailingCommand)
        },
        onVoiceError = { errorMsg ->
            _statusBanner.value = errorMsg
        }
    )

    val partialTranscript: StateFlow<String> = voiceManager.partialTranscript
    val rmsLevel: StateFlow<Float> = voiceManager.rmsLevel
    val availableVoices: StateFlow<List<VoiceOption>> = voiceManager.availableVoices
    val activeVoiceLabel: StateFlow<String> = voiceManager.activeVoiceLabel
    val listeningMode: StateFlow<ListeningMode> = voiceManager.listeningMode
    val isSpeaking: StateFlow<Boolean> = voiceManager.isSpeaking

    val coreState: StateFlow<CoreAnimationState> = combine(
        voiceManager.listeningMode,
        _isThinking,
        voiceManager.isSpeaking
    ) { listenMode, thinking, speaking ->
        when {
            listenMode == ListeningMode.COMMAND -> CoreAnimationState.LISTENING
            thinking -> CoreAnimationState.THINKING
            speaking -> CoreAnimationState.SPEAKING
            listenMode == ListeningMode.WAKE_WORD -> CoreAnimationState.WAKE_STANDBY
            else -> CoreAnimationState.IDLE
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = CoreAnimationState.IDLE
    )

    init {
        deviceControl.startMonitoring()
        refreshInstalledApps()
        observePreferencesForVoice()
        seedWelcomeIfEmpty()
    }

    private fun observePreferencesForVoice() {
        viewModelScope.launch {
            prefsRepo.preferences.collect { prefs ->
                voiceManager.setLanguageTag(prefs.language.localeTag)
                voiceManager.applyVoiceConfig(
                    preferredVoiceName = prefs.preferredVoiceName,
                    pitch = prefs.speechPitch,
                    rate = prefs.speechRate
                )
                if (!prefs.voiceOutputEnabled) {
                    voiceManager.stopSpeaking()
                }
                if (prefs.wakeWordEnabled && voiceManager.hasRecordAudioPermission()) {
                    voiceManager.setWakeWordEnabled(true, prefs.language.localeTag)
                } else {
                    voiceManager.setWakeWordEnabled(false, prefs.language.localeTag)
                }
            }
        }
    }

    private fun seedWelcomeIfEmpty() {
        viewModelScope.launch {
            val existing = localRepo.getRecentMessages(1)
            if (existing.isEmpty()) {
                localRepo.addMessage(
                    ChatMessageEntity(
                        sender = "JARVIS",
                        text = "Radhe Radhe Bhai! Main DESI JARVIS hoon — aapka futuristic AI assistant. " +
                            "Safe Mode active hai. Aap Hindi, Hinglish ya English mein pooch sakte hain, " +
                            "ya 'Hello Radhe Radhe Bhai' bolkar mujhe activate kar sakte hain.",
                        sourceTag = "SYSTEM CORE"
                    )
                )
            }
        }
    }

    fun selectTab(tab: JarvisTab) {
        _selectedTab.value = tab
        if (tab == JarvisTab.SYSTEMS) {
            deviceControl.refreshAllTelemetry()
            if (_weatherReport.value == null && telemetry.value.isOnline) {
                loadWeatherPanel("New Delhi")
            }
            if (_newsHeadlines.value.isEmpty() && telemetry.value.isOnline) {
                loadNewsPanel(null)
            }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _installedApps.value = deviceControl.getLaunchableApps()
        }
    }

    fun onMicButtonTapped(hasPermission: Boolean, requestPermission: () -> Unit) {
        _statusBanner.value = null
        if (!hasPermission) {
            requestPermission()
            return
        }
        if (voiceManager.listeningMode.value == ListeningMode.COMMAND) {
            voiceManager.stopListening()
        } else {
            voiceManager.startCommandListening(preferences.value.language.localeTag)
        }
    }

    fun toggleWakeWord(enabled: Boolean, hasPermission: Boolean, requestPermission: () -> Unit) {
        if (enabled && !hasPermission) {
            requestPermission()
            return
        }
        viewModelScope.launch {
            prefsRepo.setWakeWord(enabled)
            localRepo.logAction(
                actionTitle = if (enabled) "Enable Wake Word ('Hello Radhe Radhe Bhai')" else "Disable Wake Word",
                category = "VOICE",
                status = "EXECUTED"
            )
        }
    }

    private fun handleWakeWordDetected(trailingCommand: String) {
        viewModelScope.launch {
            if (trailingCommand.isNotBlank()) {
                submitQuery(trailingCommand)
            } else {
                val lang = preferences.value.language
                val greeting = when (lang) {
                    AssistantLanguage.HINDI -> "जी भाई, बोलिए!"
                    AssistantLanguage.ENGLISH -> "Yes, I am listening!"
                    AssistantLanguage.HINGLISH -> "Ji bhai, boliye!"
                }
                if (preferences.value.voiceOutputEnabled) {
                    voiceManager.speak(greeting)
                    delay(1200L)
                }
                voiceManager.startCommandListening(lang.localeTag)
            }
        }
    }

    fun toggleVoiceOutput() {
        viewModelScope.launch {
            val next = !preferences.value.voiceOutputEnabled
            prefsRepo.setVoiceOutput(next)
            if (!next) {
                voiceManager.stopSpeaking()
            }
        }
    }

    fun setSafeMode(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setSafeMode(enabled)
            localRepo.logAction(
                actionTitle = if (enabled) "Safe Mode Enabled" else "Safe Mode Disabled",
                category = "SECURITY",
                status = "EXECUTED"
            )
        }
    }

    fun setRequireConfirmation(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setRequireConfirmation(enabled)
        }
    }

    fun setLanguage(language: AssistantLanguage) {
        viewModelScope.launch {
            prefsRepo.setLanguage(language)
        }
    }

    fun setPreferredVoice(voiceName: String) {
        viewModelScope.launch {
            prefsRepo.setPreferredVoice(voiceName)
            voiceManager.applyVoiceConfig(
                voiceName,
                preferences.value.speechPitch,
                preferences.value.speechRate
            )
            if (preferences.value.voiceOutputEnabled) {
                voiceManager.speak("Radhe Radhe Bhai! Main Desi Jarvis bol raha hoon.")
            }
        }
    }

    fun setSpeechPitch(pitch: Float) {
        viewModelScope.launch { prefsRepo.setSpeechPitch(pitch) }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { prefsRepo.setSpeechRate(rate) }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            localRepo.clearMessages()
            localRepo.addMessage(
                ChatMessageEntity(
                    sender = "JARVIS",
                    text = "Conversation history cleared. Naya session shuru hai, boliye bhai!",
                    sourceTag = "SYSTEM CORE"
                )
            )
        }
    }

    fun clearActionLogs() {
        viewModelScope.launch { localRepo.clearLogs() }
    }

    fun requestFlashlightToggle(targetState: Boolean) {
        val prefs = preferences.value
        if (prefs.safeModeEnabled && prefs.requireConfirmationForActions) {
            _pendingAction.value = PendingDeviceAction.SetFlashlight(targetState)
        } else {
            executeFlashlight(targetState)
        }
    }

    fun requestOpenApp(app: InstalledAppInfo) {
        val prefs = preferences.value
        if (prefs.safeModeEnabled && prefs.requireConfirmationForActions) {
            _pendingAction.value = PendingDeviceAction.OpenApp(app.label, app.packageName)
        } else {
            executeOpenApp(app.label, app.packageName)
        }
    }

    fun requestVolumeSet(percent: Int) {
        val prefs = preferences.value
        if (prefs.safeModeEnabled && prefs.requireConfirmationForActions) {
            _pendingAction.value = PendingDeviceAction.AdjustVolume(
                actionLabel = "Set Media Volume to $percent%",
                mode = VolumeOperation.SET_PERCENT,
                targetPercent = percent
            )
        } else {
            executeVolume(VolumeOperation.SET_PERCENT, percent)
        }
    }

    fun requestOpenUrl(label: String, url: String) {
        val prefs = preferences.value
        if (prefs.safeModeEnabled && prefs.requireConfirmationForActions) {
            _pendingAction.value = PendingDeviceAction.OpenExternalUrl(label, url)
        } else {
            executeOpenUrl(label, url)
        }
    }

    fun approvePendingAction() {
        val action = _pendingAction.value ?: return
        _pendingAction.value = null
        viewModelScope.launch {
            localRepo.logAction(action.title, action.riskLabel, "CONFIRMED")
            when (action) {
                is PendingDeviceAction.OpenApp -> executeOpenApp(action.appName, action.packageName)
                is PendingDeviceAction.SetFlashlight -> executeFlashlight(action.enable)
                is PendingDeviceAction.AdjustVolume -> executeVolume(action.mode, action.targetPercent)
                is PendingDeviceAction.OpenExternalUrl -> executeOpenUrl(action.label, action.url)
            }
        }
    }

    fun denyPendingAction() {
        val action = _pendingAction.value ?: return
        _pendingAction.value = null
        viewModelScope.launch {
            localRepo.logAction(action.title, action.riskLabel, "CANCELLED")
            val msg = "Action '${action.title}' cancelled by user."
            postJarvisMessage(msg, sourceTag = "SAFE GUARD")
        }
    }

    private fun executeFlashlight(enable: Boolean) {
        val result = deviceControl.setFlashlight(enable)
        viewModelScope.launch {
            if (result.isSuccess) {
                val msg = if (enable) "Flashlight ON kar di hai bhai." else "Flashlight OFF kar di hai."
                localRepo.logAction(if (enable) "Flashlight ON" else "Flashlight OFF", "HARDWARE", "EXECUTED")
                postJarvisMessage(msg, sourceTag = "DEVICE")
            } else {
                val err = result.exceptionOrNull()?.localizedMessage ?: "Flashlight unavailable."
                localRepo.logAction("Flashlight Toggle", "HARDWARE", "BLOCKED")
                postJarvisMessage(err, sourceTag = "DEVICE", isError = true)
            }
        }
    }

    private fun executeOpenApp(appName: String, packageName: String) {
        val launched = deviceControl.launchApp(packageName)
        viewModelScope.launch {
            if (launched) {
                localRepo.logAction("Open $appName", "APP LAUNCH", "EXECUTED")
                postJarvisMessage("$appName open kar raha hoon.", sourceTag = "DEVICE")
            } else {
                postJarvisMessage("$appName launch nahi ho paya.", sourceTag = "DEVICE", isError = true)
            }
        }
    }

    private fun executeVolume(op: VolumeOperation, percent: Int?) {
        val newVol = when (op) {
            VolumeOperation.UP -> deviceControl.adjustMediaVolume(AudioManager.ADJUST_RAISE)
            VolumeOperation.DOWN -> deviceControl.adjustMediaVolume(AudioManager.ADJUST_LOWER)
            VolumeOperation.MUTE -> deviceControl.setMediaVolumePercent(0)
            VolumeOperation.UNMUTE -> deviceControl.setMediaVolumePercent(65)
            VolumeOperation.SET_PERCENT -> deviceControl.setMediaVolumePercent(percent ?: 50)
        }
        viewModelScope.launch {
            localRepo.logAction("Media Volume -> $newVol%", "AUDIO", "EXECUTED")
            postJarvisMessage("Media volume ab $newVol% par set hai.", sourceTag = "DEVICE")
        }
    }

    private fun executeOpenUrl(label: String, url: String) {
        val ok = deviceControl.openUrl(url)
        viewModelScope.launch {
            if (ok) {
                localRepo.logAction(label, "WEB INTENT", "EXECUTED")
                postJarvisMessage("$label browser mein open kar raha hoon.", sourceTag = "LIVE WEB")
            } else {
                postJarvisMessage("External link open karne ke liye koi browser app nahi mila.", sourceTag = "LIVE WEB", isError = true)
            }
        }
    }

    fun loadWeatherPanel(cityInput: String) {
        viewModelScope.launch {
            _isWeatherLoading.value = true
            val loc = if (cityInput.isBlank()) deviceControl.getCoarseLocationOrNull() else null
            val result = if (loc != null) {
                onlineServices.fetchWeatherByCoords(loc.latitude, loc.longitude, "Your Location")
            } else {
                onlineServices.fetchWeatherByCity(cityInput.ifBlank { "New Delhi" })
            }
            _isWeatherLoading.value = false
            result.onSuccess { _weatherReport.value = it }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Weather fetch failed." }
        }
    }

    fun loadNewsPanel(topic: String?) {
        viewModelScope.launch {
            _isNewsLoading.value = true
            val isHindi = preferences.value.language == AssistantLanguage.HINDI
            val result = onlineServices.fetchNews(topic, isHindi)
            _isNewsLoading.value = false
            result.onSuccess { _newsHeadlines.value = it }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "News fetch failed." }
        }
    }

    fun submitQuery(rawInput: String) {
        val text = rawInput.trim()
        if (text.isBlank()) return

        viewModelScope.launch {
            _statusBanner.value = null
            localRepo.addMessage(ChatMessageEntity(sender = "USER", text = text, sourceTag = "YOU"))

            // 1. Security policy gate
            if (SafeModePolicy.isProhibitedRequest(text)) {
                localRepo.logAction("Blocked unsafe request: $text", "SAFE GUARD", "BLOCKED")
                postJarvisMessage(
                    "Security Alert: Safe Mode is active. Desi Jarvis root access, OS modification, " +
                        "hidden surveillance, ya personal files/contacts/photos ko bina permission access nahi karta.",
                    sourceTag = "SAFE GUARD",
                    isError = true
                )
                return@launch
            }

            deviceControl.refreshNetworkState()
            val online = telemetry.value.isOnline
            val prefs = preferences.value

            // 2. Fast deterministic local command match
            val localMatch = OfflineCommandProcessor.detectClearLocalOrActionIntent(text)
            if (localMatch != null) {
                handleParsedCommand(localMatch, text, online, prefs)
                return@launch
            }

            // 3. Offline fallback if network is unavailable
            if (!online) {
                val offlineReply = OfflineCommandProcessor.buildOfflineFallbackReply(text, prefs.language)
                postJarvisMessage(offlineReply, sourceTag = "OFFLINE CORE")
                return@launch
            }

            // 4. Online Gemini smart routing + streaming chat
            _isThinking.value = true
            try {
                val classified = geminiRepo.classifyIntent(text)
                handleParsedCommand(classified, text, online = true, prefs = prefs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Query processing failed", e)
                postJarvisMessage(
                    e.localizedMessage ?: "Something went wrong while processing your request.",
                    sourceTag = "AI ERROR",
                    isError = true
                )
            } finally {
                _isThinking.value = false
                _streamingReply.value = null
            }
        }
    }

    private suspend fun handleParsedCommand(
        cmd: ParsedCommand,
        originalText: String,
        online: Boolean,
        prefs: JarvisPreferences
    ) {
        val gateWithConfirm = prefs.safeModeEnabled && prefs.requireConfirmationForActions

        when (cmd.intent) {
            AssistantIntentType.BATTERY_STATUS -> {
                deviceControl.refreshAllTelemetry()
                val t = telemetry.value
                val msg = "Battery abhi ${t.batteryPercent}% hai (${t.chargingSource}, Temp ${"%.1f".format(t.batteryTempC)}°C)."
                postJarvisMessage(msg, sourceTag = "DEVICE")
            }

            AssistantIntentType.DATE_TIME -> {
                val (time, date) = deviceControl.formattedDateTime()
                val msg = "Abhi samay hai $time, aur aaj ki date hai $date."
                postJarvisMessage(msg, sourceTag = "DEVICE")
            }

            AssistantIntentType.CONNECTIVITY_STATUS -> {
                deviceControl.refreshNetworkState()
                val t = telemetry.value
                val msg = if (t.isOnline) {
                    "Internet connected hai via ${t.networkType}."
                } else {
                    "Abhi device Offline hai. Offline Core features active hain."
                }
                postJarvisMessage(msg, sourceTag = "DEVICE")
            }

            AssistantIntentType.FLASHLIGHT_ON -> requestFlashlightToggle(true)
            AssistantIntentType.FLASHLIGHT_OFF -> requestFlashlightToggle(false)

            AssistantIntentType.VOLUME_UP -> {
                if (gateWithConfirm) {
                    _pendingAction.value = PendingDeviceAction.AdjustVolume(
                        "Increase Media Volume",
                        VolumeOperation.UP
                    )
                    postJarvisMessage("Volume badhane ke liye neeche confirmation approve karein.", sourceTag = "SAFE GUARD")
                } else {
                    executeVolume(VolumeOperation.UP, null)
                }
            }

            AssistantIntentType.VOLUME_DOWN -> {
                if (gateWithConfirm) {
                    _pendingAction.value = PendingDeviceAction.AdjustVolume(
                        "Decrease Media Volume",
                        VolumeOperation.DOWN
                    )
                    postJarvisMessage("Volume kam karne ke liye neeche confirmation approve karein.", sourceTag = "SAFE GUARD")
                } else {
                    executeVolume(VolumeOperation.DOWN, null)
                }
            }

            AssistantIntentType.VOLUME_MUTE -> {
                if (gateWithConfirm) {
                    _pendingAction.value = PendingDeviceAction.AdjustVolume(
                        "Mute Media Volume (0%)",
                        VolumeOperation.MUTE
                    )
                    postJarvisMessage("Media volume mute karne ke liye confirm karein.", sourceTag = "SAFE GUARD")
                } else {
                    executeVolume(VolumeOperation.MUTE, 0)
                }
            }

            AssistantIntentType.VOLUME_UNMUTE -> {
                if (gateWithConfirm) {
                    _pendingAction.value = PendingDeviceAction.AdjustVolume(
                        "Unmute Media Volume (65%)",
                        VolumeOperation.UNMUTE
                    )
                    postJarvisMessage("Media volume unmute karne ke liye confirm karein.", sourceTag = "SAFE GUARD")
                } else {
                    executeVolume(VolumeOperation.UNMUTE, 65)
                }
            }

            AssistantIntentType.VOLUME_SET -> {
                val level = (cmd.numberParam ?: 50).coerceIn(0, 100)
                if (gateWithConfirm) {
                    _pendingAction.value = PendingDeviceAction.AdjustVolume(
                        "Set Media Volume to $level%",
                        VolumeOperation.SET_PERCENT,
                        level
                    )
                    postJarvisMessage("Media volume $level% set karne ke liye confirm karein.", sourceTag = "SAFE GUARD")
                } else {
                    executeVolume(VolumeOperation.SET_PERCENT, level)
                }
            }

            AssistantIntentType.OPEN_APP -> {
                val appQuery = cmd.target.ifBlank { originalText }
                val match = deviceControl.findMatchingApp(appQuery)
                if (match == null) {
                    postJarvisMessage(
                        "'$appQuery' naam ka koi launchable app installed nahi mila.",
                        sourceTag = "DEVICE",
                        isError = true
                    )
                } else if (gateWithConfirm) {
                    _pendingAction.value = PendingDeviceAction.OpenApp(match.label, match.packageName)
                    postJarvisMessage(
                        "${match.label} open karne ke liye Safe Mode confirmation approve karein.",
                        sourceTag = "SAFE GUARD"
                    )
                } else {
                    executeOpenApp(match.label, match.packageName)
                }
            }

            AssistantIntentType.YOUTUBE_SEARCH -> {
                val q = cmd.target.ifBlank { originalText }
                val url = deviceControl.youtubeSearchUrl(q)
                if (gateWithConfirm) {
                    _pendingAction.value = PendingDeviceAction.OpenExternalUrl("YouTube Search: $q", url)
                }
                postJarvisMessage(
                    "YouTube par '$q' search ready hai.",
                    sourceTag = "LIVE WEB",
                    actionUrl = url,
                    actionLabel = "Open YouTube Search"
                )
            }

            AssistantIntentType.GOOGLE_SEARCH -> {
                val q = cmd.target.ifBlank { originalText }
                val url = deviceControl.googleSearchUrl(q)
                if (online) {
                    _isThinking.value = true
                    val aiSummary = geminiRepo.summarizeContext(
                        "User wants information for Google search query: '$q'. Provide a crisp, accurate answer in ${prefs.language.label}.",
                        prefs.language
                    )
                    _isThinking.value = false
                    val reply = aiSummary.getOrElse {
                        "Google par '$q' search karne ke liye neeche link par tap karein."
                    }
                    postJarvisMessage(
                        reply,
                        sourceTag = "LIVE WEB",
                        actionUrl = url,
                        actionLabel = "Search on Google"
                    )
                } else {
                    postJarvisMessage(
                        "Device offline hai. Online hone par Google Search '$q' open kar sakte hain.",
                        sourceTag = "OFFLINE CORE",
                        actionUrl = url,
                        actionLabel = "Open Google"
                    )
                }
            }

            AssistantIntentType.WEATHER -> {
                if (!online) {
                    postJarvisMessage("Weather update ke liye internet connection chahiye.", sourceTag = "OFFLINE CORE", isError = true)
                    return
                }
                _isThinking.value = true
                val city = cmd.target.trim()
                val reportRes = if (city.isBlank()) {
                    val loc = deviceControl.getCoarseLocationOrNull()
                    if (loc != null) {
                        onlineServices.fetchWeatherByCoords(loc.latitude, loc.longitude, "Your Location")
                    } else {
                        onlineServices.fetchWeatherByCity("New Delhi")
                    }
                } else {
                    onlineServices.fetchWeatherByCity(city)
                }

                reportRes.onSuccess { report ->
                    _weatherReport.value = report
                    val summaryRes = geminiRepo.summarizeContext(
                        "Summarize this live weather data naturally in ${prefs.language.label} (2-3 sentences): " +
                            "City: ${report.cityName} ${report.country}, Temp: ${report.temperatureC}°C (feels like ${report.feelsLikeC}°C), " +
                            "Condition: ${report.conditionText}, Humidity: ${report.humidityPercent}%, Wind: ${report.windSpeedKmh} km/h, " +
                            "Today High/Low: ${report.maxTempC}°C / ${report.minTempC}°C.",
                        prefs.language
                    )
                    val reply = summaryRes.getOrElse {
                        "${report.cityName}: ${report.temperatureC}°C, ${report.conditionText}. " +
                            "Humidity ${report.humidityPercent}%, Wind ${report.windSpeedKmh} km/h."
                    }
                    postJarvisMessage(reply, sourceTag = "LIVE WEATHER")
                }.onFailure { err ->
                    postJarvisMessage(
                        err.localizedMessage ?: "Weather data fetch nahi ho paya.",
                        sourceTag = "LIVE WEATHER",
                        isError = true
                    )
                }
                _isThinking.value = false
            }

            AssistantIntentType.NEWS -> {
                if (!online) {
                    postJarvisMessage("Live news ke liye internet connection chahiye.", sourceTag = "OFFLINE CORE", isError = true)
                    return
                }
                _isThinking.value = true
                val topic = cmd.target.takeIf { it.isNotBlank() }
                val isHindi = prefs.language == AssistantLanguage.HINDI
                val newsRes = onlineServices.fetchNews(topic, isHindi)
                newsRes.onSuccess { headlines ->
                    _newsHeadlines.value = headlines
                    val bullets = headlines.take(4).joinToString("\n") { "• ${it.title} (${it.source})" }
                    val summaryRes = geminiRepo.summarizeContext(
                        "Present these real latest news headlines concisely in ${prefs.language.label}:\n$bullets",
                        prefs.language
                    )
                    val reply = summaryRes.getOrElse { "Latest Headlines:\n$bullets" }
                    postJarvisMessage(
                        reply,
                        sourceTag = "LIVE NEWS",
                        actionUrl = headlines.firstOrNull()?.link,
                        actionLabel = "Read Top Story"
                    )
                }.onFailure { err ->
                    postJarvisMessage(
                        err.localizedMessage ?: "News fetch karne mein error aaya.",
                        sourceTag = "LIVE NEWS",
                        isError = true
                    )
                }
                _isThinking.value = false
            }

            AssistantIntentType.WIKI_INFO -> {
                if (!online) {
                    postJarvisMessage("Online encyclopedia lookup ke liye internet chahiye.", sourceTag = "OFFLINE CORE", isError = true)
                    return
                }
                _isThinking.value = true
                val query = cmd.target.ifBlank { originalText }
                val wikiRes = onlineServices.fetchWikipediaSummary(
                    query,
                    preferHindi = prefs.language == AssistantLanguage.HINDI
                )
                if (wikiRes.isSuccess) {
                    val wiki = wikiRes.getOrThrow()
                    val summaryRes = geminiRepo.summarizeContext(
                        "Explain this verified information in ${prefs.language.label} clearly in 3-4 sentences:\n" +
                            "Topic: ${wiki.title}\nFacts: ${wiki.extract}",
                        prefs.language
                    )
                    val reply = summaryRes.getOrElse { "${wiki.title}: ${wiki.extract}" }
                    postJarvisMessage(
                        reply,
                        sourceTag = "LIVE WIKI",
                        actionUrl = wiki.url,
                        actionLabel = "Open Wikipedia"
                    )
                } else {
                    // Fallback to general Gemini answer if Wikipedia article title didn't match directly
                    streamGeminiChat(originalText, prefs.language)
                }
                _isThinking.value = false
            }

            AssistantIntentType.CLEAR_CHAT -> clearChatHistory()

            AssistantIntentType.CHAT -> {
                if (!online) {
                    postJarvisMessage(
                        OfflineCommandProcessor.buildOfflineFallbackReply(originalText, prefs.language),
                        sourceTag = "OFFLINE CORE"
                    )
                } else {
                    streamGeminiChat(originalText, prefs.language)
                }
            }
        }
    }

    private suspend fun streamGeminiChat(userMessage: String, language: AssistantLanguage) {
        _isThinking.value = true
        _streamingReply.value = ""
        val history = localRepo.getRecentMessages(14).dropLast(1)
        val result = geminiRepo.streamChatResponse(
            userMessage = userMessage,
            recentHistory = history,
            language = language,
            onChunk = { partial ->
                _streamingReply.value = partial
            }
        )
        _streamingReply.value = null
        _isThinking.value = false

        result.onSuccess { reply ->
            postJarvisMessage(reply, sourceTag = "GEMINI AI")
        }.onFailure { err ->
            Log.e(TAG, "Gemini stream failed", err)
            postJarvisMessage(
                "Gemini AI error: ${err.localizedMessage ?: "Unable to connect to Firebase AI Logic."}",
                sourceTag = "AI ERROR",
                isError = true
            )
        }
    }

    private suspend fun postJarvisMessage(
        text: String,
        sourceTag: String,
        actionUrl: String? = null,
        actionLabel: String? = null,
        isError: Boolean = false
    ) {
        localRepo.addMessage(
            ChatMessageEntity(
                sender = "JARVIS",
                text = text,
                sourceTag = sourceTag,
                actionUrl = actionUrl,
                actionLabel = actionLabel,
                isError = isError
            )
        )
        if (preferences.value.voiceOutputEnabled && !isError) {
            voiceManager.speak(text)
        }
    }

    fun speakMessage(text: String) {
        voiceManager.speak(text)
    }

    override fun onCleared() {
        super.onCleared()
        deviceControl.stopMonitoring()
        voiceManager.release()
    }
}
