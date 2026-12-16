package com.example.notificationworkbench.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.example.notificationworkbench.platform.notifications.NotificationPoster

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val label = intent.getStringExtra(EXTRA_LABEL).orEmpty().ifBlank { "Action" }
        val reply = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(NotificationPoster.REPLY_KEY)
        val detail = if (reply != null) "$label · inline reply received (${reply.length} characters)" else "$label · local demo action received"
        context.getSharedPreferences("workbench", Context.MODE_PRIVATE).edit()
            .putString(KEY_LAST_ACTION, detail)
            .putLong(KEY_LAST_ACTION_AT, System.currentTimeMillis())
            .apply()
    }

    companion object {
        const val EXTRA_TAG = "notification.tag"
        const val EXTRA_ID = "notification.id"
        const val EXTRA_LABEL = "action.label"
        const val KEY_LAST_ACTION = "last_action_result"
        const val KEY_LAST_ACTION_AT = "last_action_at"
    }
}
