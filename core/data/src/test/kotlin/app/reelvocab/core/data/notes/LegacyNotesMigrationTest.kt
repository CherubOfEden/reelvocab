package app.reelvocab.core.data.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyNotesMigrationTest {
    @Test
    fun emptyList_returnsNoEntitiesOrSkips() {
        val result = legacyNotesToEntities("[]")
        assertTrue(result.entities.isEmpty())
        assertEquals(0, result.validCount)
        assertEquals(0, result.skippedCount)
    }

    @Test
    fun emptyBody_isPreservedAsValidNote() {
        val result = legacyNotesToEntities(
            """[{"id":"n1","title":"Title","body":"","createdAtEpochMs":1234}]""",
        )
        assertEquals(1, result.validCount)
        assertEquals(0, result.skippedCount)
        val note = result.entities.single()
        assertEquals("n1", note.id)
        assertEquals("Title", note.title)
        assertEquals("", note.bodyMd)
        assertEquals(1234L, note.createdAt)
        assertEquals(1234L, note.updatedAt)
        assertFalse(note.pinned)
        assertEquals(0, note.color)
        assertNull(note.folderId)
        assertFalse(note.locked)
    }

    @Test
    fun unicode_isPreserved() {
        val result = legacyNotesToEntities(
            """[{"id":"u1","title":"日本語 café","body":"emoji 🌍 and Ω","createdAtEpochMs":77}]""",
        )
        val note = result.entities.single()
        assertEquals("日本語 café", note.title)
        assertEquals("emoji 🌍 and Ω", note.bodyMd)
    }

    @Test
    fun veryLargeBody_isPreservedWithoutTruncation() {
        val huge = "x".repeat(250_000)
        val result = legacyNotesToEntities(
            """[{"id":"big","title":"Big","body":"$huge","createdAtEpochMs":5}]""",
        )
        assertEquals(1, result.validCount)
        assertEquals(huge, result.entities.single().bodyMd)
    }

    @Test
    fun malformedItemAmongValidOnes_isSkippedAndCounted() {
        val result = legacyNotesToEntities(
            """[
                {"id":"a","title":"A","body":"one","createdAtEpochMs":10},
                {"title":"missing id","body":"x","createdAtEpochMs":20},
                {"id":"b","title":"B","body":"two","createdAtEpochMs":30},
                "not an object"
            ]""",
        )
        assertEquals(listOf("a", "b"), result.entities.map { it.id })
        assertEquals(2, result.validCount)
        assertEquals(2, result.skippedCount)
    }

    @Test
    fun duplicateIds_keepFirstAndCountDuplicatesAsSkipped() {
        val result = legacyNotesToEntities(
            """[
                {"id":"dup","title":"First","body":"1","createdAtEpochMs":10},
                {"id":"dup","title":"Second","body":"2","createdAtEpochMs":20}
            ]""",
        )
        assertEquals(1, result.validCount)
        assertEquals(1, result.skippedCount)
        assertEquals("First", result.entities.single().title)
    }
}
