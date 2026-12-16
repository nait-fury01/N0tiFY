# Agent Brief: Complete Notification Workbench — Native Android Notification Laboratory

## 1. Role and mission

You are a senior Android engineer responsible for taking the supplied Kotlin project, **Notification Workbench**, and turning it into a reliable, well-structured Android application for manually constructing, posting, updating, inspecting and cancelling notifications through Android's native notification APIs.

The user wants to understand and exercise the level of control Android actually exposes over notifications. The app is a **notification development/test laboratory**, not a messaging client and not an attempt to impersonate another installed app. A notification must always be posted under this app's real package identity. A user-entered title such as `KENYA POWER` or `REVERSAL` is only the notification title; it must never be presented as changing the originating package, application label or verified sender identity.

Do not build a thin wrapper around Termux. Use Kotlin and Android's notification framework directly, preferably AndroidX `NotificationCompat` for compatibility and platform APIs when a feature is not covered by AndroidX.

Your first action is to inspect the complete supplied project and README. Preserve the working code and existing functionality unless there is a clear reason to change it. Do not discard the current implementation and replace it with an unrelated demo.

## 2. Product outcome

Deliver a buildable Android Studio project with a polished, manual notification composer. A user must be able to open the app, configure notification and channel properties through ordinary UI controls, preview an approximation, and press **Post notification**. The user must not need to edit Kotlin source, use ADB, or write shell commands to make a notification.

The application should expose notification structure at a granular level, not just a title and body. Organize the composer into logical sections or tabs so the form is comprehensive without becoming an unusable wall of inputs. Use progressive disclosure for advanced properties.

Core outcomes:

1. Compose and post a standard notification.
2. Compose and post several expanded notification styles.
3. Compose a decorated custom `RemoteViews` notification with separate collapsed and expanded layouts.
4. Configure notification channel properties and explain which settings become system/user-owned after channel creation.
5. Add up to three interactive actions, including inline reply where supported.
6. Update an existing notification by reusing its integer notification ID.
7. Cancel one notification or all notifications belonging to this app.
8. Save, duplicate, edit, import and export notification definitions as JSON presets.
9. Show the effective configuration, permission state, channel state and known platform limitations.
10. Build and test on real Android versions, documenting where the OS or an OEM changes behavior.

## 3. Technical baseline

Inspect the supplied Gradle configuration first. The starter is configured for:

- Kotlin.
- Jetpack Compose UI and Material 3.
- AndroidX Core `NotificationCompat`.
- `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`.
- Java 17 bytecode.
- Android 8.0+ runtime support.

Keep dependency versions mutually compatible. Upgrade them only when needed and document why. Do not blindly use alpha/beta dependencies for production features. Ensure the Android Gradle Plugin version supports the configured compile SDK. If you change target SDK, explain the behavior changes and test them.

Use platform `NotificationManager` and `NotificationChannel` APIs for channel management. Use `NotificationManagerCompat` and `NotificationCompat.Builder` for cross-version notification creation where suitable. Where a feature is platform-only, branch by `Build.VERSION.SDK_INT` and document the minimum API level.

## 4. Required architecture and separation of concerns

Refactor toward a maintainable structure. Suggested package boundaries (names can be adjusted, responsibilities cannot):

```text
app/
  data/
    presets/                 # JSON serialization, import/export, preset repository
    history/                 # optional local posted-notification history
  domain/
    model/                   # NotificationDraft, ChannelDraft, ActionDraft, StyleDraft
    validation/              # validation results and platform capability checks
    usecase/                 # post, update, cancel, create/reset channel, preview
  platform/
    notifications/           # NotificationFactory / NotificationPoster
    channels/                # NotificationChannelManager
    permissions/             # notification + optional capability permissions
    actions/                 # PendingIntent and RemoteInput builders
    media/                   # URI access and image decoding
  receiver/
    NotificationActionReceiver.kt
    NotificationDeleteReceiver.kt
  ui/
    composer/
    channels/
    presets/
    history/
    components/
    theme/
```

