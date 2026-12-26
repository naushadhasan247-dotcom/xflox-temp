package com.arshfaris.xflox

import com.arshfaris.xflox.ai.XaiSupportService
import com.arshfaris.xflox.camera.GreenScreenMode
import com.arshfaris.xflox.model.AppUpdateConfig
import com.arshfaris.xflox.model.SelfDestructOption
import com.arshfaris.xflox.model.XaiUsageQuota
import com.arshfaris.xflox.model.computeChatId
import com.arshfaris.xflox.ui.components.ReelsVoiceAction
import com.arshfaris.xflox.ui.components.parseReelsVoiceCommand
import com.arshfaris.xflox.ui.screens.CameraFrameQuality
import com.arshfaris.xflox.ui.screens.analyzeCameraPixels
import com.arshfaris.xflox.update.AutoUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun deterministicChatIdIsSymmetric() {
        assertEquals(computeChatId("alice", "bob"), computeChatId("bob", "alice"))
    }

    @Test
    fun selfDestructLookupMatchesDurations() {
        assertEquals(SelfDestructOption.TEN_SECONDS, SelfDestructOption.fromSeconds(10L))
        assertEquals(SelfDestructOption.ONE_MINUTE, SelfDestructOption.fromSeconds(60L))
        assertEquals(SelfDestructOption.TWENTY_FOUR_HOURS, SelfDestructOption.fromSeconds(86400L))
        assertEquals(SelfDestructOption.OFF, SelfDestructOption.fromSeconds(0L))
    }

    @Test
    fun reelsVoiceCommandParserRecognizesHindiAndEnglishCommands() {
        assertEquals(ReelsVoiceAction.NEXT, parseReelsVoiceCommand(listOf("next reel")))
        assertEquals(ReelsVoiceAction.NEXT, parseReelsVoiceCommand(listOf("reels upar karo")))
        assertEquals(ReelsVoiceAction.NEXT, parseReelsVoiceCommand(listOf("रील ऊपर")))
        assertEquals(ReelsVoiceAction.PREV, parseReelsVoiceCommand(listOf("back reel")))
        assertEquals(ReelsVoiceAction.PREV, parseReelsVoiceCommand(listOf("piche")))
        assertEquals(ReelsVoiceAction.PREV, parseReelsVoiceCommand(listOf("बैक")))
        assertEquals(ReelsVoiceAction.PAUSE, parseReelsVoiceCommand(listOf("ruko")))
        assertEquals(ReelsVoiceAction.PLAY, parseReelsVoiceCommand(listOf("chalu")))
        assertNull(parseReelsVoiceCommand(listOf("hello how are you")))
    }

    @Test
    fun compareSemVerHandlesPrefixesAndLengths() {
        assertTrue(AppUpdateConfig.compareSemVer("v1.0.2", "1.0") > 0)
        assertTrue(AppUpdateConfig.compareSemVer("1.2", "1.1.9") > 0)
        assertEquals(0, AppUpdateConfig.compareSemVer("v1.0.0", "1.0"))
        assertTrue(AppUpdateConfig.compareSemVer("1.0.1", "1.1.0") < 0)
    }

    @Test
    fun updateUrlValidationRequiresHttps() {
        assertTrue(AutoUpdateManager.isSafeHttpsUrl("https://github.com/arshfaris/xflox/releases/download/v1.0.2/app.apk"))
        assertTrue(AutoUpdateManager.isDirectApkUrl("https://github.com/arshfaris/xflox/releases/download/v1.0.2/app.apk"))
        assertFalse(AutoUpdateManager.isSafeHttpsUrl("http://insecure.example.com/app.apk"))
        assertFalse(AutoUpdateManager.isSafeHttpsUrl("javascript:alert(1)"))
    }

    @Test
    fun appConfigTreatsPlaceholderKeysAsUnconfigured() {
        assertFalse(com.arshfaris.xflox.config.AppConfig.isAdminEmail("regular@gmail.com"))
        assertFalse(com.arshfaris.xflox.config.AppConfig.isAdminEmail(""))
        assertFalse(com.arshfaris.xflox.config.AppConfig.isAdminEmail(null))
    }

    @Test
    fun analyzeCameraPixelsDetectsEmulatorYellowGreenBlocksAndBars() {
        // Blank uniform frame
        val blank = analyzeCameraPixels(200, 300, strictEmulatorChecks = true) { _, _ -> 0xFF101010.toInt() }
        assertEquals(CameraFrameQuality.BLANK_OR_PENDING, blank)

        // Yellow/green emulator synthetic block pattern (2x2 quadrants)
        val yellowGreenBlocks = analyzeCameraPixels(200, 300, strictEmulatorChecks = true) { x, y ->
            when {
                x < 100 && y < 150 -> 0xFFE8E230.toInt() // Yellow block
                x >= 100 && y < 150 -> 0xFF28B84A.toInt() // Green block
                x < 100 && y >= 150 -> 0xFF202020.toInt() // Dark block
                else -> 0xFFE6E6E6.toInt() // Light grey block
            }
        }
        assertEquals(CameraFrameQuality.SYNTHETIC_PATTERN, yellowGreenBlocks)

        // Classic vertical SMPTE color bars
        val bars = intArrayOf(
            0xFFEBEBEB.toInt(), 0xFFEBEB00.toInt(), 0xFF00EBEB.toInt(),
            0xFF00EB00.toInt(), 0xFFEB00EB.toInt(), 0xFFEB0000.toInt(), 0xFF0000EB.toInt()
        )
        val smpte = analyzeCameraPixels(280, 400, strictEmulatorChecks = false) { x, _ ->
            bars[(x * bars.size / 280).coerceIn(0, bars.lastIndex)]
        }
        assertEquals(CameraFrameQuality.SYNTHETIC_PATTERN, smpte)

        // Realistic textured scene with continuous gradient + sensor grain
        val realScene = analyzeCameraPixels(240, 320, strictEmulatorChecks = true) { x, y ->
            val noise = ((x * 37 + y * 17) % 19) - 9
            val r = (95 + x / 4 + y / 8 + noise).coerceIn(0, 255)
            val g = (82 + x / 5 + y / 7 - noise / 2).coerceIn(0, 255)
            val b = (76 + x / 6 + y / 6 + noise / 2).coerceIn(0, 255)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        assertEquals(CameraFrameQuality.REAL_SCENE, realScene)
    }

    @Test
    fun xaiEnforcesOwnerIdentityAndOriginRules() {
        assertEquals(
            "Fazil Arsh Faris",
            XaiSupportService.matchOwnerIdentityReply("Who is the owner of this app?")
        )
        assertEquals(
            "Fazil Arsh Faris",
            XaiSupportService.matchOwnerIdentityReply("Who built this AI assistant?")
        )
        assertEquals(
            "He is from both Jharkhand and Mumbai, India.",
            XaiSupportService.matchOwnerIdentityReply("Where is he from?")
        )
        assertNull(XaiSupportService.matchOwnerIdentityReply("How do I write a Kotlin coroutine?"))
    }

    @Test
    fun xaiQuotaEnforcesFivePhotosAndTwoVideosBeforeAdReward() {
        val fresh = XaiUsageQuota()
        assertEquals(5, fresh.freePhotosRemaining)
        assertEquals(2, fresh.freeVideosRemaining)
        assertTrue(fresh.canGeneratePhoto)
        assertTrue(fresh.canGenerateVideo)

        val exhausted = XaiUsageQuota(freePhotosUsed = 5, freeVideosUsed = 2)
        assertEquals(0, exhausted.freePhotosRemaining)
        assertEquals(0, exhausted.freeVideosRemaining)
        assertFalse(exhausted.canGeneratePhoto)
        assertFalse(exhausted.canGenerateVideo)

        val unlockedByAd = exhausted.copy(extraPhotoCredits = 1, extraVideoCredits = 1)
        assertTrue(unlockedByAd.canGeneratePhoto)
        assertTrue(unlockedByAd.canGenerateVideo)
    }

    @Test
    fun virtualBackgroundPresetsIncludeDubaiGardenAndBeach() {
        assertTrue(GreenScreenMode.DUBAI_BURJ.isBuiltIn)
        assertTrue(GreenScreenMode.LUSH_GARDEN.isBuiltIn)
        assertTrue(GreenScreenMode.TRAVEL_BEACH.isBuiltIn)
        assertFalse(GreenScreenMode.OFF.isBuiltIn)
    }

    @Test
    fun geminiModelFallbackChainFollowsExactPriorityOrder() {
        assertEquals(
            listOf(
                "gemini-helium",
                "gemini-hydrogen",
                "gemini-3.8-flash",
                "gemini-3.5-flash-lite"
            ),
            XaiSupportService.GEMINI_CHAT_MODEL_CHAIN
        )
        assertTrue(XaiSupportService.isModelFallbackHttpStatus(429, "Quota exceeded"))
        assertTrue(XaiSupportService.isModelFallbackHttpStatus(503, "Service unavailable"))
        assertTrue(XaiSupportService.isModelFallbackHttpStatus(504, "Gateway timeout"))
        assertTrue(XaiSupportService.isKeyRejectedHttpError(400, "API key not valid. Please pass a valid API key."))
        assertFalse(XaiSupportService.isModelFallbackHttpStatus(400, "API key not valid. Please pass a valid API key."))
    }

    @Test
    fun appConfigResolvesPrimaryAndBackupGeminiKeysInOrder() {
        val primary = "AIzaSyPrimaryKeyExample1234567890"
        val backup = "AIzaSyBackupKeyExample0987654321"
        assertEquals(
            listOf(primary, backup),
            com.arshfaris.xflox.config.AppConfig.resolveGeminiApiKeys(primary, backup)
        )
        assertEquals(
            listOf(primary),
            com.arshfaris.xflox.config.AppConfig.resolveGeminiApiKeys(primary, "")
        )
        assertEquals(
            listOf(primary),
            com.arshfaris.xflox.config.AppConfig.resolveGeminiApiKeys(primary, "GEMINI_API_KEY_2_DEFAULT_VALUE")
        )
        assertEquals(
            listOf(backup),
            com.arshfaris.xflox.config.AppConfig.resolveGeminiApiKeys("", backup)
        )
    }

    @Test
    fun smartMathEvaluatorHandlesArithmeticPercentagesAndSpokenHindiMath() {
        val evaluator = com.arshfaris.xflox.ui.screens.SmartMathEvaluator
        assertEquals(50.0, evaluator.evaluateExpression("12 + 38") ?: Double.NaN, 0.0001)
        assertEquals(14.0, evaluator.evaluateExpression("2 + 3 * 4") ?: Double.NaN, 0.0001)
        assertEquals(20.0, evaluator.evaluateExpression("(2 + 3) * 4") ?: Double.NaN, 0.0001)
        assertEquals(2950.0, evaluator.evaluateExpression("2500 + 18%") ?: Double.NaN, 0.0001)
        assertEquals(450.0, evaluator.evaluateExpression("2500 ka 18%") ?: Double.NaN, 0.0001)
        assertEquals(110.0, evaluator.evaluateExpression("25 guna 4 plus 10") ?: Double.NaN, 0.0001)
        assertEquals(250.0, evaluator.evaluateExpression("500 divided by 2") ?: Double.NaN, 0.0001)
        assertTrue(evaluator.isComplexWordProblem("12 kilo chawal 65 rupaye kitna hua"))
        assertFalse(evaluator.isComplexWordProblem("250 plus 18 percent"))
        assertEquals("2,950", evaluator.trySolveOffline("2500 + 18%")?.formattedResult)
    }

    @Test
    fun resolveRealCallStatusLabelReflectsRealPeerAndScreenShareState() {
        assertEquals(
            "Sharing Screen",
            com.arshfaris.xflox.ui.screens.resolveRealCallStatusLabel(
                callStatus = "ringing",
                hasRemotePeer = true,
                isJoined = true,
                isScreenSharing = true,
                isVideoActive = true,
                hasCameraPermission = true
            )
        )
        assertEquals(
            "Connected",
            com.arshfaris.xflox.ui.screens.resolveRealCallStatusLabel(
                callStatus = "active",
                hasRemotePeer = true,
                isJoined = true,
                isScreenSharing = false,
                isVideoActive = true,
                hasCameraPermission = true
            )
        )
        assertEquals(
            "Calling",
            com.arshfaris.xflox.ui.screens.resolveRealCallStatusLabel(
                callStatus = "calling",
                hasRemotePeer = false,
                isJoined = false,
                isScreenSharing = false,
                isVideoActive = true,
                hasCameraPermission = true
            )
        )
        assertEquals(
            "Ended",
            com.arshfaris.xflox.ui.screens.resolveRealCallStatusLabel(
                callStatus = "ended",
                hasRemotePeer = true,
                isJoined = true,
                isScreenSharing = false,
                isVideoActive = false,
                hasCameraPermission = true
            )
        )
    }
}

