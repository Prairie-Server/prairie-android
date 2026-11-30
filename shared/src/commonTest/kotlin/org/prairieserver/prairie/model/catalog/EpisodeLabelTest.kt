package org.prairieserver.prairie.model.catalog

import org.prairieserver.prairie.common.i18n.english
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EpisodeLabelTest {
    @Test
    fun airDateLabelsOnlyForDateLabeledSeries() {
        assertTrue(EpisodeLabel.labelsByAirDate("air_date"))
        assertFalse(EpisodeLabel.labelsByAirDate(null))
        assertFalse(EpisodeLabel.labelsByAirDate("number"))
        assertNull(EpisodeLabel.airDate(null, "2026-11-20"))
        assertNull(EpisodeLabel.airDate("air_date", null))
        assertNull(EpisodeLabel.airDate("air_date", "2026-02-30"))
    }

    @Test
    fun englishTextUsesAirDateOrStyledCode() {
        assertEquals("Nov 20, 2026", EpisodeLabel.englishText(2026, 296, "air_date", "2026-11-20"))
        assertEquals("Nov 20, 2026", EpisodeLabel.englishAirDate("air_date", "2026-11-20"))
        assertNull(EpisodeLabel.englishAirDate(null, "2026-11-20"))
        assertEquals("S01E02", EpisodeLabel.englishText(1, 2, null, null))
        assertEquals("S1E2", EpisodeLabel.englishText(1, 2, null, null, EpisodeCodeStyle.Plain))
        assertEquals("S1·E2", EpisodeLabel.englishText(1, 2, null, null, EpisodeCodeStyle.Dotted))
        assertEquals("S1:E2", EpisodeLabel.englishText(1, 2, null, null, EpisodeCodeStyle.Colon))
        assertEquals("S1 · E2", EpisodeLabel.englishText(1, 2, null, null, EpisodeCodeStyle.Spaced))
        assertEquals("S2026E296", EpisodeLabel.englishText(2026, 296, "air_date", null))
    }

    @Test
    fun codeAndTextFallBackToCode() {
        assertEquals("S01E02", EpisodeLabel.code(1, 2).english())
        assertEquals("S01E02", EpisodeLabel.text(1, 2, "air_date", null).english())
    }
}