### Architecture rules

- UI composables must not directly construct or post Android `Notification` objects.
- Keep a platform-independent notification draft model. Avoid storing `Context`, `Bitmap`, `PendingIntent`, `Notification`, or `RemoteViews` inside the draft.
- Keep Android framework translation in the notification platform layer.
- Separate channel creation/configuration from notification creation/posting.
- Separate action construction and `PendingIntent` creation from UI state.
- Centralize API-level checks in capability helpers rather than scattering them randomly through composables.
- Validate data before calling platform APIs. Return explicit success/error results, not silent fallbacks.
- Do not swallow exceptions using empty `runCatching` blocks. Convert failures into a useful UI message and preserve enough diagnostic detail for troubleshooting.
- Keep composables small and reusable. Use a ViewModel or equivalent state holder for composer state, permission state, async image loading and preset state.
- Preserve one-way data flow. UI changes update the draft; use cases translate and execute it.
- Use stable IDs for dynamic action/message rows.
- Add unit tests for validation, preset serialization and mapping logic; add instrumented tests for actual notification posting where possible.

## 5. App navigation and user experience

Build a clear interface with a compact top-level navigation model such as:

- **Compose** — primary manual notification builder.
- **Presets** — saved JSON definitions and examples.
- **Channels** — channels known to this app and links to their Android settings pages.
- **Posted** — notifications posted by this app during the current process/session or a locally persisted history.
- **Capabilities** — permission state, OS capability matrix and explanations of what the app cannot control.

The primary Compose screen must remain easy to use on a phone. Use sections, cards, accordions, tabs or stepper-style groups. Include a persistent or clearly visible Post action. Avoid requiring users to scroll through every optional advanced field for a basic notification.

### Required composer sections

#### A. Notification identity and channel selection

UI controls:

- Notification ID: integer input, validated. Reusing the same ID within the same tag replaces/updates the existing notification.
- Optional notification tag: string input. Support the `(tag, id)` overload as well as the plain ID overload; explain how identity differs.
- Channel ID.
- Channel display name.
- Channel description.
- Channel group ID (optional, with channel-group creation support).
- Channel importance: `NONE`, `MIN`, `LOW`, `DEFAULT`, `HIGH`, `MAX` where supported.
- Existing-channel detection and current system settings summary.
- Explicit channel reset/recreate action with a warning that deleting a channel discards user-modified channel settings and channel history.
- Button to open the app's channel settings in Android Settings.

#### B. Basic content

Expose:

- Title.
- Content/body.
- Subtext.
- Summary text.
- Category, with valid Android category options.
- Small icon selection from valid, app-owned monochrome notification icons.
- Large icon image picker.
- Accent color (validate formats such as `#RRGGBB` and `#AARRGGBB`).
- Optional custom timestamp / `when` value.
- Show timestamp toggle.
- Notification number.

The notification's small icon is mandatory. Never pass an arbitrary image URI as a small icon: the small icon must be an app-owned drawable/resource designed for notification rendering.

#### C. Notification styles
> Most of the notifications fall under BigTextStyle (when expanded to show long or multiline SMS/alert bodies) and Default (when collapsed to a single-line title and truncated preview);

At minimum provide style selection and style-specific editors for:

1. **Default** — standard title/content layout.
2. **BigTextStyle** — expanded title, long multiline text and summary.
3. **InboxStyle** — a repeatable ordered list of lines, title and summary.
4. **BigPictureStyle** — selected image, expanded title, summary and optional large icon.
5. **MessagingStyle** — conversation title, self/participant identities, ordered messages, sender and timestamps. Make it possible to choose group conversation behavior and include the appropriate `Person` metadata.
6. **Decorated custom RemoteViews** — separate collapsed, expanded and optional heads-up layouts with editable text, images, visibility and supported buttons.

For custom RemoteViews:

