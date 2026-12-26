package com.arshfaris.xflox

import com.arshfaris.xflox.ui.components.deriveVideoPosterUrl
import com.arshfaris.xflox.ui.components.isRenderableMediaUrl
import com.arshfaris.xflox.ui.screens.resolveRealCallStatusLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatMediaAndCallStateTest {

    @Test
    fun renderableMediaUrl_rejectsBlankAndNullLiteral() {
        assertFalse(isRenderableMediaUrl(null))
        assertFalse(isRenderableMediaUrl(""))
        assertFalse(isRenderableMediaUrl("   "))
        assertFalse(isRenderableMediaUrl("null"))
        assertFalse(isRenderableMediaUrl("NULL"))
        assertFalse(isRenderableMediaUrl("ftp://example.com/file.jpg"))
    }

    @Test
    fun renderableMediaUrl_acceptsSupportedSchemes() {
        assertTrue(isRenderableMediaUrl("https://res.cloudinary.com/demo/image/upload/sample.jpg"))
        assertTrue(isRenderableMediaUrl("http://example.com/photo.png"))
        assertTrue(isRenderableMediaUrl("data:image/jpeg;base64,/9j/4AAQ"))
        assertTrue(isRenderableMediaUrl("content://media/external/images/media/42"))
        assertTrue(isRenderableMediaUrl("file:///data/user/0/app/cache/photo.jpg"))
    }

    @Test
    fun deriveVideoPosterUrl_convertsCloudinaryVideoToJpegPoster() {
        val raw = "https://res.cloudinary.com/xflox/video/upload/v1700/chat_videos/clip.mp4"
        assertEquals(
            "https://res.cloudinary.com/xflox/video/upload/so_0,w_640,q_auto/v1700/chat_videos/clip.jpg",
            deriveVideoPosterUrl(raw)
        )
        assertNull(deriveVideoPosterUrl("https://example.supabase.co/storage/v1/object/public/media/clip.mp4"))
    }

    @Test
    fun resolveRealCallStatusLabel_mapsOnlyRealCallStates() {
        assertEquals(
            "Calling",
            resolveRealCallStatusLabel(
                callStatus = "calling",
                hasRemotePeer = false,
                isJoined = false,
                isScreenSharing = false,
                isVideoActive = true,
                hasCameraPermission = true
            )
        )
        assertEquals(
            "Ringing",
            resolveRealCallStatusLabel(
                callStatus = "ringing",
                hasRemotePeer = false,
                isJoined = false,
                isScreenSharing = false,
                isVideoActive = true,
                hasCameraPermission = true
            )
        )
        assertEquals(
            "Connected",
            resolveRealCallStatusLabel(
                callStatus = "active",
                hasRemotePeer = true,
                isJoined = true,
                isScreenSharing = false,
                isVideoActive = true,
                hasCameraPermission = true
            )
        )
        assertEquals(
            "Ended",
            resolveRealCallStatusLabel(
                callStatus = "ended",
                hasRemotePeer = false,
                isJoined = false,
                isScreenSharing = false,
                isVideoActive = false,
                hasCameraPermission = true
            )
        )
        assertEquals(
            "Camera Permission Needed",
            resolveRealCallStatusLabel(
                callStatus = "calling",
                hasRemotePeer = false,
                isJoined = false,
                isScreenSharing = false,
                isVideoActive = true,
                hasCameraPermission = false
            )
        )
    }
}
