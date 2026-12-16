package com.example.notificationworkbench.domain.model

enum class NotificationStyle { DEFAULT, BIG_TEXT, INBOX, BIG_PICTURE, MESSAGING, CUSTOM }
enum class ChannelSound { DEFAULT, SILENT, CUSTOM }
enum class ActionKind { DEMO, REPLY }
enum class NotificationVisibility(val platformValue: Int) { PUBLIC(1), PRIVATE(0), SECRET(-1) }

data class ChannelDraft(
    val id: String = "workbench.default",
    val name: String = "Workbench notifications",
    val description: String = "Notifications posted manually by Notification Workbench.",
    val groupId: String = "",
    val groupName: String = "Workbench",
    val importance: Int = 3,
    val sound: ChannelSound = ChannelSound.DEFAULT,
    val soundUri: String = "",
    val vibration: Boolean = false,
    val vibrationPattern: String = "0,250,150,250",
    val lights: Boolean = false,
    val lightColor: String = "#FF3D8D7A",
    val badge: Boolean = true,
    val visibility: NotificationVisibility = NotificationVisibility.PRIVATE,
    val allowBubbles: Boolean = false,
)

data class AppearanceDraft(
    val category: String = "message",
    val smallIcon: String = "ic_notification",
    val accentColor: String = "#FF3D8D7A",
    val showWhen: Boolean = true,
    val timestamp: String = "",
    val number: String = "",
    val priority: Int = 0,
    val visibility: NotificationVisibility = NotificationVisibility.PRIVATE,
    val publicTitle: String = "",
    val publicBody: String = "",
    val autoCancel: Boolean = true,
    val ongoing: Boolean = false,
    val onlyAlertOnce: Boolean = false,
    val localOnly: Boolean = false,
    val timeoutMillis: String = "",
    val progressMax: String = "0",
    val progress: String = "0",
    val progressIndeterminate: Boolean = false,
    val groupKey: String = "",
    val groupSummary: Boolean = false,
    val sortKey: String = "",
    val groupAlertBehavior: Int = 0,
    val badgeIconType: Int = 1,
    val colorized: Boolean = false,
    val chronometer: Boolean = false,
    val countdown: Boolean = false,
    val settingsText: String = "",
    val remoteInputHistory: String = "",
    val allowSystemGeneratedActions: Boolean = false,
)

data class ActionDraft(
    val key: String = java.util.UUID.randomUUID().toString(),
    val label: String = "",
    val icon: String = "ic_action",
    val kind: ActionKind = ActionKind.DEMO,
    val requestCode: String = "",
    val replyLabel: String = "Reply",
    val replyChoices: String = "",
    val allowFreeForm: Boolean = true,
    val allowGeneratedReplies: Boolean = true,
    val requireAuth: Boolean = false,
)

data class CustomLayoutDraft(
    val collapsedTitle: String = "",
    val collapsedBody: String = "",
    val expandedTitle: String = "",
    val expandedBody: String = "",
    val imageUri: String = "",
)

data class NotificationDraft(
    val id: String = "1001",
    val tag: String = "",
    val title: String = "",
    val body: String = "",
    val subtext: String = "",
    val summary: String = "",
    val largeIconUri: String = "",
    val style: NotificationStyle = NotificationStyle.DEFAULT,
    val inboxLines: String = "First line\nSecond line\nThird line",
    val bigText: String = "",
    val pictureUri: String = "",
    val conversationTitle: String = "",
    val selfName: String = "Me",
    val isGroupConversation: Boolean = false,
    val messages: String = "Alex|1700000000000|Hello from the workbench\nMe|1700000060000|This is a local test conversation",
    val channel: ChannelDraft = ChannelDraft(),
    val appearance: AppearanceDraft = AppearanceDraft(),
    val actions: List<ActionDraft> = emptyList(),
    val custom: CustomLayoutDraft = CustomLayoutDraft(),
)
