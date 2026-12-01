package com.example.data.ai

enum class AssistantIntentType {
    CHAT,
    BATTERY_STATUS,
    FLASHLIGHT_ON,
    FLASHLIGHT_OFF,
    OPEN_APP,
    VOLUME_UP,
    VOLUME_DOWN,
    VOLUME_MUTE,
    VOLUME_UNMUTE,
    VOLUME_SET,
    CONNECTIVITY_STATUS,
    DATE_TIME,
    WEATHER,
    NEWS,
    GOOGLE_SEARCH,
    YOUTUBE_SEARCH,
    WIKI_INFO,
    CLEAR_CHAT
}

data class ParsedCommand(
    val intent: AssistantIntentType,
    val target: String = "",
    val numberParam: Int? = null
)
