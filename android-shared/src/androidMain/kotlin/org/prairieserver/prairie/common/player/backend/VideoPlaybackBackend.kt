package org.prairieserver.prairie.common.player.backend

import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import org.prairieserver.prairie.common.player.BaseLayerDecoderMismatch
import org.prairieserver.prairie.common.player.VideoPlayerMediaSpec
import org.prairieserver.prairie.common.player.video.VideoPlayerTrackEntry
import org.prairieserver.prairie.model.playback.AudioPassthroughCapabilities
import org.prairieserver.prairie.model.playback.HdrCapabilities
import org.prairieserver.prairie.model.playback.PlayerSubtitleInfo
import org.prairieserver.prairie.model.playback.SubtitleIdentity

@UnstableApi
interface VideoPlaybackBackend {
    val kind: VideoPlaybackBackendKind
    val capabilities: VideoBackendCapabilities
    val player: Player

    /** Process-unique identity of the MediaItem most recently mounted on this backend. */
    val activeMountInstanceId: Long?
        get() = null

    fun mount(
        spec: VideoPlayerMediaSpec,
        startPositionMs: Long = spec.startPositionMs,
        playWhenReady: Boolean = true,
    )

    fun refresh(spec: VideoPlayerMediaSpec)

    /**
     * Emits the mount-tagged decoder mismatch when the mounted plan promised a
     * Dolby Vision Profile 8 base-layer route and the engine opened a decoder
     * that cannot honour it. Null while the promise holds or when the backend
     * has no such check.
     */
    val baseLayerDecoderMismatch: kotlinx.coroutines.flow.StateFlow<BaseLayerDecoderMismatch?>
        get() = kotlinx.coroutines.flow.MutableStateFlow(null)

    /**
     * The dynamic range the video decoder last put out, tagged with its
     * mount; read it through
     * [org.prairieserver.prairie.common.player.DecodedVideoDynamicRangeSample.rangeFor]
     * with [activeMountInstanceId]. Unknown for a backend that cannot tell.
     */
    val decodedDynamicRange: kotlinx.coroutines.flow.StateFlow<org.prairieserver.prairie.common.player.DecodedVideoDynamicRangeSample>
        get() = kotlinx.coroutines.flow.MutableStateFlow(org.prairieserver.prairie.common.player.DecodedVideoDynamicRangeSample.UNKNOWN)

    fun selectSubtitle(track: VideoPlayerTrackEntry?): Boolean

    fun selectMountedSubtitle(
        identity: SubtitleIdentity,
    ): Boolean

    /** Compatibility bridge until every platform adapter publishes typed identity. */
    fun selectMountedSubtitle(
        subtitles: List<PlayerSubtitleInfo>,
        selectedIndex: Int,
    ): Boolean

    fun selectAudioTrack(track: VideoPlayerTrackEntry)

    /**
     * Returns whether presets were actually assigned; false = skipped.
     * [decodedAudioForSpeed]: solo playback runs at a speed other than 1x
     * (see [org.prairieserver.prairie.common.player.PlaybackSpeedAudioPolicy]).
     */
    fun applyTrackSelection(
        audioCaps: AudioPassthroughCapabilities,
        displayHdr: HdrCapabilities = HdrCapabilities(),
        preferredAudioLanguage: String? = null,
        preferredTextLanguage: String? = null,
        hdrEnabled: Boolean = true,
        decodedAudioForSpeed: Boolean = false,
    ): Boolean

    /**
     * After [applyTrackSelection] with `decodedAudioForSpeed`: whether the
     * mounted stream keeps bitstreaming its audio until it mounts again.
     */
    fun needsRemountForDecodedAudio(): Boolean = false

    fun release()
}
