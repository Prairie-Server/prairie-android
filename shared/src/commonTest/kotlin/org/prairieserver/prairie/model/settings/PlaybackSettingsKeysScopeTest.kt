package org.prairieserver.prairie.model.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackSettingsKeysScopeTest {
    @Test fun pairedKeysShareOneDeviceOverrideGroup() {
        assertEquals(
            listOf(PlaybackSettingsKeys.IntroSkipMode, PlaybackSettingsKeys.AutoSkipIntro),
            PlaybackSettingsKeys.deviceOverrideGroup(PlaybackSettingsKeys.AutoSkipIntro),
        )
        assertEquals(listOf("other.key"), PlaybackSettingsKeys.deviceOverrideGroup("other.key"))
    }

    @Test fun aDeviceOverrideOfAnyKeyInTheGroupCounts() {
        val overrides = setOf(PlaybackSettingsKeys.IntroSkipMode)
        assertTrue(PlaybackSettingsKeys.hasDeviceOverride(overrides, PlaybackSettingsKeys.AutoSkipIntro))
        assertFalse(PlaybackSettingsKeys.hasDeviceOverride(overrides, PlaybackSettingsKeys.PreferredQuality))
        assertFalse(PlaybackSettingsKeys.hasDeviceOverride(emptySet(), PlaybackSettingsKeys.AutoSkipIntro))
    }

    @Test fun onlySubtitleSyncHasAProfileScopeRevision() {
        assertNull(PlaybackSettingsKeys.profileScopeMinimumRevision(PlaybackSettingsKeys.PreferredQuality))
        assertTrue(PlaybackSettingsKeys.profileScopeMinimumRevision(PlaybackSettingsKeys.SubtitleSyncMs) != null)
    }
}
