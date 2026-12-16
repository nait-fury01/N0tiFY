package com.example.notificationworkbench.domain.validation

import android.net.Uri
import com.example.notificationworkbench.domain.model.ActionKind
import com.example.notificationworkbench.domain.model.ChannelSound
import com.example.notificationworkbench.domain.model.NotificationDraft

data class ValidationResult(val errors: Map<String, String>) {
    val isValid: Boolean get() = errors.isEmpty()
}

object DraftValidator {
    private val color = Regex("^#(?:[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$")
    private val categories = setOf("none", "alarm", "call", "email", "error", "event", "message", "navigation", "progress", "promo", "recommendation", "reminder", "service", "social", "status", "system", "transport")

    fun validate(d: NotificationDraft): ValidationResult {
        val errors = linkedMapOf<String, String>()
        val id = d.id.toIntOrNull()
        if (id == null) errors["id"] = "Enter an integer notification ID."
        if (d.channel.id.isBlank()) errors["channel.id"] = "Channel ID is required."
        if (d.channel.name.isBlank()) errors["channel.name"] = "Channel name is required."
        if (d.channel.importance !in 0..5) errors["channel.importance"] = "Choose a supported importance from NONE through MAX."
        if (d.appearance.category.lowercase() !in categories) errors["category"] = "Choose a valid Android notification category."
        if (d.appearance.smallIcon !in setOf("ic_notification", "ic_bell")) errors["smallIcon"] = "Select an app-owned notification icon."
        if (d.appearance.priority !in -2..2) errors["priority"] = "Priority must be between MIN and MAX."
        if (d.appearance.groupAlertBehavior !in 0..2) errors["groupAlertBehavior"] = "Choose ALL, CHILDREN, or SUMMARY."
        if (d.appearance.badgeIconType !in 0..2) errors["badgeIconType"] = "Choose SMALL, LARGE, or NONE."
        d.actions.forEachIndexed { index, action ->
            if (action.icon !in setOf("ic_action", "ic_bell", "ic_notification")) errors["actions.$index.icon"] = "Select an app-owned action icon."
        }
        if (!color.matches(d.appearance.accentColor)) errors["accentColor"] = "Use #RRGGBB or #AARRGGBB."
        if (!color.matches(d.channel.lightColor)) errors["channel.lightColor"] = "Use #RRGGBB or #AARRGGBB."
        if (d.appearance.timestamp.isNotBlank() && d.appearance.timestamp.toLongOrNull() == null) errors["timestamp"] = "Timestamp must be milliseconds since epoch."
        if (d.appearance.number.isNotBlank() && d.appearance.number.toIntOrNull() == null) errors["number"] = "Notification number must be an integer."
        if (d.appearance.timeoutMillis.isNotBlank() && (d.appearance.timeoutMillis.toLongOrNull() == null || d.appearance.timeoutMillis.toLong() < 0)) errors["timeoutMillis"] = "Timeout must be zero or a positive number of milliseconds."
        val max = d.appearance.progressMax.toIntOrNull()
        val progress = d.appearance.progress.toIntOrNull()
        if (max == null || max < 0) errors["progressMax"] = "Progress maximum must be a non-negative integer."
        if (progress == null || progress < 0) errors["progress"] = "Progress must be a non-negative integer."
        if (!d.appearance.progressIndeterminate && max != null && max > 0 && progress != null && progress > max) errors["progress"] = "Progress cannot exceed the maximum."
        if (d.appearance.progressIndeterminate.not() && max != null && max == 0 && (progress ?: 0) > 0) errors["progressMax"] = "Set a positive maximum when progress is determinate."
        if ((d.appearance.groupSummary || d.appearance.sortKey.isNotBlank() || d.appearance.groupAlertBehavior != 0) && d.appearance.groupKey.isBlank()) {
            errors["groupKey"] = "Set a group key before using group summary, sort key, or group alert behavior."
        }
        if (d.channel.vibration) {
            val pattern = parseLongList(d.channel.vibrationPattern)
            if (pattern == null || pattern.isEmpty()) errors["channel.vibrationPattern"] = "Enter comma-separated non-negative milliseconds."
            else if (pattern.none { it > 0 }) errors["channel.vibrationPattern"] = "A vibration pattern needs at least one non-zero duration."
        }
        if (d.channel.sound == ChannelSound.CUSTOM) {
            val uri = runCatching { Uri.parse(d.channel.soundUri) }.getOrNull()
            if (uri?.scheme != "content") errors["channel.soundUri"] = "Choose a custom sound with the Android document picker (content:// URI)."
        }
        when (d.style) {
            com.example.notificationworkbench.domain.model.NotificationStyle.BIG_TEXT -> if ((d.bigText.ifBlank { d.body }).isBlank()) errors["bigText"] = "Enter expanded text."
            com.example.notificationworkbench.domain.model.NotificationStyle.INBOX -> if (d.inboxLines.lines().none { it.isNotBlank() }) errors["inboxLines"] = "InboxStyle needs at least one non-empty line."
            com.example.notificationworkbench.domain.model.NotificationStyle.BIG_PICTURE -> if (d.pictureUri.isBlank()) errors["pictureUri"] = "Choose an image for BigPictureStyle."
            com.example.notificationworkbench.domain.model.NotificationStyle.MESSAGING -> {
                if (d.selfName.isBlank()) errors["selfName"] = "Enter the local user's display name."
                val rows = d.messages.lines().filter { it.isNotBlank() }
                if (rows.isEmpty()) errors["messages"] = "Add at least one sender|timestamp|message row."
                rows.forEachIndexed { index, row ->
                    val parts = row.split('|', limit = 3)
                    if (parts.size < 3 || parts[0].isBlank() || parts[2].isBlank()) errors["messages"] = "Row ${index + 1} must be sender|timestampMillis|message."
                    else if (parts[1].isNotBlank() && parts[1].toLongOrNull() == null) errors["messages"] = "Row ${index + 1} timestamp must be milliseconds or blank."
                }
            }
            com.example.notificationworkbench.domain.model.NotificationStyle.CUSTOM -> if (d.custom.collapsedTitle.isBlank() && d.custom.collapsedBody.isBlank()) errors["custom"] = "Provide text for the collapsed custom view."
            else -> Unit
        }
        if (d.actions.size > 3) errors["actions"] = "Android standard notification templates support at most three action buttons."
        val explicitCodes = d.actions.mapNotNull { it.requestCode.takeIf(String::isNotBlank)?.toIntOrNull() }
        if (explicitCodes.size != d.actions.count { it.requestCode.isNotBlank() }) errors["actions.requestCode"] = "Action request codes must be integers."
        if (explicitCodes.size != explicitCodes.toSet().size) errors["actions.requestCode"] = "Use a unique request code for each configured action."
        d.actions.forEachIndexed { i, action ->
            if (action.label.isBlank()) errors["actions.$i.label"] = "Action ${i + 1} needs a label."
            if (action.kind == ActionKind.REPLY && action.replyLabel.isBlank()) errors["actions.$i.replyLabel"] = "Inline reply needs an input label."
            if (action.kind == ActionKind.REPLY && !action.allowFreeForm && action.replyChoices.lines().none { it.isNotBlank() }) errors["actions.$i.replyChoices"] = "Enable free-form reply or add at least one choice."
        }
        return ValidationResult(errors)
    }

    fun parseColor(value: String): Int? {
        if (!color.matches(value)) return null
        val hex = value.removePrefix("#")
        return runCatching { if (hex.length == 6) (0xFF000000L or hex.toLong(16)).toInt() else hex.toLong(16).toInt() }.getOrNull()
    }

    fun parseLongList(value: String): LongArray? = runCatching {
        value.split(',').map { it.trim().toLong().also { n -> require(n >= 0) } }.toLongArray()
    }.getOrNull()
}
