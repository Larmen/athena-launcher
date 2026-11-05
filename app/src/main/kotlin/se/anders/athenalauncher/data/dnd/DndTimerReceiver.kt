package se.anders.athenalauncher.data.dnd

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import se.anders.athenalauncher.AthenaApplication

/** Fired by [DndTimer] when a timed Do Not Disturb should end. */
class DndTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val container = (context.applicationContext as AthenaApplication).container
        CoroutineScope(Dispatchers.Default).launch {
            try {
                container.dnd.reconcile()
            } finally {
                pending.finish()
            }
        }
    }
}
