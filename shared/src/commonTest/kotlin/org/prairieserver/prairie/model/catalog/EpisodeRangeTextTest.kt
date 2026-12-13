package org.prairieserver.prairie.model.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.prairieserver.prairie.common.i18n.SharedPlural
import org.prairieserver.prairie.common.i18n.SharedString
import org.prairieserver.prairie.common.i18n.UiText

class EpisodeRangeTextTest {
    private fun anchor(title: String? = " Part One ") = EpisodeListItem(
        contentId = "e15",
        seasonNumber = 12,
        episodeNumber = 15,
        title = title,
        episodeNumberEnd = 16,
        spannedEpisodes = listOf(SpannedEpisode("e16", 16, "Part Two", null)),
    )

    @Test fun rowIdForPrefersTheRowsOwnIdThenItsAnchorThenTheIdItself() {
        val rows = listOf(anchor())
        assertEquals("e15", EpisodeRange.rowIdFor(rows, "e15"))
        assertEquals("e15", EpisodeRange.rowIdFor(rows, "e16"))
        assertEquals("e99", EpisodeRange.rowIdFor(rows, "e99"))
        assertNull(EpisodeRange.rowIdFor(rows, null))
    }

    @Test fun spokenRangeNamesSeasonAndBothEpisodes() {
        val expected = UiText.Key(
            SharedString.EpisodeRangeSpoken,
            listOf(UiText.Number(12), UiText.Number(15), UiText.Number(16)),
        )
        assertEquals(expected, EpisodeRange.spoken(12, 15, 16))
        assertEquals(expected, EpisodeRange.spoken(anchor()))
        assertNull(EpisodeRange.spoken(EpisodeListItem(contentId = "e1", seasonNumber = 1, episodeNumber = 1)))
    }

    @Test fun countAndPartCodesAreBuiltFromTheirKeys() {
        assertEquals(UiText.Plural(SharedPlural.EpisodeRangeCount, 2), EpisodeRange.countText(2))
        assertEquals(
            UiText.Key(SharedString.EpisodePartCode, listOf(UiText.Raw("5"))),
            EpisodeRange.partCode(5),
        )
    }

    @Test fun partSpokenIsolatesATrimmedTitleAndLeavesAMissingOneEmpty() {
        val titled = EpisodeRange.partSpoken(EpisodeRange.Part("e5", 5, " Three ", null))
        assertEquals(
            UiText.Key(SharedString.EpisodePartSpoken, listOf(UiText.Number(5), "\u2068Three\u2069")),
            titled,
        )
        val untitled = EpisodeRange.partSpoken(EpisodeRange.Part("e6", 6, null, null)) as UiText.Key
        assertEquals("", untitled.args[1])
    }

    @Test fun partOfLinksToTheAnchorWithEitherACodeOrASpokenRange() {
        val written = EpisodeRange.partOf(anchor()) as UiText.Key
        assertEquals(SharedString.EpisodePartOf, written.key)
        assertEquals(EpisodeLabel.code(12, 15, EpisodeCodeStyle.Dotted, 16), written.args[0])
        assertEquals("\u2068Part One\u2069", written.args[1])

        val spoken = EpisodeRange.partOf(anchor(title = null), spoken = true) as UiText.Key
        assertEquals(EpisodeRange.spoken(12, 15, 16), spoken.args[0])
        assertEquals("", spoken.args[1])
    }
}
