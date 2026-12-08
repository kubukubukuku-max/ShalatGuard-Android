package com.kubukubukuku.shalatguard.util

import android.app.NotificationManager
import android.content.Context

object DndController {

    private const val PREFS_NAME = "shalat_guard_dnd_state"
    private const val KEY_DID_MODIFY_DND = "did_modify_dnd"
    private const val KEY_PREVIOUS_FILTER = "previous_interruption_filter"

    /**
     * Switches the device to Alarms-only Do Not Disturb during prayer focus if
     * Notification Policy access is granted and the device is currently in normal mode.
     * Alarms-only keeps morning Subuh alarms working while silencing notifications/ringers.
     */
    fun activateForBlock(context: Context, autoDndEnabled: Boolean) {
        if (!autoDndEnabled) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (!nm.isNotificationPolicyAccessGranted) return

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_DID_MODIFY_DND, false)) return

        val currentFilter = nm.currentInterruptionFilter
        if (currentFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
            prefs.edit()
                .putInt(KEY_PREVIOUS_FILTER, currentFilter)
                .putBoolean(KEY_DID_MODIFY_DND, true)
                .apply()

            runCatching {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
            }
        }
    }

    /**
     * Restores the previous Do Not Disturb filter if ShalatGuard changed it.
     */
    fun restoreAfterBlock(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_DID_MODIFY_DND, false)) return

        val previousFilter = prefs.getInt(
            KEY_PREVIOUS_FILTER,
            NotificationManager.INTERRUPTION_FILTER_ALL,
        )
        prefs.edit()
            .putBoolean(KEY_DID_MODIFY_DND, false)
            .apply()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (!nm.isNotificationPolicyAccessGranted) return

        runCatching {
            nm.setInterruptionFilter(previousFilter)
        }
    }
}
