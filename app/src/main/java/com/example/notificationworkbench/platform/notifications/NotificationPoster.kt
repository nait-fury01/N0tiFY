package com.example.notificationworkbench.platform.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.notificationworkbench.MainActivity
import com.example.notificationworkbench.R
import com.example.notificationworkbench.domain.model.ActionDraft
import com.example.notificationworkbench.domain.model.ActionKind
import com.example.notificationworkbench.domain.model.ConversationParticipantDraft
import com.example.notificationworkbench.domain.model.NotificationDraft
import com.example.notificationworkbench.domain.model.NotificationStyle
import com.example.notificationworkbench.domain.model.SELF_SENDER_ID
import com.example.notificationworkbench.domain.validation.DraftValidator
import com.example.notificationworkbench.receiver.NotificationActionReceiver
import com.example.notificationworkbench.receiver.NotificationDeleteReceiver
import java.io.IOException

data class PostResult(
    val success: Boolean,
    val message: String,
    val channel: ChannelState? = null,
    val warnings: List<String> = emptyList(),
    val apiPath: String = "",
    val identity: String = "",
    val styleName: String = "",
    val permissionState: String = "",
    val inputTitle: String = "",
    val inputBody: String = "",
)

object NotificationPoster {
    const val REPLY_KEY = "workbench.reply"

    private data class ActionIntent(val pending: PendingIntent, val remoteInput: RemoteInput? = null)

