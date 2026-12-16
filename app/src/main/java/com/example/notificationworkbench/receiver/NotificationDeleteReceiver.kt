package com.example.notificationworkbench.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class NotificationDeleteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val tag = intent.getStringExtra(EXTRA_TAG).orEmpty()
        val id = intent.getIntExtra(EXTRA_ID, -1)
        context.getSharedPreferences("workbench", Context.MODE_PRIVATE).edit()
            .putString("last_delete_result", "Dismissed ${tag.ifBlank { "(no tag)" }} / $id")
            .apply()
    }

    companion object {
        const val EXTRA_TAG = "notification.tag"
        const val EXTRA_ID = "notification.id"
    }
}