- Keep layouts responsive to notification width and font scaling.
- Use standard notification text appearance and accessible content descriptions.
- Do not use tiny text, fixed screen assumptions or unreadable background images.
- Use `DecoratedCustomViewStyle` where appropriate.
- Explain that fully custom notification layouts are restricted on Android 12/API 31 and later. Android System UI owns the surrounding template and can constrain/reflow the custom content.
- Do not promise the preview is identical to System UI.

Add support for further platform styles only when the feature's prerequisites can be genuinely satisfied. See section 10 for CallStyle and MediaStyle.

#### D. Appearance and display behavior

Expose, where applicable:

- Priority (clearly label as mainly relevant to Android 7.1/API 25 and lower; on Android 8/API 26+ channel importance controls interruption behavior).
- Visibility: `PUBLIC`, `PRIVATE`, `SECRET`.
- Public version notification (title/content shown when private content is hidden on a lock screen).
- Accent color and colorized flag, with explanation that colorization is restricted/ignored for many ordinary notifications.
- Badge icon type: small, large or none.
- Show timestamp.
- Chronometer and count-down chronometer only where supported by the chosen API level.
- Auto-cancel.
- Ongoing/non-dismissible flag (explain that system policy can still affect dismissal).
- Only-alert-once.
- Local-only.
- Timeout after a chosen duration.
- Progress: maximum, current progress, indeterminate mode.
- Group key, group summary, sort key and group alert behavior (`ALL`, `CHILDREN`, `SUMMARY`).
- Shortcut ID, only if it references a real published shortcut.
- Remote-input history lines.
- System-generated contextual action toggle.
- Settings text where supported.

Only expose values that map to real API calls. If a field is a hint, legacy property, ignored property or requires another platform object, label it accurately.

#### E. Channel-level controls

Provide a dedicated channel editor with:

- Channel ID, name and description.
- Importance.
- Sound: default, silent, or selected custom sound `content://` URI using the Android document picker. Preserve URI permissions when appropriate. Do not accept arbitrary filesystem paths as if they were content URIs.
- Audio attributes / usage appropriate for notification sounds.
- Vibration enabled/disabled and custom vibration pattern.
- Notification light enabled/disabled and light color where supported by the device.
- Show badge.
- Lock-screen visibility.
- Allow bubbles where supported.
- Channel group membership.
- Channel settings deep-link.

Channel immutability must be handled correctly:

- After a channel is created, many properties are not mutable by the app. Do not display changed form values as if the system accepted them.
- Read back existing channel values from `NotificationManager.getNotificationChannel()` and show the effective values.
- Offer a clear, destructive reset/recreate workflow requiring confirmation.
- Prefer creating a new channel ID when the intended behavior configuration is materially different.
- The user can still change settings in Android Settings; the app must not fight those preferences.
- Do not attempt to bypass Do Not Disturb, user channel blocks, policy controls or OEM restrictions.

#### F. Actions and interaction

Allow 0–3 or more configurable action rows, with a sensible maximum and validation. Each action should expose:

- Label.
- Icon resource.
- Action kind: open Activity, BroadcastReceiver, service where legally/technically appropriate, inline reply (`RemoteInput`), or a declared in-app demo action.
- Unique request code / PendingIntent identity strategy.
- Semantic action where supported.
- Whether it shows the app UI.
- Whether generated replies are allowed.
- Whether authentication is required, when supported.
- Optional `RemoteInput` label, choices, free-form input and MIME data types where applicable.

Also expose:

- Content intent: what tapping the notification body does.
- Delete intent: what happens when the user dismisses the notification.
- Up to three action buttons in standard layouts as required by Android templates.
- Optional action result log in the app.

Security requirements:

- Use explicit intents to app-owned components.
- Mark app-private receivers `android:exported="false"` unless there is a documented reason otherwise.
- Use immutable PendingIntents by default. Use mutable PendingIntents only where required for inline reply or a documented platform feature.
- Avoid PendingIntent collisions: use unique request codes, action strings and appropriately scoped data URIs.
- Never allow arbitrary input text to become an implicit external intent or arbitrary shell command.
- Keep all demo actions local to the app unless the user explicitly configures a safe, well-defined destination.

