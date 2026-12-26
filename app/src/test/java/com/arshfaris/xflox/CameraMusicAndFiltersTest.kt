package com.arshfaris.xflox

import com.arshfaris.xflox.data.OnlineMusicService
import com.arshfaris.xflox.model.ArFaceFilter
import com.arshfaris.xflox.model.CameraFilterPreset
import com.arshfaris.xflox.model.ReelItem
import com.arshfaris.xflox.model.StoryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CameraMusicAndFiltersTest {

    @Test
    fun filters_includeClassicBwAndGoldenHour() {
        val names = CameraFilterPreset.entries.map { it.displayName }
        assertTrue(names.contains("Classic B&W"))
        assertTrue(names.contains("Golden Hour"))
        assertEquals(CameraFilterPreset.CLASSIC_BW, CameraFilterPreset.fromName("Classic B&W"))
        assertEquals(CameraFilterPreset.GOLDEN_HOUR, CameraFilterPreset.fromName("Golden Hour"))
    }

    @Test
    fun arFilters_includeAllRequestedAccessories() {
        val arNames = ArFaceFilter.entries.toSet()
        assertTrue(arNames.contains(ArFaceFilter.AVIATOR_SHADES))
        assertTrue(arNames.contains(ArFaceFilter.CUTE_CAT))
        assertTrue(arNames.contains(ArFaceFilter.NEON_CROWN))
        assertTrue(arNames.contains(ArFaceFilter.PARTY_GLASSES))
        assertTrue(arNames.contains(ArFaceFilter.NEON_MASK))
    }

    @Test
    fun clampTrimWindow_enforces15To30SecondBoundsInsideTrackDuration() {
        val (start1, clip1) = OnlineMusicService.clampTrimWindow(
            startMs = 25_000L,
            clipDurationMs = 15_000L,
            rawDurationMs = 30_000L
        )
        assertEquals(15_000L, start1)
        assertEquals(15_000L, clip1)

        val (start2, clip2) = OnlineMusicService.clampTrimWindow(
            startMs = -500L,
            clipDurationMs = 99_000L,
            rawDurationMs = 120_000L
        )
        assertEquals(0L, start2)
        assertEquals(30_000L, clip2)

        val (start3, clip3) = OnlineMusicService.clampTrimWindow(
            startMs = 45_000L,
            clipDurationMs = 20_000L,
            rawDurationMs = 90_000L
        )
        assertEquals(45_000L, start3)
        assertEquals(20_000L, clip3)
    }

    @Test
    fun parseItunesAndDeezerTracks_extractValidPreviewMetadata() {
        val itunesJson = """
            {"results":[{"trackId":123,"trackName":"Starlight","artistName":"Aria","previewUrl":"https://audio.example/1.m4a","artworkUrl100":"https://img.example/1.jpg"}]}
        """.trimIndent()
        val itunesTracks = OnlineMusicService.parseItunesTracks(itunesJson)
        assertEquals(1, itunesTracks.size)
        assertEquals("Starlight", itunesTracks[0].title)
        assertEquals("Aria", itunesTracks[0].artist)
        assertEquals(30_000L, itunesTracks[0].rawDurationMs)

        val deezerJson = """
            {"data":[{"id":456,"title":"Sunset Beat","preview":"https://cdn.example/dz.mp3","artist":{"name":"DJ Nova"},"album":{"cover_medium":"https://img.example/dz.jpg"}}]}
        """.trimIndent()
        val deezerTracks = OnlineMusicService.parseDeezerTracks(deezerJson)
        assertEquals(1, deezerTracks.size)
        assertEquals("Sunset Beat", deezerTracks[0].title)
        assertEquals("DJ Nova", deezerTracks[0].artist)
        assertEquals("https://cdn.example/dz.mp3", deezerTracks[0].previewUrl)
    }

    @Test
    fun storyAndReelModels_defaultTrimAndViewerFieldsSafely() {
        val story = StoryItem(id = "s1", authorUid = "u1")
        assertEquals(0L, story.musicStartMs)
        assertEquals(30_000L, story.musicDurationMs)
        assertTrue(story.viewers.isEmpty())

        val reel = ReelItem(id = "r1", authorUid = "u1")
        assertEquals(0L, reel.musicStartMs)
        assertEquals(30_000L, reel.musicDurationMs)
        assertEquals("", reel.musicArtworkUrl)
    }
}
