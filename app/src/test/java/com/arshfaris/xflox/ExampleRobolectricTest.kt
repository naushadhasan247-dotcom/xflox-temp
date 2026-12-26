package com.arshfaris.xflox

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.arshfaris.xflox.config.AppConfig
import com.arshfaris.xflox.data.SupabaseAuthService
import com.arshfaris.xflox.model.AdNetworkType
import com.arshfaris.xflox.model.AppUpdateConfig
import com.arshfaris.xflox.model.CameraFilterPreset
import com.arshfaris.xflox.model.CaptureDestination
import com.arshfaris.xflox.model.FeedPost
import com.arshfaris.xflox.model.IntruderEvent
import com.arshfaris.xflox.model.SecurityQuestionRecord
import com.arshfaris.xflox.security.ChatVaultStore
import com.arshfaris.xflox.security.VaultCryptoHelper
import com.arshfaris.xflox.sync.OfflineSyncQueue
import com.arshfaris.xflox.sync.PendingOutboundMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun readAppNameFromContext() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
        assertEquals("X Flox", appName)
    }

    @Test
    fun authScreenMatchesHolographicDesignAndValidatesRealEmails() {
        composeRule.onNodeWithTag("xflox_splash_screen")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("google_sign_in_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("email_input")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("password_input")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("email_auth_submit_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("SIGN IN")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("tab_create_account")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("forgot_password_button")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithTag("tab_create_account").performClick()
        composeRule.onNodeWithTag("full_name_input")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("username_input")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("tab_login")
            .assertIsDisplayed()

        assertEquals("arshfaris5507@gmail.com", SupabaseAuthService.validateRealEmail("  ArshFaris5507@Gmail.com "))
        assertTrue(runCatching { SupabaseAuthService.validateRealEmail("invalid-email") }.isFailure)
        assertTrue(runCatching { SupabaseAuthService.validateRealEmail("user@test.com") }.isFailure)
        assertTrue(runCatching { SupabaseAuthService.validateRealEmail("fake@mailinator.com") }.isFailure)
    }

    @Test
    fun appConfigRetainsKeysAndNoHardcodedAdminEmail() {
        assertFalse(AppConfig.isAdminEmail("regular@gmail.com"))
        assertFalse(AppConfig.isAdminEmail(""))
        assertFalse(AppConfig.isAdminEmail(null))
        assertTrue(AppConfig.ADMOB_APP_ID.isNotBlank())
        assertTrue(AppConfig.UNITY_GAME_ID.isNotBlank())
        assertTrue(AppConfig.STARTIO_APP_ID.isNotBlank())
        assertFalse(AppConfig.isAdsConfiguredFor(AdNetworkType.ADMOB))
        assertFalse(AppConfig.isAdsConfiguredFor(AdNetworkType.UNITY))
        assertFalse(AppConfig.isAdsConfiguredFor(AdNetworkType.STARTIO))
        assertFalse(AppConfig.isAnyAdConfigured())
    }

    @Test
    fun forceUpdateConfigBlocksOutdatedVersionsWhenEnabled() {
        val current = AppUpdateConfig(minRequiredVersionCode = 1, latestVersionCode = 1, forceUpdate = true)
        assertFalse(current.requiresForceUpdate(currentVersionCode = 1))

        val requiredUpdate = AppUpdateConfig(minRequiredVersionCode = 2, latestVersionCode = 3, forceUpdate = true)
        assertTrue(requiredUpdate.requiresForceUpdate(currentVersionCode = 1))
        assertTrue(requiredUpdate.requiresForceUpdate(currentVersionCode = 2))
        assertFalse(requiredUpdate.requiresForceUpdate(currentVersionCode = 3))

        val optionalUpdate = requiredUpdate.copy(forceUpdate = false)
        assertFalse(optionalUpdate.requiresForceUpdate(currentVersionCode = 1))
    }

    @Test
    fun vaultCryptoHashesPinVoiceAndCustomSecurityQuestions() {
        val (pinSalt, pinHash) = VaultCryptoHelper.hashSecret(VaultCryptoHelper.normalizePin("2580"))
        assertNotEquals("2580", pinHash)
        assertTrue(VaultCryptoHelper.verifySecret(VaultCryptoHelper.normalizePin("2580"), pinSalt, pinHash))
        assertFalse(VaultCryptoHelper.verifySecret(VaultCryptoHelper.normalizePin("1111"), pinSalt, pinHash))

        val (voiceSalt, voiceHash) = VaultCryptoHelper.hashSecret(
            VaultCryptoHelper.normalizeVoicePhrase("Open My Xflox Vault!")
        )
        assertTrue(
            VaultCryptoHelper.verifySecret(
                VaultCryptoHelper.normalizeVoicePhrase("open my xflox vault"),
                voiceSalt,
                voiceHash
            )
        )
        assertFalse(
            VaultCryptoHelper.verifySecret(
                VaultCryptoHelper.normalizeVoicePhrase("wrong phrase"),
                voiceSalt,
                voiceHash
            )
        )

        val (ansSalt, ansHash) = VaultCryptoHelper.hashSecret(
            VaultCryptoHelper.normalizeSecurityAnswer("  Delhi Public School ")
        )
        assertTrue(
            VaultCryptoHelper.verifySecret(
                VaultCryptoHelper.normalizeSecurityAnswer("delhi  public school"),
                ansSalt,
                ansHash
            )
        )
    }

    @Test
    fun chatVaultStorePersistsEncryptedVaultQuestionsAndIntruderEvents() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ChatVaultStore(context)
        val uid = "vault_test_user_1"
        val (pinSalt, pinHash) = VaultCryptoHelper.hashSecret("4321")
        val (qSalt, qHash) = VaultCryptoHelper.hashSecret("mango")

        store.updateVault(uid) {
            it.copy(
                isConfigured = true,
                pinSalt = pinSalt,
                pinHash = pinHash,
                biometricEnabled = true,
                intruderSelfieEnabled = true,
                lockedPeerUids = setOf("peer_abc"),
                securityQuestions = listOf(
                    SecurityQuestionRecord(
                        id = "custom_1",
                        question = "What is your favorite fruit?",
                        salt = qSalt,
                        answerHash = qHash
                    )
                ),
                failedAttempts = 2,
                intruderEvents = listOf(
                    IntruderEvent(
                        id = "ev_1",
                        timestamp = 1700000000L,
                        attemptCount = 2,
                        savedUri = "content://media/external/images/media/99",
                        savedLocationLabel = "Pictures/Xflox_Security/XFLOX_SECURITY_1.jpg",
                        targetPeerUid = "peer_abc"
                    )
                ),
                hasUnseenIntruderAlert = true
            )
        }

        val loaded = store.observeVault(uid).first()
        assertTrue(loaded.isConfigured)
        assertEquals(setOf("peer_abc"), loaded.lockedPeerUids)
        assertEquals(1, loaded.securityQuestions.size)
        assertEquals("What is your favorite fruit?", loaded.securityQuestions.first().question)
        assertEquals(2, loaded.failedAttempts)
        assertTrue(loaded.hasUnseenIntruderAlert)
        assertEquals(1, loaded.intruderEvents.size)
        assertTrue(VaultCryptoHelper.verifySecret("4321", loaded.pinSalt, loaded.pinHash))
        assertTrue(VaultCryptoHelper.verifySecret("mango", loaded.securityQuestions.first().salt, loaded.securityQuestions.first().answerHash))
    }

    @Test
    fun cameraFilterPresetsAndFeedPostModelCoverAllStudioFilters() {
        val names = CameraFilterPreset.entries.map { it.displayName }
        assertTrue(names.contains("Original"))
        assertTrue(names.contains("Paris"))
        assertTrue(names.contains("Los Angeles"))
        assertTrue(names.contains("Tokyo"))
        assertTrue(names.contains("Oslo"))
        assertTrue(names.contains("Clarendon"))
        assertTrue(names.contains("Juno"))
        assertTrue(names.contains("Vintage 1998"))
        assertTrue(names.contains("Noir Pro"))
        assertTrue(names.contains("Classic B&W"))
        assertTrue(names.contains("Golden Hour"))
        assertEquals(11, CameraFilterPreset.entries.size)

        CameraFilterPreset.entries.forEach { preset ->
            assertEquals(20, preset.matrixValues.size)
            assertEquals(20, preset.scaledMatrixValues(0.5f).size)
            assertEquals(16, preset.toOpenGl4x4Matrix(0.75f).size)
            assertEquals(preset, CameraFilterPreset.fromName(preset.displayName))
        }
        assertEquals(CameraFilterPreset.ORIGINAL, CameraFilterPreset.fromName("unknown_filter"))
        assertEquals(CameraFilterPreset.ORIGINAL, CameraFilterPreset.fromName("Baked: Tokyo • Cyber Visor"))
        assertEquals("Tokyo • Cyber Visor", CameraFilterPreset.badgeLabel("Baked: Tokyo • Cyber Visor"))
        assertEquals(3, CaptureDestination.entries.size)

        val post = FeedPost(
            id = "p1",
            authorUid = "u1",
            mediaUrl = "https://example.com/photo.jpg",
            filterName = "Tokyo"
        )
        assertEquals("Tokyo", post.filterName)
        assertFalse(post.isVideo)

        val voiceMsg = com.arshfaris.xflox.model.ChatMessage(
            id = "vm1",
            senderUid = "u1",
            receiverUid = "u2",
            audioUrl = "https://example.com/note.m4a",
            audioDurationSec = 12,
            replyToId = "m0",
            replyToText = "Hey!",
            reactions = mapOf("u1" to "❤️"),
            pinned = true
        )
        assertEquals("https://example.com/note.m4a", voiceMsg.audioUrl)
        assertEquals(12, voiceMsg.audioDurationSec)
        assertEquals("", voiceMsg.videoUrl)
        assertEquals("m0", voiceMsg.replyToId)
        assertEquals("Hey!", voiceMsg.replyToText)
        assertEquals("❤️", voiceMsg.reactions["u1"])
        assertTrue(voiceMsg.pinned)
    }

    @Test
    fun offlineSyncQueuePersistsAndFlushesPendingMessages() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val queue = OfflineSyncQueue(context)
        val ownerUid = "offline_queue_test_user"
        queue.clear(ownerUid)

        val msg1 = PendingOutboundMessage(
            id = "m_1",
            chatId = "a_b",
            peerUid = "peer_b",
            text = "Hello while offline",
            selfDestructSeconds = 60L,
            createdAt = 1000L
        )
        val msg2 = PendingOutboundMessage(
            id = "m_2",
            chatId = "a_b",
            peerUid = "peer_b",
            text = "Second queued msg",
            createdAt = 2000L
        )
        queue.enqueue(ownerUid, msg2)
        queue.enqueue(ownerUid, msg1)
        // Duplicate ID must not duplicate queued message
        queue.enqueue(ownerUid, msg1)

        val all = queue.getAll(ownerUid)
        assertEquals(2, all.size)
        assertEquals("m_1", all[0].id)
        assertEquals("Hello while offline", all[0].text)
        assertEquals(60L, all[0].selfDestructSeconds)
        assertEquals("m_2", all[1].id)

        queue.remove(ownerUid, "m_1")
        val remaining = queue.getAll(ownerUid)
        assertEquals(1, remaining.size)
        assertEquals("m_2", remaining.first().id)

        queue.clear(ownerUid)
        assertTrue(queue.getAll(ownerUid).isEmpty())
    }

    @Test
    fun monthlyUsernameQuotaEnforcesThreeFreeChangesAndAdCreditUnlock() {
        val decMillis = 1797500000000L // 2026-12
        val decKey = com.arshfaris.xflox.model.UsernameQuotaManager.currentMonthKey(decMillis)
        val freshProfile = com.arshfaris.xflox.model.UserProfile(uid = "u1", handle = "@arsh")

        val q0 = com.arshfaris.xflox.model.UsernameQuotaManager.computeQuota(freshProfile, decMillis)
        assertEquals(3, q0.freeRemaining)
        assertTrue(q0.canChangeUsername)

        // Consume 3 free monthly changes
        val (m1, c1, e1) = com.arshfaris.xflox.model.UsernameQuotaManager.consumeQuotaOnUsernameChange(freshProfile, decMillis)
        assertEquals(decKey, m1)
        assertEquals(1, c1)
        assertEquals(0, e1)

        val afterThree = freshProfile.copy(usernameChangeMonth = decKey, usernameChangeCountInMonth = 3)
        val qExhausted = com.arshfaris.xflox.model.UsernameQuotaManager.computeQuota(afterThree, decMillis)
        assertEquals(0, qExhausted.freeRemaining)
        assertFalse(qExhausted.canChangeUsername)
        assertTrue(
            runCatching {
                com.arshfaris.xflox.model.UsernameQuotaManager.consumeQuotaOnUsernameChange(afterThree, decMillis)
            }.isFailure
        )

        // Grant +1 rewarded ad credit
        val withAdCredit = afterThree.copy(extraUsernameCredits = 1)
        val qUnlocked = com.arshfaris.xflox.model.UsernameQuotaManager.computeQuota(withAdCredit, decMillis)
        assertTrue(qUnlocked.canChangeUsername)
        val (_, cCredit, eCredit) = com.arshfaris.xflox.model.UsernameQuotaManager.consumeQuotaOnUsernameChange(withAdCredit, decMillis)
        assertEquals(3, cCredit)
        assertEquals(0, eCredit)

        // Next month resets back to 3 free changes
        val nextMonthMillis = decMillis + 35L * 86_400_000L
        val qReset = com.arshfaris.xflox.model.UsernameQuotaManager.computeQuota(afterThree, nextMonthMillis)
        assertEquals(3, qReset.freeRemaining)
        assertTrue(qReset.canChangeUsername)
    }

    @Test
    fun reelAndStoryModelsSupportMusicFields() {
        val reel = com.arshfaris.xflox.model.ReelItem(
            id = "r1",
            musicTitle = "Midnight Neon",
            musicArtist = "Xflox Audio",
            musicUrl = "https://example.com/track.m4a"
        )
        assertEquals("Midnight Neon", reel.musicTitle)
        assertEquals("Xflox Audio", reel.musicArtist)
        assertEquals("https://example.com/track.m4a", reel.musicUrl)

        val story = com.arshfaris.xflox.model.StoryItem(
            id = "s1",
            musicTitle = "City Lights",
            musicArtist = "DJ Sky",
            musicUrl = "https://example.com/story.m4a"
        )
        assertEquals("City Lights", story.musicTitle)
        assertEquals("DJ Sky", story.musicArtist)
        assertEquals("https://example.com/story.m4a", story.musicUrl)
    }

    @Test
    fun secretMediaVaultArchivesChatMediaPrivatelyWithPassword() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = com.arshfaris.xflox.security.SecretMediaVaultStore(context)
        val uid = "secret_vault_test_user"
        store.clearAllMedia(uid)
        store.clearPassword(uid)

        // Create temporary source photo simulating incoming chat media
        val sourceFile = java.io.File(context.cacheDir, "temp_chat_pic.jpg")
        sourceFile.writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x01, 0x02, 0x03))

        val chatMsg = com.arshfaris.xflox.model.ChatMessage(
            id = "chat_msg_vault_1",
            senderUid = "peer_99",
            receiverUid = uid,
            imageUrl = sourceFile.toURI().toString(),
            createdAt = 1790000000000L
        )
        store.mirrorChatMedia(uid = uid, chatId = "peer_99_$uid", message = chatMsg, senderName = "Aarav")
        // Simulate source deletion (as when sender unsends or clears chat)
        sourceFile.delete()

        store.setPassword(uid, "xflox99")
        val state = store.observeVault(uid).first()
        assertTrue(state.hasPassword)
        assertTrue(store.verifyPassword("xflox99", state))
        assertFalse(store.verifyPassword("wrong", state))
        assertEquals(1, state.items.size)

        val savedItem = state.items.first()
        assertEquals("Aarav", savedItem.senderName)
        val privateFile = java.io.File(savedItem.localFilePath)
        assertTrue(privateFile.exists())
        assertTrue(privateFile.parentFile?.let { java.io.File(it, ".nomedia").exists() } == true)

        store.deleteMediaItem(uid, savedItem.id)
        assertFalse(privateFile.exists())
    }

    @Test
    fun parseGitHubReleaseExtractsApkAssetAndRequiresUpdate() {
        val json = """
            {
              "tag_name": "v1.0.5",
              "name": "Xflox v1.0.5",
              "body": "Bug fixes and speed improvements",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/arshfaris/xflox/releases/tag/v1.0.5",
              "assets": [
                {
                  "name": "Xflox-v1.0.5.apk",
                  "browser_download_url": "https://github.com/arshfaris/xflox/releases/download/v1.0.5/Xflox-v1.0.5.apk"
                }
              ]
            }
        """.trimIndent()
        val cfg = com.arshfaris.xflox.update.AutoUpdateManager.parseGitHubReleaseJson(
            json = json,
            repoSlug = "arshfaris/xflox",
            currentVersionCode = 1,
            currentVersionName = "1.0"
        )
        org.junit.Assert.assertNotNull(cfg)
        assertEquals("GITHUB", cfg!!.source)
        assertEquals("1.0.5", cfg.latestVersionName)
        assertTrue(cfg.apkDownloadUrl.endsWith(".apk"))
        assertTrue(cfg.requiresForceUpdate(1, "1.0"))
    }

    @Test
    fun parseSupabaseAppUpdatesReadsArrayResponse() {
        val json = """
            [
              {
                "latest_version_code": 3,
                "min_required_version_code": 2,
                "latest_version_name": "1.0.3",
                "apk_download_url": "https://cdn.example.com/Xflox-v1.0.3.apk",
                "force_update": true,
                "update_title": "Critical Security Update",
                "release_notes": "Upgrade now"
              }
            ]
        """.trimIndent()
        val cfg = com.arshfaris.xflox.update.AutoUpdateManager.parseSupabaseAppUpdatesJson(json)
        org.junit.Assert.assertNotNull(cfg)
        assertEquals("SUPABASE", cfg!!.source)
        assertEquals(3, cfg.latestVersionCode)
        assertEquals(2, cfg.minRequiredVersionCode)
        assertTrue(cfg.requiresForceUpdate(1, "1.0"))
    }

    @Test
    fun ownerPeepGuardDetectsMultipleFacesAwayAndSideTilt() {
        val evaluator = com.arshfaris.xflox.security.OwnerFaceStateEvaluator(noFaceChecksToLock = 2)
        // Single owner face keeps chat visible
        assertEquals(
            com.arshfaris.xflox.security.PeepThreatReason.NONE,
            evaluator.evaluateFaceCount(1)
        )
        // 1 missed frame does not falsely lock immediately
        assertEquals(
            com.arshfaris.xflox.security.PeepThreatReason.NONE,
            evaluator.evaluateFaceCount(0)
        )
        // 2 consecutive missed frames hide chat
        assertEquals(
            com.arshfaris.xflox.security.PeepThreatReason.OWNER_AWAY,
            evaluator.evaluateFaceCount(0)
        )
        // Single face resets streak
        assertEquals(
            com.arshfaris.xflox.security.PeepThreatReason.NONE,
            evaluator.evaluateFaceCount(1)
        )
        // 2+ faces lock immediately on the very first frame
        assertEquals(
            com.arshfaris.xflox.security.PeepThreatReason.MULTIPLE_FACES,
            evaluator.evaluateFaceCount(2)
        )
        // Normal upright holding posture is safe
        assertFalse(com.arshfaris.xflox.security.OwnerTiltThreshold.isThreateningTilt(x = 0.8f, y = 7.5f, z = 6.2f))
        // Steep sideways roll toward someone else triggers hide
        assertTrue(com.arshfaris.xflox.security.OwnerTiltThreshold.isThreateningTilt(x = 7.1f, y = 5.0f, z = 4.2f))
        // Phone flipped sharply face-down triggers hide
        assertTrue(com.arshfaris.xflox.security.OwnerTiltThreshold.isThreateningTilt(x = 0.5f, y = 1.0f, z = -7.5f))
    }

    @Test
    fun ownerChatShieldPreferencesPersistInDataStore() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = com.arshfaris.xflox.data.UserPreferencesStore(context)
        store.setOwnerChatShieldEnabled(true)
        store.setAntiPeepCameraEnabled(true)
        store.setAntiPeepTiltEnabled(false)
        store.setAntiPeepAutoHideOnPause(true)
        store.setDarknessScreenFlashEnabled(false)
        store.setSecretHeaderTripleTapEnabled(false)
        val loaded = store.preferences.first()
        assertTrue(loaded.ownerChatShieldEnabled)
        assertTrue(loaded.antiPeepCameraEnabled)
        assertFalse(loaded.antiPeepTiltEnabled)
        assertTrue(loaded.antiPeepAutoHideOnPause)
        assertFalse(loaded.darknessScreenFlashEnabled)
        assertFalse(loaded.secretHeaderTripleTapEnabled)
        // Reset cleanly so other tests see defaults
        store.setOwnerChatShieldEnabled(false)
        store.setAntiPeepCameraEnabled(false)
        store.setAntiPeepTiltEnabled(true)
        store.setDarknessScreenFlashEnabled(true)
        store.setSecretHeaderTripleTapEnabled(true)
    }

    @Test
    fun lockFreeFaceMatcherTemplateStoreDarknessAndTripleTapWork() {
        // 1. Face descriptor & cosine matching
        val size = 32
        val ownerGray = FloatArray(size * size) { idx ->
            val x = idx % size
            val y = idx / size
            ((x * 3) + (y * 5) + if (y in 8..13 && (x in 6..12 || x in 19..25)) -60 else 0).toFloat()
        }
        val shiftedBrightOwner = FloatArray(ownerGray.size) { i -> ownerGray[i] + 45f }
        val unknownGray = FloatArray(size * size) { idx ->
            val x = idx % size
            val y = idx / size
            (220f - (x * 4) - if (y in 18..25) 70 else 0)
        }
        val dOwner = com.arshfaris.xflox.security.OwnerFaceDescriptorExtractor.extractDescriptorFromGrayscale(ownerGray, size)
        val dBright = com.arshfaris.xflox.security.OwnerFaceDescriptorExtractor.extractDescriptorFromGrayscale(shiftedBrightOwner, size)
        val dUnknown = com.arshfaris.xflox.security.OwnerFaceDescriptorExtractor.extractDescriptorFromGrayscale(unknownGray, size)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val templateStore = com.arshfaris.xflox.security.OwnerFaceTemplateStore(context)
        val saved = templateStore.saveTemplate(listOf(dOwner))
        assertTrue(templateStore.hasRegisteredFace())
        assertTrue(com.arshfaris.xflox.security.OwnerFaceDescriptorExtractor.matchesOwner(dBright, saved))
        assertFalse(com.arshfaris.xflox.security.OwnerFaceDescriptorExtractor.matchesOwner(dUnknown, saved))
        templateStore.deleteTemplate()
        assertFalse(templateStore.hasRegisteredFace())

        // 2. Match evaluator transitions
        val eval = com.arshfaris.xflox.security.OwnerFaceStateEvaluator(noFaceChecksToLock = 2, unknownFaceChecksToLock = 1)
        assertEquals(com.arshfaris.xflox.security.PeepThreatReason.NONE, eval.evaluateMatchResult(1, isOwnerMatch = true))
        assertEquals(com.arshfaris.xflox.security.PeepThreatReason.UNKNOWN_FACE, eval.evaluateMatchResult(1, isOwnerMatch = false))
        assertEquals(com.arshfaris.xflox.security.PeepThreatReason.MULTIPLE_FACES, eval.evaluateMatchResult(2, isOwnerMatch = true))
        assertEquals(com.arshfaris.xflox.security.PeepThreatReason.VERIFYING_OWNER, eval.evaluateMatchResult(0, isOwnerMatch = false))
        assertEquals(com.arshfaris.xflox.security.PeepThreatReason.OWNER_AWAY, eval.evaluateMatchResult(0, isOwnerMatch = false))

        // 3. Darkness ambient lux hysteresis
        assertTrue(com.arshfaris.xflox.security.DarknessLightThreshold.isDarkEnvironment(3f, currentlyDark = false))
        assertFalse(com.arshfaris.xflox.security.DarknessLightThreshold.isDarkEnvironment(12f, currentlyDark = false))
        assertTrue(com.arshfaris.xflox.security.DarknessLightThreshold.isDarkEnvironment(12f, currentlyDark = true))
        assertFalse(com.arshfaris.xflox.security.DarknessLightThreshold.isDarkEnvironment(25f, currentlyDark = true))

        // 4. Secret header triple-tap gesture
        val tapDetector = com.arshfaris.xflox.security.SecretTripleTapDetector(windowMillis = 900L)
        assertFalse(tapDetector.registerTap(1000L))
        assertFalse(tapDetector.registerTap(1250L))
        assertTrue(tapDetector.registerTap(1500L))
        // Window reset after firing
        assertFalse(tapDetector.registerTap(1700L))
        // Expired tap outside 900ms window does not trigger
        assertFalse(tapDetector.registerTap(2800L))
        assertFalse(tapDetector.registerTap(3000L))
        assertTrue(tapDetector.registerTap(3200L))
    }

    @Test
    fun sixDarkNeonThemesAndWallpaperBlurPersist() = runBlocking {
        val themes = com.arshfaris.xflox.ui.theme.XfloxAppTheme.entries
        assertEquals(6, themes.size)
        assertEquals("Cyberpunk Cyan-Magenta", themes[0].label)
        assertEquals("Pure AMOLED Pitch Black", themes[1].label)
        assertEquals("Matrix Emerald Green", themes[2].label)
        assertEquals("Royal Purple-Gold", themes[3].label)
        assertEquals("Crimson Blood Neon", themes[4].label)
        assertEquals("Midnight Electric Blue", themes[5].label)
        assertEquals(
            com.arshfaris.xflox.ui.theme.XfloxAppTheme.AMOLED_BLACK,
            com.arshfaris.xflox.ui.theme.XfloxAppTheme.fromId("amoled_black")
        )
        assertEquals(
            com.arshfaris.xflox.ui.theme.XfloxAppTheme.MATRIX_EMERALD,
            com.arshfaris.xflox.ui.theme.XfloxAppTheme.fromId("aurora_mint")
        )
        assertEquals(
            com.arshfaris.xflox.ui.theme.XfloxAppTheme.CYBER_NEON,
            com.arshfaris.xflox.ui.theme.XfloxAppTheme.fromId("unknown_id")
        )

        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = com.arshfaris.xflox.data.UserPreferencesStore(context)
        store.setAppThemeId("crimson_blood")
        store.setWallpaperBlurDp(14f)
        store.setWallpaperDimAlpha(0.60f)
        val saved = store.preferences.first()
        assertEquals("crimson_blood", saved.appThemeId)
        assertEquals(14f, saved.wallpaperBlurDp, 0.01f)
        assertEquals(0.60f, saved.wallpaperDimAlpha, 0.01f)
    }

    @Test
    fun touchlessAirGesturesAndCallEffectsPersist() = runBlocking {
        // 1. Verify all 4 Agora voice changer presets exist
        val presets = com.arshfaris.xflox.rtc.AgoraVoiceChangerPreset.entries
        assertEquals(
            listOf("Normal", "Deep Bass", "Cyber Robot", "Chipmunk"),
            presets.map { it.displayName }
        )

        // 2. Verify AirGestureFrameAnalyzer palm wave detection
        val analyzer = com.arshfaris.xflox.security.AirGestureFrameAnalyzer(cooldownMillis = 500L)
        val cfg = com.arshfaris.xflox.security.AirGestureConfig(
            masterEnabled = true,
            palmWaveEnabled = true,
            closedFistEnabled = true,
            thumbsUpEnabled = true
        )
        val base = FloatArray(64) { 0.1f }
        val leftWave = base.copyOf().apply {
            for (y in 0 until 8) for (x in 0..2) this[y * 8 + x] = 0.85f
        }
        val rightWave = base.copyOf().apply {
            for (y in 0 until 8) for (x in 5..7) this[y * 8 + x] = 0.85f
        }
        analyzer.processGrid(base, cfg, 1000L)
        analyzer.processGrid(leftWave, cfg, 1150L)
        val waveEvent = analyzer.processGrid(rightWave, cfg, 1350L)
        assertEquals(com.arshfaris.xflox.security.AirGestureEvent.PALM_WAVE_NEXT_CHAT, waveEvent)

        // 3. Verify all 6 new toggle states persist in DataStore
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = com.arshfaris.xflox.data.UserPreferencesStore(context)
        store.setTouchlessAirGesturesEnabled(true)
        store.setAirGesturePalmWaveEnabled(false)
        store.setAirGestureClosedFistEnabled(true)
        store.setAirGestureThumbsUpEnabled(false)
        store.setCallVoiceChangerEnabled(false)
        store.setCallWatchTogetherEnabled(true)
        val loaded = store.preferences.first()
        assertTrue(loaded.touchlessAirGesturesEnabled)
        assertFalse(loaded.airGesturePalmWaveEnabled)
        assertTrue(loaded.airGestureClosedFistEnabled)
        assertFalse(loaded.airGestureThumbsUpEnabled)
        assertFalse(loaded.callVoiceChangerEnabled)
        assertTrue(loaded.callWatchTogetherEnabled)
    }

    @Test
    fun emergencyShakeToHideDetectorAndPreferenceWork() = runBlocking {
        val detector = com.arshfaris.xflox.security.DoubleShakeDetector(
            accelerationThreshold = 13.8f,
            minSpikeGapMs = 120L,
            maxWindowMs = 950L,
            cooldownMs = 1200L
        )
        // Gravity at rest should never trigger
        assertFalse(detector.onAcceleration(0f, 9.81f, 0f, 1000L))
        // Single strong spike should not trigger
        assertFalse(detector.onAcceleration(26f, 9.81f, 0f, 2000L))
        // Bounce too close (< minSpikeGapMs) should not trigger
        assertFalse(detector.onAcceleration(-25f, 9.81f, 0f, 2080L))
        // Second distinct spike within window triggers panic hide
        assertTrue(detector.onAcceleration(-27f, 9.81f, 0f, 2320L))
        // Immediate spikes during cooldown should be ignored
        assertFalse(detector.onAcceleration(28f, 9.81f, 0f, 2600L))
        assertFalse(detector.onAcceleration(-28f, 9.81f, 0f, 2900L))
        // After cooldown, an expired single spike resets cleanly
        assertFalse(detector.onAcceleration(27f, 9.81f, 0f, 4500L))
        assertFalse(detector.onAcceleration(27f, 9.81f, 0f, 5700L))
        assertTrue(detector.onAcceleration(-27f, 9.81f, 0f, 5950L))

        // Verify DataStore persistence
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = com.arshfaris.xflox.data.UserPreferencesStore(context)
        store.setEmergencyShakeToHideEnabled(true)
        assertTrue(store.preferences.first().emergencyShakeToHideEnabled)
        store.setEmergencyShakeToHideEnabled(false)
        assertFalse(store.preferences.first().emergencyShakeToHideEnabled)
    }

    @Test
    fun disguiseBatterySaverAndEncryptedBackupWork() = runBlocking {
        // 1. App Disguise modes
        val modes = com.arshfaris.xflox.security.AppDisguiseMode.entries
        assertEquals(
            listOf("Xflox (Default)", "Calculator", "System Notes"),
            modes.map { it.label }
        )
        assertEquals(
            com.arshfaris.xflox.security.AppDisguiseMode.CALCULATOR,
            com.arshfaris.xflox.security.AppDisguiseMode.fromId("calculator")
        )
        assertEquals(
            com.arshfaris.xflox.security.AppDisguiseMode.SYSTEM_NOTES,
            com.arshfaris.xflox.security.AppDisguiseMode.fromId("notes")
        )

        // 2. Smart Battery & Data Saver (<20% and not charging)
        assertTrue(com.arshfaris.xflox.security.DeviceBatteryStatus.shouldActivateSmartPowerSave(true, 19, false))
        assertTrue(com.arshfaris.xflox.security.DeviceBatteryStatus.shouldActivateSmartPowerSave(true, 10, false))
        assertFalse(com.arshfaris.xflox.security.DeviceBatteryStatus.shouldActivateSmartPowerSave(true, 20, false))
        assertFalse(com.arshfaris.xflox.security.DeviceBatteryStatus.shouldActivateSmartPowerSave(true, 15, true))
        assertFalse(com.arshfaris.xflox.security.DeviceBatteryStatus.shouldActivateSmartPowerSave(false, 5, false))

        // 3. Encrypted Local Chat Backup AES-256-GCM roundtrip & wrong-passphrase rejection
        val sampleMsg = com.arshfaris.xflox.model.ChatMessage(
            id = "m1",
            senderUid = "u1",
            receiverUid = "u2",
            text = "Secret stealth message",
            reactions = mapOf("u2" to "🔥"),
            pinned = true,
            createdAt = 1700000000000L
        )
        val payload = com.arshfaris.xflox.security.ChatBackupPayload(
            exportedAt = 1700000005000L,
            ownerUid = "u1",
            chats = mapOf("u1_u2" to listOf(sampleMsg))
        )
        val encrypted = com.arshfaris.xflox.security.ChatBackupManager.encryptBackup(payload, "cyber123").getOrThrow()
        assertFalse(String(encrypted).contains("Secret stealth message"))
        val decrypted = com.arshfaris.xflox.security.ChatBackupManager.decryptBackup(encrypted, "cyber123").getOrThrow()
        assertEquals(1, decrypted.totalMessages)
        assertEquals("Secret stealth message", decrypted.chats["u1_u2"]?.first()?.text)
        assertTrue(decrypted.chats["u1_u2"]?.first()?.pinned == true)
        assertTrue(com.arshfaris.xflox.security.ChatBackupManager.decryptBackup(encrypted, "wrongpass").isFailure)

        // 4. DataStore persistence
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = com.arshfaris.xflox.data.UserPreferencesStore(context)
        store.setAppDisguiseModeId("calculator")
        store.setSmartBatterySaverEnabled(true)
        store.recordBackupExport(1700000005000L, 42)
        val saved = store.preferences.first()
        assertEquals("calculator", saved.appDisguiseModeId)
        assertTrue(saved.smartBatterySaverEnabled)
        assertEquals(1700000005000L, saved.lastBackupTimestampMs)
        assertEquals(42, saved.lastBackupMessageCount)
    }

    @Test
    fun typingBubbleEngineSpawnsRisingLoveBubblesAndExpiresCleanly() {
        val t0 = 10_000L
        val burst = com.arshfaris.xflox.ui.components.TypingBubbleEngine.spawnBurst(
            anchorX = 240f,
            anchorY = 600f,
            count = 3,
            nowMs = t0,
            random = kotlin.random.Random(7)
        )
        assertEquals(3, burst.size)
        burst.forEach { p ->
            assertTrue(p.kind.glyph.isNotBlank())
            assertTrue(com.arshfaris.xflox.ui.components.TypingBubbleEngine.isAlive(p, t0 + 100L))
            val startPos = com.arshfaris.xflox.ui.components.TypingBubbleEngine.positionAt(p, t0, density = 2f)
            val laterPos = com.arshfaris.xflox.ui.components.TypingBubbleEngine.positionAt(p, t0 + 500L, density = 2f)
            // Bubbles float upward so Y decreases over time
            assertTrue(laterPos.y < startPos.y)
            assertFalse(com.arshfaris.xflox.ui.components.TypingBubbleEngine.isAlive(p, t0 + p.lifeMs + 50L))
        }
    }

    @Test
    fun ownerPickupTouchAndNotificationPrivacySyncWork() = runBlocking {
        val evaluator = com.arshfaris.xflox.security.OwnerPickupTouchEvaluator(
            touchGraceMs = 3_000L,
            pickupLinearThresholdMs2 = 2.2f,
            pickupCooldownMs = 1_200L
        )
        // Starts requiring owner verification
        assertTrue(evaluator.isVerificationRequired())
        evaluator.markOwnerVerified(1_000L)
        assertFalse(evaluator.isVerificationRequired())

        // Touch shortly after verification stays unlocked; after grace period triggers verification
        assertFalse(evaluator.onTouchDetected(2_200L))
        assertTrue(evaluator.onTouchDetected(4_100L))
        assertTrue(evaluator.isVerificationRequired())

        // Pickup linear acceleration spike triggers fresh owner verification
        evaluator.markOwnerVerified(10_000L)
        assertFalse(evaluator.onLinearAcceleration(0.2f, 0.3f, 0.1f, 12_000L))
        assertTrue(evaluator.onLinearAcceleration(2.6f, 0.8f, 0.4f, 12_500L))
        assertTrue(evaluator.isVerificationRequired())

        // Notification privacy sync reflects owner shield + touch/notification preference
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = com.arshfaris.xflox.data.UserPreferencesStore(context)
        store.setOwnerChatShieldEnabled(true)
        store.setOwnerAutoLockOnTouchAndNotification(true)
        assertTrue(store.preferences.first().ownerAutoLockOnTouchAndNotification)
        assertTrue(com.arshfaris.xflox.notifications.NotificationHelper.isOwnerNotificationPrivacyActive(context))

        store.setOwnerAutoLockOnTouchAndNotification(false)
        assertFalse(com.arshfaris.xflox.notifications.NotificationHelper.isOwnerNotificationPrivacyActive(context))
    }

    @Test
    fun agoraCallManagerAllowsCameraFlipBeforeAndAfterJoin() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = com.arshfaris.xflox.rtc.AgoraCallManager(context)
        assertTrue(manager.state.value.isFrontCamera)

        // Flip before call joins
        manager.switchCamera()
        assertFalse(manager.state.value.isFrontCamera)

        // Join call and flip again between front & rear
        manager.joinCall(channelName = "test_channel", isVideo = true, localUidSeed = "uid_1")
        assertFalse(manager.state.value.isCameraOff)
        manager.switchCamera()
        assertTrue(manager.state.value.isFrontCamera)
        manager.switchCamera()
        assertFalse(manager.state.value.isFrontCamera)
    }

    @Test
    fun networkDetectionAndDeviceOptimizationProfilesWorkCorrectly() {
        val fiveG = com.arshfaris.xflox.sync.NetworkGenerationTier.fromCapabilitiesAndTelephony(
            hasInternet = true,
            isWifiOrEthernet = false,
            isCellular = true,
            isFiveGNr = true,
            isSlowRadio = false,
            downstreamBandwidthKbps = 120_000
        )
        val fourG = com.arshfaris.xflox.sync.NetworkGenerationTier.fromCapabilitiesAndTelephony(
            hasInternet = true,
            isWifiOrEthernet = false,
            isCellular = true,
            isFiveGNr = false,
            isSlowRadio = false,
            downstreamBandwidthKbps = 18_000
        )
        val slowCell = com.arshfaris.xflox.sync.NetworkGenerationTier.fromCapabilitiesAndTelephony(
            hasInternet = true,
            isWifiOrEthernet = false,
            isCellular = true,
            isFiveGNr = false,
            isSlowRadio = true,
            downstreamBandwidthKbps = 1_500
        )
        val wifi = com.arshfaris.xflox.sync.NetworkGenerationTier.fromCapabilitiesAndTelephony(
            hasInternet = true,
            isWifiOrEthernet = true,
            isCellular = false,
            isFiveGNr = false,
            isSlowRadio = false,
            downstreamBandwidthKbps = 80_000
        )
        val offline = com.arshfaris.xflox.sync.NetworkGenerationTier.fromCapabilitiesAndTelephony(
            hasInternet = false,
            isWifiOrEthernet = false,
            isCellular = false,
            isFiveGNr = false,
            isSlowRadio = false,
            downstreamBandwidthKbps = 0
        )

        assertEquals(com.arshfaris.xflox.sync.NetworkGenerationTier.FIVE_G, fiveG)
        assertEquals(com.arshfaris.xflox.sync.NetworkGenerationTier.FOUR_G, fourG)
        assertEquals(com.arshfaris.xflox.sync.NetworkGenerationTier.SLOW_CELLULAR, slowCell)
        assertEquals(com.arshfaris.xflox.sync.NetworkGenerationTier.WIFI, wifi)
        assertEquals(com.arshfaris.xflox.sync.NetworkGenerationTier.OFFLINE, offline)

        val fourGProfile = com.arshfaris.xflox.sync.StreamingProfile.forTier(fourG)
        assertTrue(fourGProfile.isDataSaverActive)
        assertEquals(850_000, fourGProfile.maxVideoBitrateBps)
        assertEquals(540, fourGProfile.maxVideoWidth)
        assertEquals(960, fourGProfile.maxVideoHeight)
        assertEquals("4G • DATA SAVER", fourGProfile.badgeLabel)

        val fiveGProfile = com.arshfaris.xflox.sync.StreamingProfile.forTier(fiveG)
        assertFalse(fiveGProfile.isDataSaverActive)
        assertEquals(Int.MAX_VALUE, fiveGProfile.maxVideoBitrateBps)
        assertEquals("5G • MAX HD", fiveGProfile.badgeLabel)

        val slowProfile = com.arshfaris.xflox.sync.StreamingProfile.forTier(slowCell)
        assertTrue(slowProfile.isDataSaverActive)
        assertEquals(450_000, slowProfile.maxVideoBitrateBps)

        val rawCloudinary = "https://res.cloudinary.com/demo/video/upload/v12345/reel.mp4"
        assertEquals(
            "https://res.cloudinary.com/demo/video/upload/f_auto,q_auto:eco,w_540/v12345/reel.mp4",
            fourGProfile.optimizeStreamUrl(rawCloudinary)
        )
        assertEquals(
            "https://res.cloudinary.com/demo/video/upload/f_auto,q_auto:eco,w_360/v12345/reel.mp4",
            slowProfile.optimizeStreamUrl(rawCloudinary)
        )
        assertEquals(rawCloudinary, fiveGProfile.optimizeStreamUrl(rawCloudinary))
        val alreadyTransformed =
            "https://res.cloudinary.com/demo/video/upload/f_auto,q_auto:eco,w_540/v12345/reel.mp4"
        assertEquals(
            alreadyTransformed,
            fourGProfile.optimizeStreamUrl(alreadyTransformed)
        )

        val lowTier = com.arshfaris.xflox.media.DevicePerformanceOptimizer.classify(isLowRamDevice = true, memoryClassMb = 256)
        val budgetMemTier = com.arshfaris.xflox.media.DevicePerformanceOptimizer.classify(isLowRamDevice = false, memoryClassMb = 128)
        val balancedTier = com.arshfaris.xflox.media.DevicePerformanceOptimizer.classify(isLowRamDevice = false, memoryClassMb = 256)
        val flagshipTier = com.arshfaris.xflox.media.DevicePerformanceOptimizer.classify(isLowRamDevice = false, memoryClassMb = 512)

        assertEquals(com.arshfaris.xflox.media.DevicePerformanceTier.LOW_BUDGET, lowTier)
        assertEquals(com.arshfaris.xflox.media.DevicePerformanceTier.LOW_BUDGET, budgetMemTier)
        assertEquals(com.arshfaris.xflox.media.DevicePerformanceTier.BALANCED, balancedTier)
        assertEquals(com.arshfaris.xflox.media.DevicePerformanceTier.FLAGSHIP, flagshipTier)

        assertEquals(1, com.arshfaris.xflox.media.DevicePerformanceOptimizer.maxPreloadReels(lowTier, fiveG))
        assertEquals(1, com.arshfaris.xflox.media.DevicePerformanceOptimizer.maxPreloadReels(flagshipTier, fourG))
        assertEquals(1, com.arshfaris.xflox.media.DevicePerformanceOptimizer.maxPreloadReels(flagshipTier, slowCell))
        assertEquals(2, com.arshfaris.xflox.media.DevicePerformanceOptimizer.maxPreloadReels(flagshipTier, fiveG))
        assertEquals(2, com.arshfaris.xflox.media.DevicePerformanceOptimizer.maxPreloadReels(balancedTier, wifi))

        // Verify strict player pool decoder caps and memory-tier cache limits
        assertEquals(2, com.arshfaris.xflox.media.ReelsPlayerPool.maxVideoPlayers(lowTier))
        assertEquals(3, com.arshfaris.xflox.media.ReelsPlayerPool.maxVideoPlayers(balancedTier))
        assertEquals(3, com.arshfaris.xflox.media.ReelsPlayerPool.maxVideoPlayers(flagshipTier))
        assertEquals(1, com.arshfaris.xflox.media.ReelsPlayerPool.maxAudioPlayers(lowTier))
        assertEquals(2, com.arshfaris.xflox.media.ReelsPlayerPool.maxAudioPlayers(flagshipTier))
        assertTrue(
            com.arshfaris.xflox.media.DevicePerformanceOptimizer.coilMemoryCachePercent(lowTier) <
                com.arshfaris.xflox.media.DevicePerformanceOptimizer.coilMemoryCachePercent(flagshipTier)
        )
        assertTrue(
            com.arshfaris.xflox.media.DevicePerformanceOptimizer.coilDiskCacheBytes(lowTier) <
                com.arshfaris.xflox.media.DevicePerformanceOptimizer.coilDiskCacheBytes(flagshipTier)
        )
    }

    @Test
    fun xVlogsOfflineCacheAndWhatsAppSplitterWorkCorrectly() {
        // Offline prefetch MUST run ONLY on 5G or Wi-Fi (strictly paused on 4G/3G/Offline)
        assertTrue(
            com.arshfaris.xflox.media.ReelsOfflineCacheManager.canPrefetchOnTier(
                com.arshfaris.xflox.sync.NetworkGenerationTier.FIVE_G
            )
        )
        assertTrue(
            com.arshfaris.xflox.media.ReelsOfflineCacheManager.canPrefetchOnTier(
                com.arshfaris.xflox.sync.NetworkGenerationTier.WIFI
            )
        )
        assertFalse(
            com.arshfaris.xflox.media.ReelsOfflineCacheManager.canPrefetchOnTier(
                com.arshfaris.xflox.sync.NetworkGenerationTier.FOUR_G
            )
        )
        assertFalse(
            com.arshfaris.xflox.media.ReelsOfflineCacheManager.canPrefetchOnTier(
                com.arshfaris.xflox.sync.NetworkGenerationTier.SLOW_CELLULAR
            )
        )
        assertFalse(
            com.arshfaris.xflox.media.ReelsOfflineCacheManager.canPrefetchOnTier(
                com.arshfaris.xflox.sync.NetworkGenerationTier.OFFLINE
            )
        )

        // Exact offline badge label
        assertEquals(
            "Offline Mode • 24 Reels Left",
            com.arshfaris.xflox.media.ReelsOfflineCacheManager.offlineBadgeLabel(24)
        )

        // Strict FIFO 100-Reels eviction
        val urls = (1..105).map { "https://example.com/reel_$it.mp4" }
        val (retained, evicted) = com.arshfaris.xflox.media.ReelsOfflineCacheManager.applyFifoLimit(urls, 100)
        assertEquals(100, retained.size)
        assertEquals(5, evicted.size)
        assertEquals("https://example.com/reel_1.mp4", evicted.first())
        assertEquals("https://example.com/reel_6.mp4", retained.first())
        assertEquals("https://example.com/reel_105.mp4", retained.last())

        // WhatsApp Status 30s splitter
        val shortClip = com.arshfaris.xflox.media.WhatsAppStatusExporter.computeStatusSegmentRangesMs(22_000L)
        assertEquals(listOf(0L..22_000L), shortClip)

        val longClip = com.arshfaris.xflox.media.WhatsAppStatusExporter.computeStatusSegmentRangesMs(75_000L)
        assertEquals(listOf(0L..30_000L, 30_000L..60_000L, 60_000L..75_000L), longClip)

        // Avoids tiny <1.5s stub segment
        val tinyTail = com.arshfaris.xflox.media.WhatsAppStatusExporter.computeStatusSegmentRangesMs(31_000L)
        assertEquals(listOf(0L..31_000L), tinyTail)
        assertEquals("X Flox", com.arshfaris.xflox.media.WhatsAppStatusExporter.WATERMARK_LABEL)
    }

    @Test
    fun twinCloneAndGreenScreenMathWorkCorrectly() {
        val (left, right) = com.arshfaris.xflox.camera.TwinCloneCompositor.computeTwinHalfRects(
            width = 720,
            height = 1280,
            layout = com.arshfaris.xflox.camera.TwinSplitLayout.SIDE_BY_SIDE
        )
        assertEquals(0, left.left)
        assertEquals(360, left.right)
        assertEquals(1280, left.height)
        assertEquals(360, right.left)
        assertEquals(720, right.right)

        val (top, bottom) = com.arshfaris.xflox.camera.TwinCloneCompositor.computeTwinHalfRects(
            width = 720,
            height = 1280,
            layout = com.arshfaris.xflox.camera.TwinSplitLayout.TOP_BOTTOM
        )
        assertEquals(0, top.top)
        assertEquals(640, top.bottom)
        assertEquals(720, top.width)
        assertEquals(640, bottom.top)
        assertEquals(1280, bottom.bottom)

        val fgWhite = android.graphics.Color.argb(255, 255, 255, 255)
        val bgBlack = android.graphics.Color.argb(255, 0, 0, 0)
        assertEquals(
            bgBlack,
            com.arshfaris.xflox.camera.AiGreenScreenEngine.blendForegroundBackground(fgWhite, bgBlack, 0.1f)
        )
        assertEquals(
            fgWhite,
            com.arshfaris.xflox.camera.AiGreenScreenEngine.blendForegroundBackground(fgWhite, bgBlack, 0.95f)
        )
        val mid = com.arshfaris.xflox.camera.AiGreenScreenEngine.blendForegroundBackground(fgWhite, bgBlack, 0.5f)
        assertTrue(android.graphics.Color.red(mid) in 80..170)
    }

    @Test
    fun beatSyncAndEmojiRainConfigsWorkCorrectly() {
        // 120 BPM => 500ms beat => 2 beats/clip = 1000ms per clip
        val segs120 = com.arshfaris.xflox.camera.BeatSyncVideoMaker.computeBeatSegments(
            clipCount = 4,
            bpm = 120,
            beatsPerClip = 2
        )
        assertEquals(4, segs120.size)
        assertEquals(0L until 1000L, segs120[0])
        assertEquals(1000L until 2000L, segs120[1])
        assertEquals(3000L until 4000L, segs120[3])

        // 96 BPM => 625ms beat => 2 beats/clip = 1250ms per clip
        val segs96 = com.arshfaris.xflox.camera.BeatSyncVideoMaker.computeBeatSegments(
            clipCount = 2,
            bpm = 96,
            beatsPerClip = 2
        )
        assertEquals(2, segs96.size)
        assertEquals(0L until 1250L, segs96[0])
        assertEquals(1250L until 2500L, segs96[1])

        // Caps strictly at maxTotalMs
        val capped = com.arshfaris.xflox.camera.BeatSyncVideoMaker.computeBeatSegments(
            clipCount = 20,
            bpm = 96,
            beatsPerClip = 2,
            maxTotalMs = 5_000L
        )
        assertEquals(5_000L, capped.last().last + 1L)

        // Beat zoom pulse stays within subtle 1.0f..1.07f range
        val pulseAtOnset = com.arshfaris.xflox.camera.BeatSyncVideoMaker.computeBeatPulseScale(0L, 120)
        val pulseAtPeak = com.arshfaris.xflox.camera.BeatSyncVideoMaker.computeBeatPulseScale(125L, 120)
        assertTrue(pulseAtOnset in 1.0f..1.07f)
        assertTrue(pulseAtPeak > pulseAtOnset && pulseAtPeak <= 1.07f)

        // Emoji Rain caps particles cleanly for low-RAM budget devices
        assertEquals(
            18,
            com.arshfaris.xflox.ui.components.EmojiRainConfig.particleCount(isLowRamDevice = true)
        )
        assertEquals(
            28,
            com.arshfaris.xflox.ui.components.EmojiRainConfig.particleCount(isLowRamDevice = false)
        )
    }

    @Test
    fun threeServiceBackendArchitectureLinksProperly() {
        val rawCloudinaryImg = "https://res.cloudinary.com/demo/image/upload/v12345/avatar.jpg"
        val fourGProfile = com.arshfaris.xflox.sync.StreamingProfile.forTier(
            com.arshfaris.xflox.sync.NetworkGenerationTier.FOUR_G
        )
        val fiveGProfile = com.arshfaris.xflox.sync.StreamingProfile.forTier(
            com.arshfaris.xflox.sync.NetworkGenerationTier.FIVE_G
        )
        assertEquals(
            "https://res.cloudinary.com/demo/image/upload/f_auto,q_auto:eco,w_720/v12345/avatar.jpg",
            fourGProfile.optimizeImageUrl(rawCloudinaryImg)
        )
        assertEquals(rawCloudinaryImg, fiveGProfile.optimizeImageUrl(rawCloudinaryImg))

        val sbUid = "sb-550e8400-e29b-41d4-a716-446655440000"
        val reel = com.arshfaris.xflox.model.ReelItem(
            id = "reel_1",
            authorUid = "fb_bridge_uid",
            supabaseUserId = sbUid,
            videoUrl = "https://res.cloudinary.com/demo/video/upload/v1/reel.mp4",
            likes = mapOf(sbUid to true)
        )
        assertEquals(sbUid, reel.supabaseUserId)
        assertTrue(sbUid in reel.likes)

        val comment = com.arshfaris.xflox.model.ReelComment(
            id = "c1",
            reelId = "reel_1",
            authorUid = "fb_bridge_uid",
            supabaseUserId = sbUid,
            text = "Awesome reel!"
        )
        assertEquals(sbUid, comment.supabaseUserId)
        assertEquals("reel_1", comment.reelId)
    }

    @Test
    fun parseMyAppsJsonPayloadParsesDynamicAppListings() {
        val sampleJson = """
            {
              "apps": [
                {
                  "id": "xflox_pro",
                  "name": "X Flox Studio",
                  "tagline": "Pro Creator Editor",
                  "version_name": "2.1.0",
                  "file_size": "28.4 MB",
                  "category": "Video",
                  "rating_label": "4.9",
                  "apk_url": "https://example.com/studio.apk",
                  "package_name": "com.arshfaris.studio",
                  "screenshot_urls": ["https://example.com/s1.jpg", "https://example.com/s2.jpg"]
                }
              ]
            }
        """.trimIndent()
        val parsed = com.arshfaris.xflox.data.XfloxRepository.parseMyAppsJsonPayload(sampleJson)
        assertEquals(1, parsed.size)
        assertEquals("X Flox Studio", parsed.first().name)
        assertEquals("2.1.0", parsed.first().versionName)
        assertEquals("https://example.com/studio.apk", parsed.first().apkUrl)
        assertEquals(2, parsed.first().screenshotUrls.size)
    }
}
