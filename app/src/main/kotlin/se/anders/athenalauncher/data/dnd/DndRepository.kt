package se.anders.athenalauncher.data.dnd

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import se.anders.athenalauncher.domain.DndMode
import se.anders.athenalauncher.domain.DndStatus

/** The system Do Not Disturb state, as [DndController] needs it. */
interface DndSystem {
    val status: Flow<DndStatus>
    fun currentStatus(): DndStatus

    fun setMode(mode: DndMode?): Boolean
}

/** Reads and changes the real system Do Not Disturb state (plan §3.4). */
class DndRepository(context: Context) : DndSystem {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(NotificationManager::class.java)

    override fun currentStatus(): DndStatus = DndStatus(
        hasAccess = manager.isNotificationPolicyAccessGranted,
        mode = DndMode.fromFilter(manager.currentInterruptionFilter),
    )

    /**
     * The live status. Changes made elsewhere (quick settings, another app) arrive through the system broadcast,
     * so no polling is needed (NFR-006, FR-043).
     */
    override val status: Flow<DndStatus> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(currentStatus())
            }
        }
        val filter = IntentFilter().apply {
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(NotificationManager.ACTION_NOTIFICATION_POLICY_ACCESS_GRANTED_CHANGED)
        }
        appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        trySend(currentStatus())
        awaitClose { appContext.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    /** Turns Do Not Disturb on in [mode], or off when null. Returns false when access has not been granted. */
    override fun setMode(mode: DndMode?): Boolean {
        if (!manager.isNotificationPolicyAccessGranted) return false
        manager.setInterruptionFilter(mode?.filter ?: NotificationManager.INTERRUPTION_FILTER_ALL)
        return true
    }
}
