# Feature status

## Implemented in source

- Compose and post standard, BigTextStyle, InboxStyle, BigPictureStyle, MessagingStyle, and decorated collapsed/expanded RemoteViews notifications.
- Draft identity/tag, notification content, app-owned small icons, a built-in person large icon, image-picker style images, category, color, timestamp, visibility/public version, flags, grouping, timeout, progress, badge, and contextual-action hint.
- MessagingStyle uses structured participants and messages, with optional avatars for each participant and the local sender; legacy version 1 message strings migrate on load.
- Channel/group creation, initial channel settings, effective channel readback, channel settings deep links, and confirmed destructive reset.
- Up to three app-owned actions, including inline reply; explicit private receivers; per-notification/action PendingIntent identities; update by `(tag, ID)`; cancel one/all.
- API 33+ permission request and app/channel enablement checks.
- Local versioned presets, quick named save/load in Compose, synthetic examples, update/duplicate/delete, import/export one or all, and validation errors.
- Editor approximation, posted diagnostics, session-only post list, and capability/limitation explanations.

## Partially implemented or awaiting verification

- The required test source is present, but unit and instrumented tests have not run in this environment.
- Debug build and APK are pending the Remote Android Colab workflow because no app Git remote is configured.
- Real API/OEM behavior, lock-screen behavior, heads-up presentation, custom sound, lights, and hardware vibration have not been tested.
- Posted history is limited to the current UI session; only the latest local action outcome is retained, without reply text.
- URI access depends on the selected document provider. If persistent grants are unavailable, the UI warns that the file may need to be selected again after restart.
- Custom RemoteViews has collapsed and expanded layouts; no separate heads-up layout is provided.
- Channel edit controls represent proposed initial settings. Existing channel settings remain system-owned; using a new channel ID or confirmed reset is needed to apply changed initial values.

## Not implemented

- Full-screen intents, dynamic/static shortcuts, real bubble conversations, `CallStyle`, `MediaStyle`, and foreground-service notifications.
- User-configurable external intents or app-origin impersonation.
- Notification-listener access or reading notifications from other apps.
- Persistent posted-notification history or reply-text storage.
