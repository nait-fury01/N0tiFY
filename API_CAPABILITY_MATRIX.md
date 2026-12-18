# API capability matrix

Minimum runtime is API 26. “Hint” means Android may ignore or reinterpret the value. Existing channel settings are read from Android and are not presented as changed by draft edits.

| User-facing field | Mapping | Minimum API | Ownership / limits |
|---|---|---:|---|
| Notification ID and optional tag | `NotificationManagerCompat.notify(tag, id, notification)` | 26 | `(tag, ID)` identifies replacement/update. Origin remains this package. |
| Channel ID/name/description/group | `NotificationChannel`, `NotificationChannelGroup` | 26 | Initial channel values; existing values are user/system-owned. |
| Channel importance | `NotificationChannel.importance` | 26 | User may change/block it; heads-up is not guaranteed. |
| Channel default/silent/custom sound | `NotificationChannel.setSound` + notification `AudioAttributes` | 26 | Channel-owned; custom sound must be an accessible `content://` URI. Hardware, DND, and user settings apply. |
| Channel vibration/pattern | `enableVibration`, `vibrationPattern` | 26 | Channel-owned and device/user controlled. |
| Channel lights/color | `enableLights`, `setLightColor` | 26 | Device hardware/OEM may ignore. |
| Channel badge | `setShowBadge` | 26 | Launcher and user policy apply. |
| Channel lock-screen visibility | `setLockscreenVisibility` | 26 | User lock-screen policy applies. |
| Channel bubble allowance | `setAllowBubbles` | 29 | Hint only; needs conversation/shortcut/user approval; this app does not publish shortcuts. |
| Title/body/subtext/summary/category | `NotificationCompat.Builder` fields | 26 | System controls final presentation and truncation. |
| Small icon | App-owned vector resources via `setSmallIcon` | 26 | Required; arbitrary image URIs are never used as small icons. |
| Large icon | Built-in person vector rendered to a 192 × 192 `Bitmap` | 26 | Android System UI controls placement; standard templates commonly put it on the right. |
| BigPicture image | Selected document URI decoded to `Bitmap` | 26 | URI must remain accessible and image decodable. |
| BigTextStyle / InboxStyle | `NotificationCompat.BigTextStyle` / `InboxStyle` | 26 | System controls collapsed/expanded rendering. |
| MessagingStyle | `NotificationCompat.MessagingStyle` + structured participant/message drafts and per-sender `Person` icons | 26 | Android controls avatar rendering. Sender names are local metadata and do not verify identity. |
| Decorated custom content | `RemoteViews` + `DecoratedCustomViewStyle` | 26 | API 31+ System UI decorates/constrains content and owns the shell. |
| Accent color/colorized | `setColor`, `setColorized` | 26 | Colorization is restricted or ignored for many notifications. |
| Timestamp/showWhen/number | `setWhen`, `setShowWhen`, `setNumber` | 26 | System UI may alter display. |
| Priority | `setPriority` | 26 | Mainly meaningful through API 25; channel importance controls API 26+. |
| Lock-screen visibility/public version | `setVisibility`, `setPublicVersion` | 26 | Request interpreted with secure lock-screen and user policy. |
| Auto-cancel/ongoing/only-alert-once/local-only | Corresponding `NotificationCompat.Builder` setters | 26 | Ongoing is not guaranteed non-dismissible; local-only affects bridging hints. |
| Timeout | `setTimeoutAfter` | 26 | System removes after elapsed timeout where supported. |
| Progress | `setProgress` | 26 | Values validated; indeterminate is a platform display hint. |
| Group key/summary/sort/alert behavior | `setGroup`, `setGroupSummary`, `setSortKey`, `setGroupAlertBehavior` | 26 | System may regroup/reorder notifications. |
| Badge icon type | `setBadgeIconType` | 26 | Launcher/user policy applies. |
| Chronometer/countdown | `setUsesChronometer`; `setChronometerCountDown` | 26 (app floor; countdown method exists from 24) | Display remains system controlled. |
| Settings text | `setSettingsText` | 26 | System may display it only in supported surfaces. |
| System-generated contextual actions | `setAllowSystemGeneratedContextualActions` | 26 | Hint; Android chooses if appropriate. |
| Action buttons | `NotificationCompat.Action` | 26 | Standard templates typically show at most three. |
| App-owned action icon and generated-reply choice | `IconCompat` and `Action.Builder.setAllowGeneratedReplies` | 26 | Icons are selected from this app's resources; generated replies only apply to `RemoteInput` actions. |
| Inline reply | `RemoteInput` on an explicit mutable broadcast PendingIntent | 26 | Mutable only for the reply action; actual affordance depends on System UI. |
| Require authentication | `Action.Builder.setAuthenticationRequired` | 31 | Android may require unlock before delivering the action intent. |
| Content/delete intent | Explicit app `Activity`/private `BroadcastReceiver` | 26 | Tapping opens this app; dismissal writes a local event. |
| Runtime permission | `POST_NOTIFICATIONS` | 33 | Required for ordinary notifications when target/API behavior applies. |
| Full-screen intent, CallStyle, MediaStyle, FGS notification | Not exposed | — | Needs an eligible urgent call/alarm, real call state, MediaSession, or actual foreground service. |
