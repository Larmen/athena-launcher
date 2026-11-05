package se.anders.athenalauncher.data.apps

import android.content.ComponentName
import android.os.UserHandle

/** A launchable app entry. Identified by component plus user so work-profile clones stay distinct (spec §6). */
data class AppInfo(
    val componentName: ComponentName,
    val user: UserHandle,
    val label: String,
    val normalizedLabel: String,
    val key: String,
)
