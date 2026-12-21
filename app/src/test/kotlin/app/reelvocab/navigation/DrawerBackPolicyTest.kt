package app.reelvocab.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerBackPolicyTest {

    @Test
    fun `drawer entry sets flag and other navigation clears it`() {
        assertTrue(DrawerBackPolicy.onDrawerEntryClicked())
        assertFalse(DrawerBackPolicy.onOtherNavigation())
    }

    @Test
    fun `flag reopens drawer only when returning home and then clears`() {
        assertEquals(
            DrawerBackDecision(reopenDrawer = true, clearFlag = true),
            DrawerBackPolicy.onRouteShown(reopenFlag = true, isHomeRoute = true),
        )
        assertEquals(
            DrawerBackDecision(reopenDrawer = false, clearFlag = false),
            DrawerBackPolicy.onRouteShown(reopenFlag = true, isHomeRoute = false),
        )
        assertEquals(
            DrawerBackDecision(reopenDrawer = false, clearFlag = false),
            DrawerBackPolicy.onRouteShown(reopenFlag = false, isHomeRoute = true),
        )
    }
}
