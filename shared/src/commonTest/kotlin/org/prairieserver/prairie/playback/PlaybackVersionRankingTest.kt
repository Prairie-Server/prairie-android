package org.prairieserver.prairie.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.prairieserver.prairie.model.catalog.FileVersion
import org.prairieserver.prairie.model.catalog.LeafItemUserData
import org.prairieserver.prairie.model.catalog.PlaybackEdition
import org.prairieserver.prairie.model.catalog.playbackEditions

class PlaybackVersionRankingTest {
    private fun file(id: Int, resolution: String?) = FileVersion(id, resolution = resolution)

    @Test fun resolutionNamesAndAliasesRankByHeight() {
        assertEquals(4320, playbackResolutionRank("8K"))
        assertEquals(2160, playbackResolutionRank("UHD"))
        assertEquals(1440, playbackResolutionRank("qhd"))
        assertEquals(1080, playbackResolutionRank("fhd"))
        assertEquals(720, playbackResolutionRank("hd"))
        assertEquals(576, playbackResolutionRank("pal 576"))
        assertEquals(480, playbackResolutionRank("sd"))
        assertEquals(1080, playbackResolutionRank(" 1080p "))
        assertEquals(0, playbackResolutionRank("mystery"))
        assertEquals(0, playbackResolutionRank(null))
    }

    @Test fun playbackStartPicksByCapAndFallsBackToTheClosestFile() {
        val files = listOf(file(1, "2160p"), file(2, "1080p"), file(3, "720p"), file(4, null))
        assertEquals(1, selectPlaybackVersion(files, null, null).fileId)
        assertEquals(2, selectPlaybackVersion(files, null, "1080p").fileId)
        assertEquals(1, selectPlaybackVersion(files, 99, "not-a-quality").fileId)
        assertEquals(3, selectPlaybackVersion(files, 3, "480p").fileId)
        assertEquals(3, selectPlaybackVersion(files.drop(2), null, "480p").fileId)
        assertEquals(4, selectPlaybackVersion(listOf(file(4, null), file(5, "")), null, "1080p").fileId)
    }

    @Test fun autoInAnEditionCapsAtTheQualityAndFallsBackToTheClosest() {
        val files = listOf(file(1, "2160p"), file(2, "1080p"), file(3, "720p"), file(4, null))
        val edition: PlaybackEdition = playbackEditions(files).first()
        assertEquals(1, edition.autoVersion(null).fileId)
        assertEquals(1, edition.autoVersion("4k").fileId)
        assertEquals(2, edition.autoVersion("1080p").fileId)
        assertEquals(3, edition.autoVersion("720p").fileId)
        val high = playbackEditions(listOf(file(7, "2160p"), file(8, null))).first()
        assertEquals(7, high.autoVersion("480p").fileId)
        val unknownOnly = playbackEditions(listOf(file(9, null))).first()
        assertEquals(9, unknownOnly.autoVersion("1080p").fileId)
    }

    @Test fun detailPlayStartsTheDisplayedFileUnlessItIsTheLastPlayedAutoFile() {
        val shown = file(5, "1080p")
        assertEquals(5, detailPlaybackFileId(shown, pinned = true, tracksPicked = false, lastFileId = 5))
        assertEquals(5, detailPlaybackFileId(shown, pinned = false, tracksPicked = true, lastFileId = 5))
        assertEquals(5, detailPlaybackFileId(shown, pinned = false, tracksPicked = false, lastFileId = 6))
        assertEquals(null, detailPlaybackFileId(shown, pinned = false, tracksPicked = false, lastFileId = 5))
        assertEquals(null, detailPlaybackFileId(null, pinned = true, tracksPicked = true, lastFileId = null))
    }

    @Test fun onlyASavedPositionAboveZeroIsAResumePoint() {
        val none: LeafItemUserData? = null
        assertFalse(none.hasResumePoint)
        assertFalse(LeafItemUserData(played = true).hasResumePoint)
        assertFalse(LeafItemUserData(positionSeconds = 0.0).hasResumePoint)
        assertTrue(LeafItemUserData(positionSeconds = 12.5).hasResumePoint)
    }
}
