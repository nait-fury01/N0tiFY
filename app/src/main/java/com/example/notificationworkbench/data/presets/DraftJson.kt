package com.example.notificationworkbench.data.presets

import com.example.notificationworkbench.domain.model.ActionDraft
import com.example.notificationworkbench.domain.model.ActionKind
import com.example.notificationworkbench.domain.model.AppearanceDraft
import com.example.notificationworkbench.domain.model.ChannelDraft
import com.example.notificationworkbench.domain.model.ChannelSound
import com.example.notificationworkbench.domain.model.ConversationMessageDraft
import com.example.notificationworkbench.domain.model.ConversationParticipantDraft
import com.example.notificationworkbench.domain.model.CustomLayoutDraft
import com.example.notificationworkbench.domain.model.NotificationDraft
import com.example.notificationworkbench.domain.model.NotificationStyle
import com.example.notificationworkbench.domain.model.NotificationVisibility
import com.example.notificationworkbench.domain.model.SELF_SENDER_ID
import org.json.JSONArray
import org.json.JSONObject

object DraftJson {
    const val CURRENT_VERSION = 2

    fun encode(draft: NotificationDraft): String = toObject(draft).toString(2)

    fun toObject(d: NotificationDraft): JSONObject = JSONObject()
        .put("schemaVersion", CURRENT_VERSION)
        .put("id", d.id).put("tag", d.tag).put("title", d.title).put("body", d.body)
        .put("subtext", d.subtext).put("summary", d.summary)
        .put("style", d.style.name).put("inboxLines", d.inboxLines).put("bigText", d.bigText)
        .put("pictureUri", d.pictureUri).put("conversationTitle", d.conversationTitle)
        .put("selfName", d.selfName).put("selfAvatarUri", d.selfAvatarUri)
        .put("isGroupConversation", d.isGroupConversation)
        .put("participants", JSONArray().also { array -> d.participants.forEach { array.put(participantToJson(it)) } })
        .put("messages", JSONArray().also { array -> d.messages.forEach { array.put(messageToJson(it)) } })
        .put("channel", channelToJson(d.channel))
        .put("appearance", appearanceToJson(d.appearance))
        .put("actions", JSONArray().also { array -> d.actions.forEach { array.put(actionToJson(it)) } })
        .put("custom", JSONObject().put("collapsedTitle", d.custom.collapsedTitle)
            .put("collapsedBody", d.custom.collapsedBody).put("expandedTitle", d.custom.expandedTitle)
            .put("expandedBody", d.custom.expandedBody).put("imageUri", d.custom.imageUri))

    fun decode(text: String): NotificationDraft {
        val root = JSONObject(text)
        require(root.has("schemaVersion")) { "schemaVersion: required field is missing." }
        val version = root.optInt("schemaVersion", -1)
        require(version in 1..CURRENT_VERSION) { "Unsupported preset schemaVersion $version (supported: 1..$CURRENT_VERSION)." }
        require(root.has("id")) { "id: required field is missing." }
        require(root.has("channel") && root.optJSONObject("channel") != null) { "channel: expected an object." }
        require(root.has("appearance") && root.optJSONObject("appearance") != null) { "appearance: expected an object." }
        val channelObject = root.getJSONObject("channel")
        require(channelObject.has("id") && channelObject.has("name")) { "channel.id/name: required field is missing." }
        val selfName = root.optString("selfName", "Me")
        val (participants, messages) = readConversation(root.opt("participants"), root.opt("messages"), selfName)
        return NotificationDraft(
            id = root.optString("id", "1001"), tag = root.optString("tag"), title = root.optString("title"),
            body = root.optString("body"), subtext = root.optString("subtext"), summary = root.optString("summary"),
            style = enumValue(root.optString("style"), NotificationStyle.DEFAULT, "style"),
            inboxLines = root.optString("inboxLines", ""), bigText = root.optString("bigText", ""),
            pictureUri = root.optString("pictureUri"), conversationTitle = root.optString("conversationTitle"),
            selfName = selfName, selfAvatarUri = root.optString("selfAvatarUri"),
            isGroupConversation = root.optBoolean("isGroupConversation"),
            participants = participants, messages = messages,
            channel = root.optJSONObject("channel")?.let(::channelFromJson) ?: ChannelDraft(),
            appearance = root.optJSONObject("appearance")?.let(::appearanceFromJson) ?: AppearanceDraft(),
            actions = root.optJSONArray("actions").toActionList(),
            custom = root.optJSONObject("custom")?.let { c -> CustomLayoutDraft(
                collapsedTitle = c.optString("collapsedTitle"), collapsedBody = c.optString("collapsedBody"),
                expandedTitle = c.optString("expandedTitle"), expandedBody = c.optString("expandedBody"),
                imageUri = c.optString("imageUri")) } ?: CustomLayoutDraft(),
        )
    }

