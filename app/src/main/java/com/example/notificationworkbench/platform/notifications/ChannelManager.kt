package com.example.notificationworkbench.platform.notifications

import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.content.getSystemService
import com.example.notificationworkbench.domain.model.ChannelDraft
import com.example.notificationworkbench.domain.model.ChannelSound
import com.example.notificationworkbench.domain.validation.DraftValidator

data class ChannelState(
    val id: String,
    val name: String,
    val description: String,
    val groupId: String?,
    val importance: Int,
    val blocked: Boolean,
    val sound: String,
    val vibration: Boolean,
    val vibrationPattern: String,
    val lights: Boolean,
    val lightColor: Int,
    val badge: Boolean,
    val visibility: Int,
    val allowBubbles: Boolean,
    val userLockedFields: Int,
    val createdByThisCall: Boolean,
) {
    fun summary(): String = buildString {
        append("$name ($id) · importance=$importance · group=${groupId ?: "none"} · ")
        if (description.isNotBlank()) append("description=$description · ")
        append(if (blocked) "blocked" else "enabled")
        append(" · sound=$sound · vibration=$vibration $vibrationPattern · lights=$lights #${Integer.toHexString(lightColor)}")
        append(" · badge=$badge · lock visibility=$visibility · bubbles=$allowBubbles")
        if (userLockedFields != 0) append(" · user-locked fields=$userLockedFields")
        if (createdByThisCall) append(" · created from draft") else append(" · existing system settings kept")
    }
}

object ChannelManager {
    fun read(context: Context, id: String): ChannelState? =
        context.getSystemService<NotificationManager>()?.getNotificationChannel(id)?.toState(created = false)

    fun ensure(context: Context, draft: ChannelDraft): ChannelState {
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) { "Notification channels require Android 8.0 (API 26)." }
        val manager = context.getSystemService<NotificationManager>()
            ?: error("NotificationManager is unavailable on this device.")
        val current = manager.getNotificationChannel(draft.id)
        if (current != null) return current.toState(created = false)

        val groupExists = Build.VERSION.SDK_INT >= 26 && manager.notificationChannelGroups.any { it.id == draft.groupId }
        if (draft.groupId.isNotBlank() && !groupExists) {
            manager.createNotificationChannelGroup(NotificationChannelGroup(draft.groupId, draft.groupName.ifBlank { draft.groupId }))
        }
        val channel = NotificationChannel(draft.id, draft.name, draft.importance).apply {
            description = draft.description
            if (draft.groupId.isNotBlank()) group = draft.groupId
            setShowBadge(draft.badge)
            lockscreenVisibility = draft.visibility.platformValue
            enableVibration(draft.vibration)
            if (draft.vibration) DraftValidator.parseLongList(draft.vibrationPattern)?.let { vibrationPattern = it }
            enableLights(draft.lights)
            DraftValidator.parseColor(draft.lightColor)?.let { setLightColor(it) }
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            when (draft.sound) {
                ChannelSound.SILENT -> setSound(null, attrs)
                ChannelSound.DEFAULT -> setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), attrs)
                ChannelSound.CUSTOM -> setSound(Uri.parse(draft.soundUri), attrs)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) setAllowBubbles(draft.allowBubbles)
        }
        manager.createNotificationChannel(channel)
        return manager.getNotificationChannel(draft.id)?.toState(created = true)
            ?: error("Android did not return the channel after creation.")
    }

    fun list(context: Context): List<ChannelState> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return emptyList()
        return context.getSystemService<NotificationManager>()?.notificationChannels.orEmpty()
            .map { it.toState(created = false) }.sortedBy { it.id }
    }

    fun reset(context: Context, id: String) {
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
        context.getSystemService<NotificationManager>()?.deleteNotificationChannel(id)
            ?: error("NotificationManager is unavailable.")
    }

    private fun NotificationChannel.toState(created: Boolean) = ChannelState(
        id = id, name = name.toString(), importance = importance, blocked = importance == NotificationManager.IMPORTANCE_NONE,
        description = description.orEmpty(), groupId = group,
        sound = sound?.toString() ?: "silent", vibration = shouldVibrate(),
        vibrationPattern = vibrationPattern?.contentToString().orEmpty(), lights = shouldShowLights(), lightColor = lightColor,
        badge = canShowBadge(), visibility = lockscreenVisibility,
        allowBubbles = Build.VERSION.SDK_INT >= 29 && canBubble(),
        userLockedFields = if (Build.VERSION.SDK_INT >= 28) userLockedFields else 0,
        createdByThisCall = created,
    )
}