#### G. Advanced/optional controls

Evaluate and expose only when they can be implemented and tested correctly:

- `setForegroundServiceBehavior` for actual foreground-service notifications (do not add a fake FGS just to gain a display option).
- Full-screen intent as an advanced, disabled-by-default feature, with exact eligibility/permission explanations and no misleading promise that it will launch an Activity.
- Bubble metadata only when a real dynamic/static shortcut, valid conversation metadata, channel bubble allowance and supported device behavior are configured.
- `CallStyle` only for a valid call scenario meeting the platform's requirements.
- `MediaStyle` only with a real `MediaSession` and meaningful playback state/actions.
- Person metadata and conversation shortcuts for messaging notifications.
- Badge and shortcut interactions.
- Notification grouping and summaries.

Do not implement restricted or privileged behaviors as a generic arbitrary-notification switch. Do not use full-screen intents for ordinary messages or promotional notifications. The app is a test workbench, not a mechanism for bypassing Android user attention controls.

## 6. Permission and platform capability handling

- Declare `POST_NOTIFICATIONS` and request it at runtime on API 33+ before posting ordinary notifications.
- Show permission state in the UI and explain how to open the system app notification settings if denied.
- Check whether notifications are enabled for the app.
- Check channel importance and whether the selected channel is blocked.
- Never claim a notification posted successfully if permission or a channel block prevents it.
- Handle API-specific methods using explicit SDK guards.
- Do not request unrelated permissions.
- Full-screen intent access is a separate, policy-controlled capability on modern Android. Make it opt-in, explain the eligibility model, check the actual capability before attempting it, and omit it if it cannot be used correctly.
- Media, call, conversation, bubble, and foreground-service behaviors have prerequisites beyond a single Boolean property. Show these prerequisites in the UI.

## 7. Manual JSON definitions, presets and persistence

The user should be able to construct a notification manually in the app and optionally store that definition.

Implement:

- A versioned JSON schema for `NotificationDraft` / notification definitions.
- Save preset, update preset, duplicate preset, delete preset.
- Import one JSON file using the Storage Access Framework / Android document picker.
- Export one definition or all selected presets to JSON.
- Validate imported JSON and report field-level errors.
- Unknown future schema fields should not crash older app versions; either preserve them or report that they were ignored.
- Do not store Android framework objects in JSON. Store URI strings, enumerated choices and primitive values.
- Support example presets such as BigText token-style data, short reversal-style alert, InboxStyle, MessagingStyle and custom RemoteViews. These are synthetic examples, not impersonations of real senders.
- Store data locally. No account, server or network connection is required.

Use DataStore or Room if appropriate; for a small first version, a well-structured local JSON repository is acceptable. Explain the choice.

## 8. Preview and diagnostic experience

Provide two separate experiences:

1. **Editor preview** — a rough, in-app representation of the current draft.
2. **Posted diagnostics** — the app's effective inputs and result after posting.

Do not call the first a pixel-perfect Android notification preview. Notification System UI varies across API levels, device manufacturers, display sizes, theme, font scale, channel settings and user preferences.

For each post, show:

- Notification tag and ID.
- Channel ID and the effective existing/new channel configuration.
- Style selected.
- API-level branches used.
- Permission state.
- Posting success/failure.
- Warnings when an option is ignored, deprecated, restricted, unavailable or overridden by channel/user settings.

Optionally provide a troubleshooting screen that explains likely causes of missing sound, no heads-up banner, hidden lock-screen text, no badge, or unexpected collapsed/expanded presentation.

## 9. Validation rules

At minimum:

- Notification ID must parse as an integer and be in the supported range for the posting overload chosen.
- Channel ID and required channel name must be nonblank.
- Reject invalid colors with a field-level error.
- Validate timestamp, timeout, number and progress inputs.
- Progress current must be clamped to or validated against maximum.
- InboxStyle must have valid line entries; MessagingStyle rows must parse into sender/message pairs and receive meaningful timestamps.
- BigPictureStyle requires an accessible selected image URI; report failures to decode/load.
- Custom sound requires a supported URI and accessible permission.
- RemoteInput requires a valid action configuration.
- Do not create a reply action with a non-mutable PendingIntent.
- Do not make all PendingIntents mutable.
- Do not create a bubble configuration with a nonexistent shortcut ID and claim it is functional.
- Clearly warn when channel settings already exist and are not changed by the draft.

