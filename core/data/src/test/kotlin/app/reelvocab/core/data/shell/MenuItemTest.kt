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
                MenuItemId.Reminders,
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

    @Test
    fun `reminders opens the reminder settings screen from the drawer`() {
        val reminders = defaultMenuItems.single { it.id == MenuItemId.Reminders }

        assertEquals(MenuDestination.Reminders, reminders.destination)
        assertTrue(!reminders.comingSoon)
    }
}
