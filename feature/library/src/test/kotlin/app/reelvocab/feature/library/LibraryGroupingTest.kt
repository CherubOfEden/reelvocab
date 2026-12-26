package app.reelvocab.feature.library

import app.reelvocab.core.domain.model.VaultItem
import app.reelvocab.core.domain.model.VaultKind
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryGroupingTest {
    private val zone = ZoneId.of("UTC")

    private fun item(id: String, date: LocalDate, hour: Int = 12): VaultItem = VaultItem(
        id = id,
        uri = "file:///tmp/$id.mp4",
        title = id,
        kind = VaultKind.Video,
        createdAtEpochMs = ZonedDateTime.of(date.atTime(hour, 0), zone).toInstant().toEpochMilli(),
    )

    @Test
    fun groupsTodayThisWeekAndEarlier() {
        val now = ZonedDateTime.of(2026, 12, 25, 12, 0, 0, 0, zone)
            .toInstant()
            .toEpochMilli()
        val result = groupVaultItems(
            items = listOf(
                item("today", LocalDate.of(2026, 12, 25)),
                item("week", LocalDate.of(2026, 12, 22)),
                item("earlier", LocalDate.of(2026, 12, 20)),
            ),
            nowMs = now,
            zoneId = zone,
        )
        assertEquals(
            listOf(
                VaultDateGroup.Today to listOf("today"),
                VaultDateGroup.ThisWeek to listOf("week"),
                VaultDateGroup.Earlier to listOf("earlier"),
            ),
            result.map { (group, entries) -> group to entries.map { it.id } },
        )
    }

    @Test
    fun omitsEmptyGroupsAndSortsNewestFirst() {
        val now = ZonedDateTime.of(2026, 12, 25, 12, 0, 0, 0, zone)
            .toInstant()
            .toEpochMilli()
        val result = groupVaultItems(
            items = listOf(
                item("older", LocalDate.of(2026, 12, 25), hour = 8),
                item("newer", LocalDate.of(2026, 12, 25), hour = 18),
            ),
            nowMs = now,
            zoneId = zone,
        )
        assertEquals(listOf(VaultDateGroup.Today), result.map { it.first })
        assertEquals(listOf("newer", "older"), result.single().second.map { it.id })
    }
}