    private fun participantToJson(participant: ConversationParticipantDraft) = JSONObject()
        .put("id", participant.id).put("name", participant.name).put("avatarUri", participant.avatarUri)

    private fun messageToJson(message: ConversationMessageDraft) = JSONObject()
        .put("id", message.id).put("senderId", message.senderId)
        .put("timestampMillis", message.timestampMillis).put("text", message.text)

    private fun readConversation(
        participantsValue: Any?,
        messagesValue: Any?,
        selfName: String,
    ): Pair<List<ConversationParticipantDraft>, List<ConversationMessageDraft>> {
        val participants = (participantsValue as? JSONArray)?.toParticipantList().orEmpty()
        return when (messagesValue) {
            is JSONArray -> participants to messagesValue.toMessageList()
            is String -> migrateLegacyMessages(messagesValue, selfName)
            else -> participants to emptyList()
        }
    }

    private fun JSONArray.toParticipantList(): List<ConversationParticipantDraft> =
        (0 until length()).mapNotNull { index ->
            optJSONObject(index)?.let { participant ->
                ConversationParticipantDraft(
                    id = participant.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                    name = participant.optString("name"),
                    avatarUri = participant.optString("avatarUri"),
                )
            }
        }

    private fun JSONArray.toMessageList(): List<ConversationMessageDraft> =
        (0 until length()).mapNotNull { index ->
            optJSONObject(index)?.let { message ->
                ConversationMessageDraft(
                    id = message.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                    senderId = message.optString("senderId", SELF_SENDER_ID),
                    timestampMillis = message.optString("timestampMillis"),
                    text = message.optString("text"),
                )
            }
        }

    private fun migrateLegacyMessages(
        legacy: String,
        selfName: String,
    ): Pair<List<ConversationParticipantDraft>, List<ConversationMessageDraft>> {
        val participantsByName = linkedMapOf<String, ConversationParticipantDraft>()
        val messages = legacy.lineSequence().filter(String::isNotBlank).map { row ->
            val fields = row.split('|', limit = 3)
            val senderName = fields.getOrNull(0).orEmpty()
            val senderId = if (senderName.equals(selfName, ignoreCase = true)) SELF_SENDER_ID else {
                participantsByName.getOrPut(senderName) { ConversationParticipantDraft(name = senderName) }.id
            }
            ConversationMessageDraft(
                senderId = senderId,
                timestampMillis = fields.getOrNull(1).orEmpty(),
                text = fields.getOrNull(2).orEmpty(),
            )
        }.toList()
        return participantsByName.values.toList() to messages
    }

    private fun channelToJson(c: ChannelDraft) = JSONObject()
        .put("id", c.id).put("name", c.name).put("description", c.description)
        .put("groupId", c.groupId).put("groupName", c.groupName).put("importance", c.importance)
        .put("sound", c.sound.name).put("soundUri", c.soundUri).put("vibration", c.vibration)
        .put("vibrationPattern", c.vibrationPattern).put("lights", c.lights).put("lightColor", c.lightColor)
        .put("badge", c.badge).put("visibility", c.visibility.name).put("allowBubbles", c.allowBubbles)

    private fun channelFromJson(o: JSONObject) = ChannelDraft(
        id = o.optString("id", "workbench.default"), name = o.optString("name", "Workbench notifications"),
        description = o.optString("description"), groupId = o.optString("groupId"),
        groupName = o.optString("groupName", "Workbench"), importance = o.optInt("importance", 3),
        sound = enumValue(o.optString("sound"), ChannelSound.DEFAULT, "channel.sound"), soundUri = o.optString("soundUri"),
        vibration = o.optBoolean("vibration"), vibrationPattern = o.optString("vibrationPattern", "0,250,150,250"),
        lights = o.optBoolean("lights"), lightColor = o.optString("lightColor", "#FF3D8D7A"),
        badge = o.optBoolean("badge", true), visibility = enumValue(o.optString("visibility"), NotificationVisibility.PRIVATE, "channel.visibility"),
        allowBubbles = o.optBoolean("allowBubbles"),
    )

