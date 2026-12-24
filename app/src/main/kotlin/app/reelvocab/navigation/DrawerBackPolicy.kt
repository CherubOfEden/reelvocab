package app.reelvocab.navigation

data class DrawerBackDecision(
    val reopenDrawer: Boolean,
    val clearFlag: Boolean,
)

object DrawerBackPolicy {
    fun onDrawerEntryClicked(): Boolean = true

    fun onOtherNavigation(): Boolean = false

    fun onRouteShown(reopenFlag: Boolean, isHomeRoute: Boolean): DrawerBackDecision {
        if (reopenFlag && isHomeRoute) {
            return DrawerBackDecision(reopenDrawer = true, clearFlag = true)
        }
        return DrawerBackDecision(reopenDrawer = false, clearFlag = false)
    }
}
