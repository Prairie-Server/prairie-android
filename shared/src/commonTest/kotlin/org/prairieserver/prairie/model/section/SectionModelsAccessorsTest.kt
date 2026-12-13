package org.prairieserver.prairie.model.section

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.prairieserver.prairie.model.catalog.CastMember
import org.prairieserver.prairie.model.catalog.CrewMember
import org.prairieserver.prairie.model.catalog.QueryRule
import org.prairieserver.prairie.model.catalog.QuerySort

class SectionModelsAccessorsTest {
    private fun section(
        type: String = "recently_added",
        libraryId: String? = null,
        collections: List<SectionCollectionCard> = emptyList(),
    ) = ResolvedSection("s1", type, "Row", libraryId = libraryId, collections = collections)

    @Test fun aSectionReadsItsTypeAndNumericLibraryId() {
        assertEquals("recently_added", section().type)
        assertEquals(7, section(libraryId = "7").libraryIdInt)
        assertNull(section(libraryId = "not-a-number").libraryIdInt)
        assertNull(section().libraryIdInt)
    }

    @Test fun aCollectionRowHasCardsOnlyWhenItHasCollections() {
        val card = SectionCollectionCard(id = "c1", source = SectionCollectionCard.SOURCE_USER, title = "Mine")
        assertTrue(section(COLLECTION_POSTERS_SECTION_TYPE).isCollectionRow)
        assertFalse(section().isCollectionRow)
        assertFalse(section(COLLECTION_POSTERS_SECTION_TYPE).hasCards)
        assertTrue(section(COLLECTION_POSTERS_SECTION_TYPE, collections = listOf(card)).hasCards)
        assertFalse(section().hasCards)
    }

    @Test fun collectionCardsAreOpenableOnlyWithAKnownSourceAndLibrary() {
        val user = SectionCollectionCard(id = "c1", source = SectionCollectionCard.SOURCE_USER, title = "Mine", creatorProfileId = "p1")
        val library = SectionCollectionCard(id = "c2", source = SectionCollectionCard.SOURCE_LIBRARY, libraryId = "3")
        assertTrue(user.isUserCollection)
        assertEquals("user:c1", user.rowKey)
        assertTrue(user.isOpenable)
        assertEquals(3, library.libraryIdInt)
        assertTrue(library.isOpenable)
        assertFalse(library.copy(libraryId = null).isOpenable)
        assertFalse(user.copy(id = " ").isOpenable)
        assertFalse(user.copy(source = "other").isOpenable)
        assertEquals("user_collections", user.toLibraryCollection().kind)
        assertEquals("regular", library.toLibraryCollection().kind)
    }

    @Test fun homeLayoutAndSectionResponsesHoldTheirRows() {
        val row = HomeLayoutRow("r1", "recently_added")
        assertEquals("r1", row.id)
        assertEquals("recently_added", row.sectionType)
        assertTrue(SectionsResponse().sections.isEmpty())
        assertEquals(1, SectionsResponse(listOf(section())).sections.size)
    }

    @Test fun catalogQueryAndCreditModelsKeepTheirDefaults() {
        assertEquals("asc", QuerySort("title").order)
        assertNull(QueryRule("genre", "eq").value)
        assertEquals(0, CastMember("A").order)
        assertNull(CrewMember("B").job)
    }
}
