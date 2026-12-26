package com.arshfaris.xflox

import com.arshfaris.xflox.model.CameraFilterPreset
import com.arshfaris.xflox.model.ChatVaultState
import com.arshfaris.xflox.model.ContactAlertStyle
import com.arshfaris.xflox.model.ContactEdgeColorPreset
import com.arshfaris.xflox.model.ContactVibrationPreset
import com.arshfaris.xflox.model.FilterCategory
import com.arshfaris.xflox.model.LiveRoom
import com.arshfaris.xflox.model.LiveRoomParticipant
import com.arshfaris.xflox.model.ScheduledMessageRecord
import com.arshfaris.xflox.model.UserAppPreferences
import com.arshfaris.xflox.security.VaultCryptoHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class XfloxFeatureUpgradesTest {

    @Test
    fun decoyVaultStateDetectsConfiguredDecoyPin() {
        val noDecoy = ChatVaultState(isConfigured = true, pinHash = "abc", pinSalt = "123")
        assertFalse(noDecoy.hasDecoyPin)

        val withDecoy = noDecoy.copy(decoyPinHash = "def", decoyPinSalt = "456")
        assertTrue(withDecoy.hasDecoyPin)

        assertEquals("9876", VaultCryptoHelper.normalizePin("98-76 "))
    }

    @Test
    fun contactAlertPresetsResolveValidColorsAndVibrationPatterns() {
        assertEquals(ContactEdgeColorPreset.CYBER_CYAN, ContactEdgeColorPreset.fromId("unknown"))
        assertEquals(ContactEdgeColorPreset.ROYAL_GOLD, ContactEdgeColorPreset.fromId("royal_gold"))
        assertEquals(ContactVibrationPreset.DEFAULT, ContactVibrationPreset.fromId(null))
        assertEquals(ContactVibrationPreset.HEARTBEAT, ContactVibrationPreset.fromId("heartbeat"))

        ContactVibrationPreset.entries.forEach { preset ->
            assertTrue("Message pattern missing for ${preset.id}", preset.messagePattern.size >= 4)
            assertTrue("Call pattern missing for ${preset.id}", preset.callPattern.size >= 4)
        }
    }

    @Test
    fun scheduledMessagesAndUserPreferencesHoldDefaultsSafely() {
        val prefs = UserAppPreferences()
        assertTrue(prefs.beatReactiveEdgeGlowEnabled)
        assertTrue(prefs.reelsEdgeGlowEnabled)
        assertTrue(prefs.contactAlertStyles.isEmpty())

        val vipPrefs = prefs.copy(
            contactAlertStyles = mapOf(
                "peer_1" to ContactAlertStyle(
                    peerUid = "peer_1",
                    edgeColorId = ContactEdgeColorPreset.NEON_MAGENTA.id,
                    vibrationId = ContactVibrationPreset.SOS.id
                )
            )
        )
        assertEquals("neon_magenta", vipPrefs.contactAlertStyles["peer_1"]?.edgeColorId)

        val scheduled = ScheduledMessageRecord(
            id = "sched_1",
            chatId = "a_b",
            peerUid = "b",
            text = "Happy Birthday!",
            scheduledAt = 2_000_000L,
            createdAt = 1_000_000L
        )
        assertTrue(scheduled.scheduledAt > scheduled.createdAt)
    }

    @Test
    fun liveRoomTracksHostParticipantsAndReactions() {
        val host = LiveRoomParticipant(
            uid = "u1",
            displayName = "Arsh",
            isMuted = false,
            isVideoOn = true,
            joinedAt = 100L
        )
        val guest = LiveRoomParticipant(
            uid = "u2",
            displayName = "Faris",
            isMuted = true,
            isVideoOn = false,
            joinedAt = 200L
        )
        val room = LiveRoom(
            id = "room_1",
            title = "Night Squad",
            hostUid = "u1",
            hostName = "Arsh",
            channelName = "xflox_room_1",
            videoRoom = true,
            participants = mapOf("u1" to host, "u2" to guest),
            lastReaction = "🔥"
        )
        assertEquals(2, room.participants.size)
        assertTrue(room.videoRoom)
        assertEquals("🔥", room.lastReaction)
    }

    @Test
    fun cameraFilterCatalogHasInstagramPresetsAndArFaceLenses() {
        assertEquals(11, CameraFilterPreset.entries.size)
        val names = CameraFilterPreset.entries.map { it.displayName }
        assertEquals(names.size, names.distinct().size)

        FilterCategory.entries.filter { it != FilterCategory.ALL }.forEach { category ->
            val matching = CameraFilterPreset.entries.filter { it.category == category }
            assertTrue("Category ${category.label} should not be empty", matching.isNotEmpty())
        }

        val tokyo = CameraFilterPreset.fromName("Tokyo")
        assertEquals(CameraFilterPreset.TOKYO, tokyo)
        assertNotNull(tokyo.toComposeColorFilter(1f))
        assertTrue(tokyo.toComposeColorFilter(0f) == null)

        val arEntries = com.arshfaris.xflox.model.ArFaceFilter.entries
        assertEquals(16, arEntries.size)
        val arNames = arEntries.map { it.displayName }
        assertEquals(arNames.size, arNames.distinct().size)
        val arShortLabels = arEntries.map { it.shortLabel }
        assertEquals(arShortLabels.size, arShortLabels.distinct().size)

        assertTrue(com.arshfaris.xflox.model.ArFaceFilter.BIG_EYES.requiresBitmapWarp)
        assertTrue(arEntries.contains(com.arshfaris.xflox.model.ArFaceFilter.BUTTERFLY_CROWN))
        assertTrue(arEntries.contains(com.arshfaris.xflox.model.ArFaceFilter.ANIME_FACE))
        assertTrue(arEntries.contains(com.arshfaris.xflox.model.ArFaceFilter.DEVIL_HORNS))
        assertTrue(arEntries.contains(com.arshfaris.xflox.model.ArFaceFilter.FLOWER_CROWN))
        assertTrue(arEntries.contains(com.arshfaris.xflox.model.ArFaceFilter.THUG_LIFE_SHADES))
    }
}