## 10. Native Android constraints that must be documented in-app

The user explicitly wants granular control, but the application must be technically accurate. Make these limitations visible in the app and documentation:

1. **Package identity:** Notifications are attributed to the posting app/package. The composer cannot choose another installed app as the origin. Title text is not sender authentication.
2. **Android System UI ownership:** The OS and OEM decide notification header, app icon/name, row height, typography, grouping, placement, action arrangement, collapsed/expanded transition, heads-up appearance and several visual details.
3. **Notification channels:** On API 26+, importance and most alert behavior are controlled by the channel. Channel configuration is largely immutable after creation; user changes take precedence. A new channel or explicit destructive reset may be needed to change initial settings.
4. **Runtime permission:** API 33+ uses `POST_NOTIFICATIONS` for ordinary notifications.
5. **Custom layouts:** API 31+ does not support arbitrary completely custom notification surfaces in the old way. Use decorated custom views and expect system-provided decoration and size constraints.
6. **Priority vs importance:** Legacy priority primarily affects older Android versions. Channel importance applies on API 26+.
7. **Heads-up notifications:** A high importance channel is a request for attention, not a guarantee. DND, user choices, ranking, device configuration and OEM behavior apply.
8. **Lock screen visibility:** Visibility and public version are requests interpreted alongside secure-lock-screen/user policy.
9. **Sound/vibration/lights:** Channel configuration, user preferences, device hardware, DND and OEM behavior control the result.
10. **Bubble notifications:** Require valid conversation/shortcut and user/system opt-in. `setAllowBubbles` alone does not create a working bubble.
11. **Full-screen intents:** Reserved for genuinely urgent experiences such as calls/alarms and subject to special access/eligibility. Do not offer this as a general way to force an app to the foreground.
12. **CallStyle:** Requires a valid call-style notification and associated call state/integration.
13. **MediaStyle:** Requires a real media session and playback state/actions.
14. **Foreground service notifications:** Must correspond to an actual foreground service and satisfy applicable platform rules.
15. **Exact appearance:** No public API gives an ordinary app total control over every notification pixel or guarantees identical rendering across devices.

## 11. Security and privacy

- All presets and notification data should remain on-device unless an explicit export/share action is chosen.
- Do not collect SMS, call-log, contacts or notification-listener access as part of this project. This app posts its own notifications only.
- Do not request Notification Listener access; it is not required to post notifications.
- Do not request broad storage permission. Use SAF/photo picker URIs.
- Do not include analytics or network calls unless requested separately.
- Make it clear that test notification text may appear on the lock screen or other connected devices depending on Android settings.
- Avoid storing sensitive test text in logs or diagnostic history by default.

## 12. Testing requirements

### Build and static checks

- Run Gradle sync.
- Build debug APK.
- Run unit tests and lint.
- Resolve compiler errors, resource errors, manifest issues and dependency conflicts.
- Record exact commands and results.

### Version coverage

Test at minimum on:

- API 26 or 28: channels and legacy/compat rendering.
- API 32: pre-runtime permission behavior.
- API 33: notification runtime permission allow/deny flows.
- API 34/35/36: modern notification behavior and special-access changes.

If physical devices are not available, use emulators and state which OEM-specific behavior remains untested.

### Functional test matrix

