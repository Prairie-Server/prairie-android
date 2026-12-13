package org.prairieserver.prairie.common.player.backend

import android.content.Context
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.test.utils.StubPlayer
import androidx.test.core.app.ApplicationProvider
import okhttp3.OkHttpClient
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.prairieserver.prairie.common.player.AudioTrackManager
import org.prairieserver.prairie.common.player.DecodedVideoDynamicRange
import org.prairieserver.prairie.common.player.DecodedVideoDynamicRangeSample
import org.prairieserver.prairie.common.player.DolbyVisionTransformMode
import org.prairieserver.prairie.common.player.MediaAuthSession
import org.prairieserver.prairie.common.player.PlaybackAnalyticsListener
import org.prairieserver.prairie.common.player.PlaybackThroughputMeter
import org.prairieserver.prairie.common.player.PrairieMediaTransformTag
import org.prairieserver.prairie.common.player.PrairiePlayerFactory
import org.prairieserver.prairie.common.player.SubtitleManager
import org.prairieserver.prairie.common.player.audio.DelayAudioProcessor
import org.prairieserver.prairie.common.player.subtitle.SubtitleOffsetHolder
import org.prairieserver.prairie.common.player.video.VideoTrackSelectionCoordinator
import org.prairieserver.prairie.libass.LibassBridge
import org.prairieserver.prairie.network.TokenManagerImpl
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * A screen recreated around a player that kept playing builds a new backend.
 * That backend has to know which mount the player is on, or the player's
 * decoder readings are dropped as belonging to another mount.
 */
@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class Media3VideoPlaybackBackendMountTest {

    private fun backendFor(item: MediaItem?): Media3VideoPlaybackBackend {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tokenManager = TokenManagerImpl()
        val factory = PrairiePlayerFactory(
            context = context,
            tokenManager = tokenManager,
            subtitleManager = SubtitleManager(),
            httpDataSourceFactory = DefaultHttpDataSource.Factory(),
            mediaAuthSession = MediaAuthSession(tokenManager, OkHttpClient()),
            bandwidthMeter = DefaultBandwidthMeter.Builder(context).build(),
            delayProcessor = DelayAudioProcessor(),
            subtitleOffsetHolder = SubtitleOffsetHolder(),
            libassBridge = LibassBridge(false),
            playbackAnalytics = PlaybackAnalyticsListener(),
            throughputMeter = PlaybackThroughputMeter(),
        )
        val player = object : ForwardingPlayer(StubPlayer()) {
            override fun getCurrentMediaItem(): MediaItem? = item
        }
        return Media3VideoPlaybackBackend(factory, AudioTrackManager(), VideoTrackSelectionCoordinator(), player)
    }

    @Test
    fun `a backend for a retained player starts on the mount it is playing`() {
        val item = MediaItem.Builder()
            .setUri("https://example.invalid/video.mkv")
            .setTag(PrairieMediaTransformTag(dolbyVisionMode = DolbyVisionTransformMode.DISABLED, mountInstanceId = 42L))
            .build()

        val backend = backendFor(item)

        assertEquals(42L, backend.activeMountInstanceId)
        val reading = DecodedVideoDynamicRangeSample(42L, DecodedVideoDynamicRange.Hdr10)
        assertEquals(DecodedVideoDynamicRange.Hdr10, reading.rangeFor(backend.activeMountInstanceId))
    }

    @Test
    fun `a backend for an idle or foreign player has no mount`() {
        assertNull(backendFor(null).activeMountInstanceId)
        assertNull(backendFor(MediaItem.fromUri("https://example.invalid/other.mkv")).activeMountInstanceId)
    }
}