    private fun appearanceToJson(a: AppearanceDraft) = JSONObject()
        .put("category", a.category).put("smallIcon", a.smallIcon).put("accentColor", a.accentColor)
        .put("showWhen", a.showWhen).put("timestamp", a.timestamp).put("number", a.number)
        .put("priority", a.priority).put("visibility", a.visibility.name).put("publicTitle", a.publicTitle)
        .put("publicBody", a.publicBody).put("autoCancel", a.autoCancel).put("ongoing", a.ongoing)
        .put("onlyAlertOnce", a.onlyAlertOnce).put("localOnly", a.localOnly).put("timeoutMillis", a.timeoutMillis)
        .put("progressMax", a.progressMax).put("progress", a.progress).put("progressIndeterminate", a.progressIndeterminate)
        .put("groupKey", a.groupKey).put("groupSummary", a.groupSummary).put("sortKey", a.sortKey)
        .put("groupAlertBehavior", a.groupAlertBehavior).put("badgeIconType", a.badgeIconType)
        .put("colorized", a.colorized).put("chronometer", a.chronometer).put("countdown", a.countdown)
        .put("settingsText", a.settingsText).put("remoteInputHistory", a.remoteInputHistory)
        .put("allowSystemGeneratedActions", a.allowSystemGeneratedActions)

    private fun appearanceFromJson(o: JSONObject) = AppearanceDraft(
        category = o.optString("category", "message"), smallIcon = o.optString("smallIcon", "ic_notification"),
        accentColor = o.optString("accentColor", "#FCC934"), showWhen = o.optBoolean("showWhen", true),
        timestamp = o.optString("timestamp"), number = o.optString("number"), priority = o.optInt("priority"),
        visibility = enumValue(o.optString("visibility"), NotificationVisibility.PRIVATE, "appearance.visibility"),
        publicTitle = o.optString("publicTitle"), publicBody = o.optString("publicBody"),
        autoCancel = o.optBoolean("autoCancel", true), ongoing = o.optBoolean("ongoing"),
        onlyAlertOnce = o.optBoolean("onlyAlertOnce"), localOnly = o.optBoolean("localOnly"),
        timeoutMillis = o.optString("timeoutMillis"), progressMax = o.optString("progressMax", "0"),
        progress = o.optString("progress", "0"), progressIndeterminate = o.optBoolean("progressIndeterminate"),
        groupKey = o.optString("groupKey"), groupSummary = o.optBoolean("groupSummary"), sortKey = o.optString("sortKey"),
        groupAlertBehavior = o.optInt("groupAlertBehavior"), badgeIconType = o.optInt("badgeIconType", 1),
        colorized = o.optBoolean("colorized"), chronometer = o.optBoolean("chronometer"),
        countdown = o.optBoolean("countdown"), settingsText = o.optString("settingsText"),
        remoteInputHistory = o.optString("remoteInputHistory"),
        allowSystemGeneratedActions = o.optBoolean("allowSystemGeneratedActions"),
    )

    private fun actionToJson(a: ActionDraft) = JSONObject().put("key", a.key).put("label", a.label)
        .put("icon", a.icon).put("kind", a.kind.name)
        .put("requestCode", a.requestCode).put("replyLabel", a.replyLabel).put("replyChoices", a.replyChoices)
        .put("allowFreeForm", a.allowFreeForm).put("allowGeneratedReplies", a.allowGeneratedReplies)
        .put("requireAuth", a.requireAuth)

    private fun actionFromJson(o: JSONObject) = ActionDraft(
        key = o.optString("key").ifBlank { java.util.UUID.randomUUID().toString() },
        label = o.optString("label"), icon = o.optString("icon", "ic_action"),
        kind = enumValue(o.optString("kind"), ActionKind.DEMO, "action.kind"),
        requestCode = o.optString("requestCode"), replyLabel = o.optString("replyLabel", "Reply"),
        replyChoices = o.optString("replyChoices"), allowFreeForm = o.optBoolean("allowFreeForm", true),
        allowGeneratedReplies = o.optBoolean("allowGeneratedReplies", true),
        requireAuth = o.optBoolean("requireAuth"),
    )

    private fun JSONArray?.toActionList(): List<ActionDraft> = if (this == null) emptyList() else
        (0 until length()).mapNotNull { index -> optJSONObject(index)?.let(::actionFromJson) }.take(3)

    private inline fun <reified T : Enum<T>> enumValue(value: String, fallback: T, field: String): T {
        if (value.isBlank()) return fallback
        return enumValues<T>().firstOrNull { it.name.equals(value, ignoreCase = true) }
            ?: throw IllegalArgumentException("$field: unsupported choice '$value'.")
    }
}
