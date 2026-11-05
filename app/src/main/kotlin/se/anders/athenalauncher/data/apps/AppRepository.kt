package se.anders.athenalauncher.data.apps

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import se.anders.athenalauncher.domain.normalizeForSearch

/**
 * All launchable apps across the user's profiles, kept live through [LauncherApps.Callback] (plan §3.2).
 * [onPackagesChanged] runs before the new list is published so caches can be invalidated.
 */
class AppRepository(
    context: Context,
    private val onPackagesChanged: () -> Unit = {},
) {
    private val appContext = context.applicationContext
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var refreshJob: Job? = null

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = refresh()
        override fun onPackageAdded(packageName: String, user: UserHandle) = refresh()
        override fun onPackageChanged(packageName: String, user: UserHandle) = refresh()
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = refresh()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = refresh()
    }

    init {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        refresh()
    }

    private fun refresh() {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            val loaded = load()
            onPackagesChanged()
            _apps.value = loaded
        }
    }

    private fun load(): List<AppInfo> =
        userManager.userProfiles
            .flatMap { user ->
                val serial = userManager.getSerialNumberForUser(user)
                launcherApps.getActivityList(null, user).map { info ->
                    val label = info.label.toString()
                    AppInfo(
                        componentName = info.componentName,
                        user = user,
                        label = label,
                        normalizedLabel = normalizeForSearch(label),
                        key = "${info.componentName.flattenToString()}#$serial",
                    )
                }
            }
            .sortedWith(compareBy({ it.normalizedLabel }, { it.key }))

    /** FR-012: opens the system App info page. */
    fun openAppInfo(app: AppInfo) {
        try {
            launcherApps.startAppDetailsActivity(app.componentName, app.user, null, null)
        } catch (_: SecurityException) {
        } catch (_: IllegalStateException) {
        }
    }

    /** FR-012: asks the system to uninstall the app (the system shows its own confirmation). */
    fun uninstall(app: AppInfo) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.componentName.packageName, null))
            .putExtra(Intent.EXTRA_USER, app.user)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            appContext.startActivity(intent)
        } catch (_: RuntimeException) {
        }
    }

    /** Starts the app's main activity. Failures (app just removed, profile locked) are ignored. */
    fun launch(app: AppInfo) {
        try {
            launcherApps.startMainActivity(app.componentName, app.user, null, null)
        } catch (_: SecurityException) {
        } catch (_: IllegalStateException) {
        }
    }
}
