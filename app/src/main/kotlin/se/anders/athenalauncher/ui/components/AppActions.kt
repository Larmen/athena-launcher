package se.anders.athenalauncher.ui.components

import se.anders.athenalauncher.data.apps.AppInfo

/** Handlers for the app-row long-press menu (FR-012). */
class AppActions(
    val onAppInfo: (AppInfo) -> Unit,
    val onUninstall: (AppInfo) -> Unit,
    val onHide: (AppInfo) -> Unit,
)

/** An extra long-press menu item, e.g. Replace/Remove on a favourite. */
class MenuEntry(val label: String, val onClick: () -> Unit)