    fun post(context: Context, draft: NotificationDraft): PostResult {
        val validation = DraftValidator.validate(draft)
        if (!validation.isValid) return PostResult(false, validation.errors.entries.joinToString("\n") { "${it.key}: ${it.value}" })
        val id = draft.id.toInt()
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return PostResult(false, "Notification permission is not granted. Grant it in app settings, then post again.")
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return PostResult(false, "Notifications are disabled for this app. Open Android notification settings to enable them.")
        }
        return try {
            val existingChannel = ChannelManager.read(context, draft.channel.id)
            if (existingChannel?.blocked == true) return PostResult(false,
                "Channel '${existingChannel.id}' is blocked in Android Settings; no notification was posted.", existingChannel,
                permissionState = permissionState(context))
            if (draft.channel.sound == com.example.notificationworkbench.domain.model.ChannelSound.CUSTOM && existingChannel == null) {
                val soundUri = Uri.parse(draft.channel.soundUri)
                context.contentResolver.openFileDescriptor(soundUri, "r")?.use { }
                    ?: throw IOException("Cannot open the selected custom sound URI. Pick the sound again.")
            }
            val notification = buildNotification(context, draft, id)
            val channel = existingChannel ?: ChannelManager.ensure(context, draft.channel)
            if (channel.blocked) return PostResult(false, "Channel '${channel.id}' is blocked in Android Settings; no notification was posted.", channel,
                permissionState = permissionState(context))
            val warnings = buildList {
                if (!channel.createdByThisCall) add("This channel already exists. Android kept its effective settings; edited channel fields do not change it.")
                if (draft.appearance.priority != 0 && Build.VERSION.SDK_INT >= 26) add("Priority is mainly for Android 7.1 and earlier; this device uses channel importance.")
                if (draft.appearance.colorized) add("Colorization is restricted and may be ignored for an ordinary notification.")
                if (draft.style == NotificationStyle.CUSTOM && Build.VERSION.SDK_INT >= 31) add("Android 12+ decorates and constrains custom RemoteViews; System UI controls the surrounding template.")
                if (draft.channel.allowBubbles) add("Allow bubbles is a channel hint. A valid conversation shortcut and user/system opt-in are still required.")
                if (draft.appearance.countdown && Build.VERSION.SDK_INT < 24) add("Countdown chronometer is unavailable before API 24.")
                if (Build.VERSION.SDK_INT < 31 && draft.actions.any { it.requireAuth }) add("Require authentication is supported from API 31; the request is ignored on this device.")
            }
            NotificationManagerCompat.from(context).notify(draft.tag.takeIf { it.isNotBlank() }, id, notification)
            val api = buildString {
                append(if (Build.VERSION.SDK_INT >= 26) "NotificationChannel + NotificationCompat" else "NotificationCompat legacy path")
                if (Build.VERSION.SDK_INT >= 33) append(" + POST_NOTIFICATIONS permission checked")
                if (draft.style == NotificationStyle.CUSTOM) append(" + decorated RemoteViews")
            }
            PostResult(
                success = true,
                message = "Posted/updated as ${draft.tag.ifBlank { "(no tag)" }} / $id under ${context.packageName}.",
                channel = channel,
                warnings = warnings,
                apiPath = api,
                identity = "${draft.tag.ifBlank { "(no tag)" }} / $id",
                styleName = draft.style.name,
                permissionState = permissionState(context),
                inputTitle = draft.title,
                inputBody = draft.body,
            )
        } catch (e: Exception) {
            PostResult(false, "Post failed: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    fun cancel(context: Context, tag: String, id: Int) {
        NotificationManagerCompat.from(context).cancel(tag.takeIf { it.isNotBlank() }, id)
    }

    fun cancelAll(context: Context) {
        NotificationManagerCompat.from(context).cancelAll()
    }

    private fun permissionState(context: Context): String {
        val runtime = if (Build.VERSION.SDK_INT >= 33) "POST_NOTIFICATIONS granted" else "no runtime permission required"
        val app = if (NotificationManagerCompat.from(context).areNotificationsEnabled()) "app notifications enabled" else "app notifications disabled"
        return "$runtime; $app"
    }

    private fun buildNotification(context: Context, d: NotificationDraft, id: Int): android.app.Notification {
        val a = d.appearance
        val icon = when (a.smallIcon) {
            "ic_bell" -> R.drawable.ic_bell
            else -> R.drawable.ic_notification
        }
        val identity = "${d.tag}:${d.id}"
        val openIntent = Intent(context, MainActivity::class.java).apply {
            action = "com.example.notificationworkbench.OPEN_NOTIFICATION"
            data = Uri.parse("notification-workbench://open/${Uri.encode(identity)}")
        }
        val contentPending = PendingIntent.getActivity(context, identity.hashCode(), openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val deleteIntent = Intent(context, NotificationDeleteReceiver::class.java).apply {
            action = "com.example.notificationworkbench.DELETE.$identity"
            data = Uri.parse("notification-workbench://delete/${Uri.encode(identity)}")
            putExtra(NotificationDeleteReceiver.EXTRA_TAG, d.tag)
            putExtra(NotificationDeleteReceiver.EXTRA_ID, id)
        }
        val deletePending = PendingIntent.getBroadcast(context, (identity + ":delete").hashCode(), deleteIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val accentColor = DraftValidator.parseColor(a.accentColor) ?: 0xFFFFC934.toInt()
        val personBitmap = personAvatar(context, accentColor)
        val largeIcon = if (d.style == NotificationStyle.MESSAGING) {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_messaging_large_icon) ?: personBitmap
        } else {
            personBitmap
        }
        val builder = NotificationCompat.Builder(context, d.channel.id)
            .setSmallIcon(icon)
            .setLargeIcon(largeIcon)
            .setContentTitle(d.title)
            .setContentText(d.body)
            .setSubText(d.subtext.takeIf { it.isNotBlank() })
            .setTicker(d.title)
            .setPriority(a.priority)
            .setVisibility(a.visibility.platformValue)
            .setShowWhen(a.showWhen)
            .setWhen(a.timestamp.toLongOrNull() ?: System.currentTimeMillis())
            .setNumber(a.number.toIntOrNull() ?: 0)
            .setAutoCancel(a.autoCancel)
            .setOngoing(a.ongoing)
            .setOnlyAlertOnce(a.onlyAlertOnce)
            .setLocalOnly(a.localOnly)
            .setColor(DraftValidator.parseColor(a.accentColor) ?: 0)
            .setColorized(a.colorized)
            .setContentIntent(contentPending)
            .setDeleteIntent(deletePending)
            .setBadgeIconType(a.badgeIconType)
            .setAllowSystemGeneratedContextualActions(a.allowSystemGeneratedActions)
        category(a.category)?.let(builder::setCategory)
        if (a.timeoutMillis.isNotBlank()) builder.setTimeoutAfter(a.timeoutMillis.toLong())
        if (a.chronometer) {
            builder.setUsesChronometer(true)
            if (Build.VERSION.SDK_INT >= 24) builder.setChronometerCountDown(a.countdown)
        }
        if (a.settingsText.isNotBlank()) builder.setSettingsText(a.settingsText)
        if (a.remoteInputHistory.isNotBlank()) builder.setRemoteInputHistory(a.remoteInputHistory.lines().take(3).toTypedArray())
        val max = a.progressMax.toIntOrNull() ?: 0
        if (max > 0 || a.progressIndeterminate) builder.setProgress(max, a.progress.toIntOrNull() ?: 0, a.progressIndeterminate)
        if (a.groupKey.isNotBlank()) {
            builder.setGroup(a.groupKey)
            builder.setGroupSummary(a.groupSummary)
            builder.setGroupAlertBehavior(a.groupAlertBehavior)
            if (a.sortKey.isNotBlank()) builder.setSortKey(a.sortKey)
        }
        if (a.publicTitle.isNotBlank() || a.publicBody.isNotBlank()) {
            val publicBuilder = NotificationCompat.Builder(context, d.channel.id)
                .setSmallIcon(icon)
                .setLargeIcon(largeIcon)
                .setContentTitle(a.publicTitle).setContentText(a.publicBody)
            category(a.category)?.let(publicBuilder::setCategory)
            builder.setPublicVersion(publicBuilder.build())
        }
        when (d.style) {
            NotificationStyle.DEFAULT -> if (d.summary.isNotBlank()) builder.setContentInfo(d.summary)
            NotificationStyle.BIG_TEXT -> builder.setStyle(NotificationCompat.BigTextStyle()
                .bigText(d.bigText.ifBlank { d.body }).setBigContentTitle(d.title).setSummaryText(d.summary.takeIf(String::isNotBlank)))
            NotificationStyle.INBOX -> builder.setStyle(NotificationCompat.InboxStyle()
                .setBigContentTitle(d.title).also { style -> d.inboxLines.lines().filter(String::isNotBlank).forEach(style::addLine) }
                .setSummaryText(d.summary.takeIf(String::isNotBlank)))
            NotificationStyle.BIG_PICTURE -> {
                val picture = loadBitmap(context, d.pictureUri, "BigPictureStyle image")
                    ?: throw IOException("The selected BigPictureStyle URI could not be decoded.")
                val style = NotificationCompat.BigPictureStyle().bigPicture(picture)
                    .setBigContentTitle(d.title).setSummaryText(d.summary.takeIf(String::isNotBlank))
                style.bigLargeIcon(personBitmap)
                builder.setStyle(style)
            }
            NotificationStyle.MESSAGING -> {
                val selfIcon = IconCompat.createWithBitmap(personAvatar(context, accentColor, d.selfAvatarUri))
                val self = Person.Builder().setName(d.selfName).setKey(SELF_SENDER_ID).setIcon(selfIcon).build()
                val people = d.participants.associate { participant ->
                    participant.id to participantPerson(context, participant, accentColor)
                }
                val style = NotificationCompat.MessagingStyle(self)
                    .setConversationTitle(d.conversationTitle.takeIf(String::isNotBlank))
                    .setGroupConversation(d.isGroupConversation)
                d.messages.forEach { message ->
                    val sender = if (message.senderId == SELF_SENDER_ID) self else people[message.senderId]
                        ?: throw IOException("Message sender '${message.senderId}' is missing from this conversation.")
                    val time = message.timestampMillis.toLongOrNull() ?: System.currentTimeMillis()
                    style.addMessage(message.text, time, sender)
                }
                builder.setStyle(style)
            }
            NotificationStyle.CUSTOM -> {
                val collapsed = RemoteViews(context.packageName, R.layout.notification_custom_collapsed)
                val expanded = RemoteViews(context.packageName, R.layout.notification_custom_expanded)
                collapsed.setTextViewText(R.id.custom_title, d.custom.collapsedTitle.ifBlank { d.title })
                collapsed.setTextViewText(R.id.custom_body, d.custom.collapsedBody.ifBlank { d.body })
                expanded.setTextViewText(R.id.custom_title, d.custom.expandedTitle.ifBlank { d.title })
                expanded.setTextViewText(R.id.custom_body, d.custom.expandedBody.ifBlank { d.body })
                loadBitmap(context, d.custom.imageUri, "custom-view image")?.let { bitmap ->
                    expanded.setViewVisibility(R.id.custom_image, android.view.View.VISIBLE)
                    expanded.setImageViewBitmap(R.id.custom_image, bitmap)
                    expanded.setContentDescription(R.id.custom_image, "Notification preview image")
                }
                var customSlot = 0
                d.actions.forEachIndexed { actionIndex, action ->
                    if (action.kind != ActionKind.DEMO || customSlot >= 3) return@forEachIndexed
                    val viewId = listOf(R.id.custom_action_1, R.id.custom_action_2, R.id.custom_action_3)[customSlot++]
                    val pending = actionPendingIntent(context, d, id, actionIndex, action).pending
                    collapsed.setViewVisibility(viewId, android.view.View.VISIBLE)
                    expanded.setViewVisibility(viewId, android.view.View.VISIBLE)
                    collapsed.setTextViewText(viewId, action.label)
                    collapsed.setOnClickPendingIntent(viewId, pending)
                    expanded.setTextViewText(viewId, action.label)
                    expanded.setOnClickPendingIntent(viewId, pending)
                }
                builder.setStyle(NotificationCompat.DecoratedCustomViewStyle())
                    .setCustomContentView(collapsed).setCustomBigContentView(expanded)
            }
        }
        d.actions.take(3).forEachIndexed { index, action ->
            if (d.style == NotificationStyle.CUSTOM && action.kind != ActionKind.REPLY) return@forEachIndexed
            if (action.label.isNotBlank()) {
                val actionIntent = actionPendingIntent(context, d, id, index, action)
                val actionBuilder = NotificationCompat.Action.Builder(
                    IconCompat.createWithResource(context, actionIcon(action.icon)), action.label, actionIntent.pending)
                    .setSemanticAction(if (action.kind == ActionKind.REPLY) NotificationCompat.Action.SEMANTIC_ACTION_REPLY else NotificationCompat.Action.SEMANTIC_ACTION_NONE)
                    .setAllowGeneratedReplies(action.kind == ActionKind.REPLY && action.allowGeneratedReplies)
                    .setShowsUserInterface(false)
                    .setAuthenticationRequired(action.requireAuth)
                actionIntent.remoteInput?.let(actionBuilder::addRemoteInput)
                builder.addAction(actionBuilder.build())
            }
        }
        return builder.build()
    }

    private fun actionPendingIntent(context: Context, d: NotificationDraft, id: Int, index: Int, action: ActionDraft): ActionIntent {
        val identity = "${d.tag}:${d.id}:$index:${action.label}"
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            this.action = "com.example.notificationworkbench.ACTION.$identity"
            data = Uri.parse("notification-workbench://action/${Uri.encode(identity)}")
            putExtra(NotificationActionReceiver.EXTRA_TAG, d.tag)
            putExtra(NotificationActionReceiver.EXTRA_ID, id)
            putExtra(NotificationActionReceiver.EXTRA_LABEL, action.label)
        }
        val requestCode = action.requestCode.toIntOrNull() ?: identity.hashCode()
        val mutable = action.kind == ActionKind.REPLY
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (mutable) PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE
        val pending = PendingIntent.getBroadcast(context, requestCode, intent, flags)
        if (action.kind == ActionKind.DEMO) return ActionIntent(pending)
        val choices = action.replyChoices.lines().filter(String::isNotBlank).toTypedArray()
        val remoteInput = RemoteInput.Builder(REPLY_KEY).setLabel(action.replyLabel)
            .setChoices(choices).setAllowFreeFormInput(action.allowFreeForm).build()
        return ActionIntent(pending, remoteInput)
    }

    private fun loadBitmap(context: Context, rawUri: String, label: String): Bitmap? {
        if (rawUri.isBlank()) return null
        val uri = Uri.parse(rawUri)
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val boundsStream = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Cannot open $label URI $uri.")
            boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Could not read image dimensions for $label at $uri.")
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > 1024 || bounds.outHeight / sampleSize > 1024) sampleSize *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            return context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options) ?: throw IOException("Could not decode $label at $uri.")
            } ?: throw IOException("Cannot reopen $label URI $uri.")
        } catch (e: SecurityException) {
            throw IOException("Access to $label URI has expired. Pick the image again.", e)
        }
    }

    private fun participantPerson(
        context: Context,
        participant: ConversationParticipantDraft,
        accentColor: Int,
    ): Person {
        val bitmap = personAvatar(context, accentColor, participant.avatarUri)
        return Person.Builder().setName(participant.name).setKey("workbench:${participant.id}")
            .setIcon(IconCompat.createWithBitmap(bitmap)).build()
    }

    private fun personAvatar(context: Context, accentColor: Int, avatarUri: String = ""): Bitmap {
        val bitmap = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(accentColor)
        if (avatarUri.isBlank()) {
            val drawable = ContextCompat.getDrawable(context, R.drawable.ic_person_avatar)
                ?: throw IllegalStateException("The default person icon is unavailable.")
            drawable.setBounds(0, 0, bitmap.width, bitmap.height)
            drawable.draw(canvas)
        } else {
            val source = loadBitmap(context, avatarUri, "sender avatar")
                ?: throw IOException("The selected sender avatar could not be decoded.")
            val sourceRect = if (source.width > source.height) {
                val left = (source.width - source.height) / 2
                Rect(left, 0, left + source.height, source.height)
            } else {
                val top = (source.height - source.width) / 2
                Rect(0, top, source.width, top + source.width)
            }
            canvas.drawBitmap(source, sourceRect, Rect(0, 0, bitmap.width, bitmap.height),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }
        return bitmap
    }

    private fun category(value: String): String? = when (value.lowercase()) {
        "none" -> null
        "alarm" -> NotificationCompat.CATEGORY_ALARM
        "call" -> NotificationCompat.CATEGORY_CALL
        "email" -> NotificationCompat.CATEGORY_EMAIL
        "error" -> NotificationCompat.CATEGORY_ERROR
        "event" -> NotificationCompat.CATEGORY_EVENT
        "message" -> NotificationCompat.CATEGORY_MESSAGE
        "navigation" -> NotificationCompat.CATEGORY_NAVIGATION
        "progress" -> NotificationCompat.CATEGORY_PROGRESS
        "promo" -> NotificationCompat.CATEGORY_PROMO
        "recommendation" -> NotificationCompat.CATEGORY_RECOMMENDATION
        "reminder" -> NotificationCompat.CATEGORY_REMINDER
        "service" -> NotificationCompat.CATEGORY_SERVICE
        "social" -> NotificationCompat.CATEGORY_SOCIAL
        "status" -> NotificationCompat.CATEGORY_STATUS
        "system" -> NotificationCompat.CATEGORY_SYSTEM
        "transport" -> NotificationCompat.CATEGORY_TRANSPORT
        else -> null
    }

    private fun actionIcon(name: String): Int = when (name) {
        "ic_bell" -> R.drawable.ic_bell
        "ic_notification" -> R.drawable.ic_notification
        else -> R.drawable.ic_action
    }
}
