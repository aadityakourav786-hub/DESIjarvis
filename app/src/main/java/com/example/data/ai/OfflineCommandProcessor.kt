package com.example.data.ai

import com.example.data.preferences.AssistantLanguage

object OfflineCommandProcessor {

    /**
     * Fast deterministic parser for clear device controls, search shortcuts, and offline commands
     * in Hindi, Hinglish, and English. Returns null if the utterance should go to Gemini AI.
     */
    fun detectClearLocalOrActionIntent(input: String): ParsedCommand? {
        val raw = input.trim()
        val lower = raw.lowercase()

        // Flashlight
        if (lower.contains("flashlight") || lower.contains("torch") || lower.contains("फ्लैशलाइट") || lower.contains("टॉर्च")) {
            return if (lower.contains("off") || lower.contains("band") || lower.contains("बंद") || lower.contains("disable")) {
                ParsedCommand(AssistantIntentType.FLASHLIGHT_OFF)
            } else if (lower.contains("on") || lower.contains("chalu") || lower.contains("jala") || lower.contains("चालू") || lower.contains("जला")) {
                ParsedCommand(AssistantIntentType.FLASHLIGHT_ON)
            } else {
                ParsedCommand(AssistantIntentType.FLASHLIGHT_ON)
            }
        }

        // Battery
        if (lower.contains("battery") || lower.contains("बैटरी") || lower.contains("charging status")) {
            return ParsedCommand(AssistantIntentType.BATTERY_STATUS)
        }

        // Date and time
        if (lower == "time" || lower == "date" ||
            lower.contains("time kya") || lower.contains("kya time") || lower.contains("what time") ||
            lower.contains("kitne baje") || lower.contains("aaj ki date") || lower.contains("tarikh") ||
            lower.contains("समय") || lower.contains("तारीख") || lower.contains("current time")
        ) {
            return ParsedCommand(AssistantIntentType.DATE_TIME)
        }

        // Internet status
        if (lower.contains("internet status") || lower.contains("wifi status") ||
            lower.contains("net chal raha") || lower.contains("internet connected") ||
            lower.contains("connectivity") || lower.contains("network status")
        ) {
            return ParsedCommand(AssistantIntentType.CONNECTIVITY_STATUS)
        }

        // Volume controls
        if (lower.contains("volume") || lower.contains("awaz") || lower.contains("आवाज़") || lower.contains("वॉल्यूम")) {
            val numberMatch = Regex("\\b(\\d{1,3})\\b").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()
            return when {
                numberMatch != null && numberMatch in 0..100 ->
                    ParsedCommand(AssistantIntentType.VOLUME_SET, numberParam = numberMatch)
                lower.contains("mute") || lower.contains("band") || lower.contains("zero") ->
                    ParsedCommand(AssistantIntentType.VOLUME_MUTE)
                lower.contains("unmute") || lower.contains("full") ->
                    ParsedCommand(AssistantIntentType.VOLUME_UNMUTE)
                lower.contains("up") || lower.contains("badha") || lower.contains("tez") || lower.contains("increase") || lower.contains("high") ->
                    ParsedCommand(AssistantIntentType.VOLUME_UP)
                lower.contains("down") || lower.contains("kam") || lower.contains("low") || lower.contains("decrease") ->
                    ParsedCommand(AssistantIntentType.VOLUME_DOWN)
                else -> null
            }
        }

        // YouTube search
        if (lower.startsWith("youtube ") || lower.contains("youtube par") || lower.contains("youtube pe") || lower.contains("on youtube")) {
            val cleaned = raw
                .replace(Regex("(?i)(search|play|chalao|dikhao|find|on youtube|youtube par|youtube pe|youtube)"), "")
                .trim()
            if (cleaned.isNotBlank()) {
                return ParsedCommand(AssistantIntentType.YOUTUBE_SEARCH, target = cleaned)
            }
        }

        // Google search
        if (lower.startsWith("google ") || lower.contains("google par") || lower.contains("google pe") || lower.contains("search on google")) {
            val cleaned = raw
                .replace(Regex("(?i)(search on google|google par|google pe|google search|google|search|karo)"), "")
                .trim()
            if (cleaned.isNotBlank()) {
                return ParsedCommand(AssistantIntentType.GOOGLE_SEARCH, target = cleaned)
            }
        }

        // Clear chat
        if (lower == "clear chat" || lower == "reset chat" || lower == "chat clear karo") {
            return ParsedCommand(AssistantIntentType.CLEAR_CHAT)
        }

        // Open app
        val openPrefixes = listOf("open ", "launch ", "start ", "kholo ", "chalu karo ")
        for (prefix in openPrefixes) {
            if (lower.startsWith(prefix)) {
                val appTarget = raw.substring(prefix.length).trim()
                if (appTarget.isNotBlank()) {
                    return ParsedCommand(AssistantIntentType.OPEN_APP, target = appTarget)
                }
            }
        }
        if (lower.endsWith(" kholo") || lower.endsWith(" open karo") || lower.endsWith(" खोलो")) {
            val appTarget = raw
                .replace(Regex("(?i)(open karo|kholo|खोलो)$"), "")
                .trim()
            if (appTarget.isNotBlank()) {
                return ParsedCommand(AssistantIntentType.OPEN_APP, target = appTarget)
            }
        }

        return null
    }