1. Post a standard notification.
2. Post again with the same ID and confirm it updates rather than duplicates.
3. Post two IDs and confirm they coexist.
4. Cancel by ID and cancel all.
5. Post BigText with several paragraphs and line breaks.
6. Post InboxStyle with several lines.
7. Post BigPicture with valid and invalid image URIs.
8. Post MessagingStyle with multiple senders and timestamps.
9. Post decorated RemoteViews in collapsed and expanded states.
10. Exercise all three action slots.
11. Exercise inline reply and verify that the receiver handles the reply safely.
12. Verify action PendingIntents do not collide between notifications.
13. Test group summary/children and each group alert behavior.
14. Test progress determinate and indeterminate.
15. Test public/private/secret visibility with actual lock-screen settings.
16. Test sound, vibration, lights, badge and importance with a new channel.
17. Edit an existing channel without reset and confirm the app does not claim the system value changed.
18. Reset a channel after an explicit warning and verify a new configuration is applied.
19. Deny notification permission and confirm the app does not claim success.
20. Disable all app notifications or a channel in Android Settings and verify that the UI detects/reports the condition.
21. Test large font, dark theme, landscape and smaller screens.
22. Test app relaunch and preset persistence.
23. Test invalid imported JSON and unsupported schema versions.

## 13. Deliverables

Provide:

1. Complete Android Studio project source.
2. Debug APK if the environment supports building it.
3. `README.md` with setup, architecture, limitations, build and run instructions.
4. `ARCHITECTURE.md` showing the orchestration and responsibility boundaries.
5. `API_CAPABILITY_MATRIX.md` listing each user-facing field, platform API, minimum API level, whether it is a hint/immutable/user-controlled, and known restrictions.
6. `TEST_REPORT.md` with device/API versions, tests executed, passed/failed/blocked status and evidence.
7. A list of completed, partially completed and not implemented features.
8. No claims of device testing or build success unless actually performed.

## 14. Definition of done

The task is complete only when:

- The project builds successfully with a documented Gradle command.
- The app launches on a supported Android version.
- The manual composer can post at least all six required styles.
- The user can configure the major notification and channel properties listed above without editing source code.
- Posting, updating and cancelling work.
- At least three notification actions and inline reply behave correctly.
- Channel creation and immutable-channel behavior are handled truthfully.
- Runtime notification permission behavior is correct.
- JSON presets can be saved, loaded, imported and exported.
- The app clearly distinguishes configurable inputs from system-controlled rendering.
- Tests and documentation reflect actual verified behavior, not assumptions.

## 15. Execution sequence

Work in this order and keep the project buildable after each phase:

**Phase 1 — Inspect and baseline**
- Inspect every existing source/resource/build file.
- Build the starter project; identify compile/runtime issues.
- Write a short baseline audit before major refactoring.

**Phase 2 — Domain model and validation**
- Define the full notification/channel/action draft model.
- Add validation and a capability matrix.
- Add unit tests for parsing, validation and API mapping.

**Phase 3 — Platform notification engine**
- Implement channel manager and notification factory/poster.
- Implement all standard styles and custom RemoteViews.
- Implement content/delete/action PendingIntents and inline RemoteInput.
- Add cancellation, update, grouping and diagnostics.

**Phase 4 — UI composer**
- Implement the manual sections and progressive disclosure.
- Make controls reflect actual platform capabilities and API levels.
- Implement permission flows, previews, channel-settings links and error states.

**Phase 5 — Presets and persistence**
- Implement JSON schema/versioning and import/export.
- Add example presets and preset management UI.

**Phase 6 — Advanced capabilities**
- Assess shortcuts, bubbles, CallStyle, MediaStyle and full-screen intent individually.
- Implement only valid flows with prerequisites and real system integration.
- Leave unsupported or ineligible capabilities visibly unavailable with explanations.

**Phase 7 — Test and document**
- Execute the test matrix.
- Build debug APK.
- Complete architecture, capability and test documentation.
- Deliver the project and a truthful completion report.

## 16. Final response format

At completion, report:

- What was implemented.
- What was improved from the starter.
- Build status and exact build command.
- APK path, if generated.
- Device/API versions actually tested.
- Known limitations and untested areas.
- Files created or changed.
- Any work intentionally deferred and why.

Do not ask the user to restate requirements already captured in this brief. Make reasonable engineering decisions, document them, and continue through all phases that can be completed in the available environment.
