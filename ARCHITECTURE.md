# Architecture

## Runtime flow

```text
Compose screens and app state
        │ NotificationDraft updates / explicit user actions
        ▼
DraftValidator ─────────────── PresetRepository + DraftJson
        │ valid draft                    │ SharedPreferences / SAF JSON
        ▼                                ▼
NotificationPoster                 app-private preset definitions
   ├─ ChannelManager → NotificationManager / NotificationChannel
   ├─ NotificationCompat.Builder / styles / RemoteViews
   ├─ PendingIntent + RemoteInput → private BroadcastReceivers
   └─ NotificationManagerCompat.notify(tag, id, notification)
```

## Responsibilities

- `domain/model/NotificationDraft.kt` contains serializable primitive draft structures and enums. It does not retain `Context`, `Notification`, `RemoteViews`, `Bitmap`, `PendingIntent`, or `Uri` objects.
- `domain/validation/DraftValidator.kt` checks identifiers, color formats, numeric ranges, styles, messages, actions, vibration patterns, and URI schemes before platform calls.
- `data/presets/DraftJson.kt` owns the version-1 JSON representation. It stores only primitive values, enum strings, ordered rows, and URI strings. Unknown properties are ignored; unsupported future versions are rejected.
- `data/presets/PresetRepository.kt` stores locally in app-private `SharedPreferences`, seeds synthetic examples on first launch, and imports/exports through the Storage Access Framework. A small JSON store avoids a database dependency for a handful of definitions.
- `platform/notifications/ChannelManager.kt` creates channel groups/channels only when absent, reads the effective platform values, and exposes explicit deletion for the UI's confirmation flow. It does not try to mutate an existing channel.
- `platform/notifications/NotificationPoster.kt` translates drafts to AndroidX notifications, loads bounded image bitmaps on an IO coroutine, checks app permission/notification enablement/channel blocks, creates unique explicit PendingIntents, posts, and returns diagnostics.
- `receiver/NotificationActionReceiver.kt` handles local demo actions and inline reply without persisting reply text. `NotificationDeleteReceiver.kt` records a local dismissal event.
- `ui/WorkbenchApp.kt` holds Compose screen state and routes user intent to the repository/platform layer. Composables do not build or post Android `Notification` objects. The app state is the UI state holder for this first version; history is in-memory for the current screen session.

## Identity and PendingIntent rules

Notification identity uses the optional tag and integer ID overload. Content, delete, and action intents target components in this package. Their action/data/request-code identities are scoped to the notification and action. All PendingIntents are immutable except the specific inline-reply PendingIntent that Android must fill with `RemoteInput` results. Receivers are `exported=false`.

## Persistence and privacy

Presets stay in app-private preferences. SAF grants read access to selected image/sound URIs where the provider permits persistent grants. No notification-listener access, account, server, network, analytics, SMS, contacts, call log, or broad storage permission is used. Posted identity history is session-only; reply content is not stored.

## Boundaries

This version omits full-screen intents, shortcut creation, bubbles beyond the channel allowance hint, CallStyle, MediaStyle, and foreground-service notifications because those require real use-case objects and platform eligibility. The UI explains these prerequisites rather than exposing arbitrary toggles.
