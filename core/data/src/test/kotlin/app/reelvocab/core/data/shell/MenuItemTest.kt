package app.reelvocab.core.data.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuItemTest {

    @Test
    fun `default menu matches the planned order`() {
        assertEquals(
            listOf(
                MenuItemId.Overview,
                MenuItemId.Privacy,
                MenuItemId.Guide,
                MenuItemId.CaptureMethods,
                MenuItemId.Transcription,
                MenuItemId.SmartListener,
                MenuItemId.Movies,
                MenuItemId.Games,
                MenuItemId.Notes,
                MenuItemId.BackupAndStorage,
                MenuItemId.PlanAndAiUsage,
                MenuItemId.Settings,
                MenuItemId.Help,
            ),
            defaultMenuItems.map { it.id },
        )
    }

    @Test
    fun `backup and storage is a coming soon info page`() {
        val backup = defaultMenuItems.single { it.id == MenuItemId.BackupAndStorage }

        assertEquals(MenuDestination.InfoPage, backup.destination)
        assertTrue(backup.comingSoon)
    }
}
