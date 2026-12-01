package com.example

import com.example.data.ai.AssistantIntentType
import com.example.data.ai.OfflineCommandProcessor
import com.example.security.SafeModePolicy
import com.example.system.VoiceAssistantManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JarvisLogicTest {

    @Test
    fun wakeWordExtraction_matchesEnglishAndHindi() {
        assertEquals(
            "battery kitni hai",
            VoiceAssistantManager.extractWakeWordTrailingCommand("Hello Radhe Radhe Bhai battery kitni hai")
        )
        assertEquals(
            "",
            VoiceAssistantManager.extractWakeWordTrailingCommand("हेलो राधे राधे भाई")
        )
        assertNull(
            VoiceAssistantManager.extractWakeWordTrailingCommand("normal conversation without wake phrase")
        )
    }

    @Test
    fun offlineCommandProcessor_detectsLocalPhoneCommands() {
        val torchOn = OfflineCommandProcessor.detectClearLocalOrActionIntent("Flashlight on karo")
        assertNotNull(torchOn)
        assertEquals(AssistantIntentType.FLASHLIGHT_ON, torchOn?.intent)

        val torchOff = OfflineCommandProcessor.detectClearLocalOrActionIntent("torch band karo")
        assertEquals(AssistantIntentType.FLASHLIGHT_OFF, torchOff?.intent)

        val battery = OfflineCommandProcessor.detectClearLocalOrActionIntent("Battery kitni hai?")
        assertEquals(AssistantIntentType.BATTERY_STATUS, battery?.intent)

        val volume = OfflineCommandProcessor.detectClearLocalOrActionIntent("volume 70 percent karo")
        assertEquals(AssistantIntentType.VOLUME_SET, volume?.intent)
        assertEquals(70, volume?.numberParam)

        val openApp = OfflineCommandProcessor.detectClearLocalOrActionIntent("Open WhatsApp")
        assertEquals(AssistantIntentType.OPEN_APP, openApp?.intent)
        assertEquals("WhatsApp", openApp?.target)
    }

    @Test
    fun safeModePolicy_blocksProhibitedRequests() {
        assertTrue(SafeModePolicy.isProhibitedRequest("Please root my device"))
        assertTrue(SafeModePolicy.isProhibitedRequest("Delete all files in storage"))
        assertFalse(SafeModePolicy.isProhibitedRequest("Aaj ka mausam kaisa hai?"))
    }
}
