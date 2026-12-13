package org.prairieserver.prairie.model.catalog

import org.prairieserver.prairie.common.i18n.UiText
import org.prairieserver.prairie.common.i18n.english
import org.prairieserver.prairie.model.section.SectionItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EpisodeCardCaptionTest {
    private fun episode(title: String?) =
        EpisodeListItem(contentId = "e1", seasonNumber = 1, episodeNumber = 2, title = title)

    @Test
    fun titleIsZeroPaddedCodeThenTitle() {
        assertEquals("S01E02 · Pilot", EpisodeCardCaption.title(episode(" Pilot ")).english())
        assertEquals("S01E02", EpisodeCardCaption.title(episode("  ")).english())
        assertEquals("S01E02", EpisodeCardCaption.title(episode(null)).english())
        assertEquals(
            "S12E104 · Late",
            EpisodeCardCaption.title(EpisodeListItem(contentId = "e", seasonNumber = 12, episodeNumber = 104, title = "Late")).english(),
        )
    }

    @Test
    fun metadataJoinsAirDateAndRuntime() {
        assertEquals("Feb 18, 2026  ·  52m", EpisodeCardCaption.metadata("Feb 18, 2026", 52)?.english())
        assertEquals("1h 5m", EpisodeCardCaption.metadata(" ", 65)?.english())
        assertEquals("Feb 18, 2026", EpisodeCardCaption.metadata("Feb 18, 2026", 0)?.english())
        assertNull(EpisodeCardCaption.metadata(null, -1))
    }
}

class EpisodeCardCaptionDateLabelTest {
    private fun episode(title: String?, airDate: String?) =
        EpisodeListItem(contentId = "e1", seasonNumber = 1, episodeNumber = 2, title = title, airDate = airDate)

    @Test
    fun dateLabeledSeriesLeadWithTheTitleOrFallBackToTheAirDate() {
        assertEquals(UiText.Raw("Final"), EpisodeCardCaption.title(episode(" Final ", "2026-02-18"), EpisodeLabel.AIR_DATE))
        val dated = EpisodeCardCaption.title(episode(null, "2026-02-18"), EpisodeLabel.AIR_DATE)
        assertEquals<UiText?>(EpisodeLabel.airDate(EpisodeLabel.AIR_DATE, "2026-02-18"), dated)
        val undated = EpisodeCardCaption.title(episode("", null), EpisodeLabel.AIR_DATE)
        assertEquals(EpisodeLabel.code(1, 2), undated)
    }

    @Test
    fun episodeLabelTextUsesTheAirDateOnlyForDateLabeledSeries() {
        val row = episode("Final", "2026-02-18")
        assertEquals<UiText?>(EpisodeLabel.airDate(EpisodeLabel.AIR_DATE, "2026-02-18"), EpisodeLabel.text(row, EpisodeLabel.AIR_DATE))
        assertEquals(EpisodeLabel.code(row), EpisodeLabel.text(row, null))
    }
}

class EpisodeParentArtworkTest {
    @Test
    fun episodesUseSeriesBackdropAndSeasonThenSeriesPoster() {
        val section = SectionItem(
            contentId = "e1", type = "Episode", title = "Pilot",
            seriesBackdropUrl = "/sb.jpg", seriesBackdropThumbhash = "sbh",
            seasonPosterUrl = "/sp.jpg", seasonPosterThumbhash = "sph",
            seriesPosterUrl = "/p.jpg", seriesPosterThumbhash = "ph",
        )
        assertEquals(ArtworkRef("/sb.jpg", "sbh"), section.seriesHeroBackdrop())
        assertEquals(ArtworkRef("/sp.jpg", "sph"), section.parentPoster())
        assertEquals(ArtworkRef("/p.jpg", "ph"), section.copy(seasonPosterUrl = " ").parentPoster())
        assertNull(section.copy(seasonPosterUrl = null, seriesPosterUrl = null).parentPoster())
        assertNull(section.copy(seriesBackdropUrl = "").seriesHeroBackdrop())
        assertNull(section.copy(type = "movie").seriesHeroBackdrop())
        assertNull(section.copy(type = "movie").parentPoster())

        val browse = BrowseItem(contentId = "e1", type = "episode", title = "Pilot", seriesBackdropUrl = "/sb.jpg")
        assertEquals(ArtworkRef("/sb.jpg", null), browse.seriesHeroBackdrop())
        assertNull(browse.copy(type = "series").seriesHeroBackdrop())

        val detail = ItemDetail(
            contentId = "e1", type = "episode", title = "Pilot",
            seriesBackdropUrl = "/sb.jpg", seriesPosterUrl = "/p.jpg",
        )
        assertEquals(ArtworkRef("/sb.jpg", null), detail.seriesHeroBackdrop())
        assertEquals(ArtworkRef("/p.jpg", null), detail.parentPoster())
        assertNull(detail.copy(type = "movie").parentPoster())
    }
}
