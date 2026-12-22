package app.reelvocab.core.data.shell

enum class MenuItemId {
    Overview,
    Privacy,
    Guide,
    CaptureMethods,
    Transcription,
    SmartListener,
    Movies,
    Games,
    Notes,
    Reminders,
    BackupAndStorage,
    PlanAndAiUsage,
    Settings,
    Help,
}

enum class MenuDestination {
    InfoPage,
    Guide,
    Games,
    Notes,
    Settings,
    Reminders,
}

data class MenuItem(
    val id: MenuItemId,
    val destination: MenuDestination,
    val comingSoon: Boolean = false,
)

val defaultMenuItems: List<MenuItem> = listOf(
    MenuItem(MenuItemId.Overview, MenuDestination.InfoPage),
    MenuItem(MenuItemId.Privacy, MenuDestination.InfoPage),
    MenuItem(MenuItemId.Guide, MenuDestination.Guide),
    MenuItem(MenuItemId.CaptureMethods, MenuDestination.InfoPage),
    MenuItem(MenuItemId.Transcription, MenuDestination.InfoPage, comingSoon = true),
    MenuItem(MenuItemId.SmartListener, MenuDestination.InfoPage, comingSoon = true),
    MenuItem(MenuItemId.Movies, MenuDestination.InfoPage, comingSoon = true),
    MenuItem(MenuItemId.Games, MenuDestination.Games),
    MenuItem(MenuItemId.Notes, MenuDestination.Notes),
    MenuItem(MenuItemId.Reminders, MenuDestination.Reminders),
    MenuItem(MenuItemId.BackupAndStorage, MenuDestination.InfoPage, comingSoon = true),
    MenuItem(MenuItemId.PlanAndAiUsage, MenuDestination.InfoPage, comingSoon = true),
    MenuItem(MenuItemId.Settings, MenuDestination.Settings),
    MenuItem(MenuItemId.Help, MenuDestination.InfoPage),
)