    fun buildOfflineFallbackReply(input: String, language: AssistantLanguage): String {
        val lower = input.lowercase()
        val isGreeting = lower.contains("hello") || lower.contains("hi") || lower.contains("namaste") ||
            lower.contains("radhe") || lower.contains("kaise ho")

        if (isGreeting) {
            return when (language) {
                AssistantLanguage.HINDI ->
                    "राधे राधे भाई! अभी इंटरनेट कनेक्शन उपलब्ध नहीं है, इसलिए मैं ऑफ़लाइन कोर मोड में हूँ। आप मुझसे बैटरी, टॉर्च, समय, वॉल्यूम या कोई ऐप खोलने को कह सकते हैं।"
                AssistantLanguage.ENGLISH ->
                    "Radhe Radhe! I am currently in Offline Core mode because internet is unavailable. I can still check battery, date & time, toggle flashlight, control volume, or launch apps."
                AssistantLanguage.HINGLISH ->
                    "Radhe Radhe Bhai! Abhi internet unavailable hai, isliye main Offline Core mode mein hoon. Aap mujhse battery, torch, time, volume ya koi installed app open karwa sakte hain!"
            }
        }

        // Basic offline arithmetic helper (e.g. "25 + 17")
        val mathMatch = Regex("^\\s*(\\d+(?:\\.\\d+)?)\\s*([+\\-*/])\\s*(\\d+(?:\\.\\d+)?)\\s*$").find(lower)
        if (mathMatch != null) {
            val a = mathMatch.groupValues[1].toDoubleOrNull()
            val op = mathMatch.groupValues[2]
            val b = mathMatch.groupValues[3].toDoubleOrNull()
            if (a != null && b != null) {
                val res = when (op) {
                    "+" -> a + b
                    "-" -> a - b
                    "*" -> a * b
                    "/" -> if (b != 0.0) a / b else null
                    else -> null
                }
                if (res != null) {
                    val formatted = if (res % 1.0 == 0.0) res.toLong().toString() else "%.2f".format(res)
                    return "Offline Calculator: $a $op $b = $formatted"
                }
            }
        }

        return when (language) {
            AssistantLanguage.HINDI ->
                "अभी नेटवर्क या AI सर्वर उपलब्ध नहीं है। ऑफ़लाइन मोड में आप कह सकते हैं: \"बैटरी चेक करो\", \"टॉर्च चालू करो\", \"समय बताओ\", \"वॉल्यूम कम करो\", या \"YouTube खोलो\"।"
            AssistantLanguage.ENGLISH ->
                "AI cloud is currently offline. In Offline Core mode you can ask for Battery status, Date & Time, Flashlight ON/OFF, Volume controls, Connectivity status, or Open an app."
            AssistantLanguage.HINGLISH ->
                "Abhi internet/Gemini AI offline hai. Offline Core mode mein aap 'Battery kitni hai', 'Torch on karo', 'Time kya hua', 'Volume 50 karo' ya 'Open WhatsApp' jaise commands use kar sakte hain."
        }
    }
}
