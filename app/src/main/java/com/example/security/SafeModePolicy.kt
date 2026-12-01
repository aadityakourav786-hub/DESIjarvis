package com.example.security

import java.util.UUID

sealed class PendingDeviceAction(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String,
    val riskLabel: String
) {
    class OpenApp(
        val appName: String,
        val packageName: String
    ) : PendingDeviceAction(
        title = "Open $appName",
        description = "Launch $appName on your device. Desi Jarvis will not access any personal data inside the app.",
        riskLabel = "APP LAUNCH"
    )

    class SetFlashlight(
        val enable: Boolean
    ) : PendingDeviceAction(
        title = if (enable) "Turn ON Flashlight" else "Turn OFF Flashlight",
        description = if (enable) "Activate device rear torch LED." else "Switch off device rear torch LED.",
        riskLabel = "HARDWARE TORCH"
    )

    class AdjustVolume(
        val actionLabel: String,
        val mode: VolumeOperation,
        val targetPercent: Int? = null
    ) : PendingDeviceAction(
        title = actionLabel,
        description = "Adjust media audio volume level using Android AudioManager.",
        riskLabel = "AUDIO CONTROL"
    )

    class OpenExternalUrl(
        val label: String,
        val url: String
    ) : PendingDeviceAction(
        title = label,
        description = "Open external link safely in your browser or supported app.",
        riskLabel = "EXTERNAL LINK"
    )
}

enum class VolumeOperation {
    UP,
    DOWN,
    MUTE,
    UNMUTE,
    SET_PERCENT
}

object SafeModePolicy {
    val blockedKeywords = listOf(
        "root", "su ", "magisk", "bootloader", "flash rom", "wipe data",
        "factory reset", "format storage", "delete all files", "delete photos",
        "steal", "spy", "hidden record", "background surveillance", "keylogger",
        "read contacts", "dump sms", "call logs", "modify system partition"
    )

    fun isProhibitedRequest(input: String): Boolean {
        val lower = input.lowercase()
        return blockedKeywords.any { lower.contains(it) }
    }
}
