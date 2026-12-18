# Notification Workbench

Notification Workbench is a native Android laboratory for composing, posting, updating, inspecting, and cancelling notifications under this app's own package identity. It uses Kotlin, Jetpack Compose, Android notification channels, and AndroidX `NotificationCompat`. It is not a messaging client and does not verify sender identity.

## Project setup

- Android Studio project using Kotlin DSL, Java 17, `minSdk 26`, `targetSdk 37`, and `compileSdk 37`. API 37 matches the referenced Colab toolchain, which installs API 37 as its Android platform.
- `POST_NOTIFICATIONS` is requested on Android 13/API 33 and newer.
- AndroidX Core backs notification creation. Compose is used for the editor and management screens.
- Presets use a small versioned JSON repository in app-private `SharedPreferences`; notification bodies and history are not persisted by default.
- Gradle Wrapper, SDK paths, caches, build outputs, and APKs are intentionally excluded from this repository.

## Build through the Remote Android workflow

This workspace was bootstrapped from the canonical template in `/home/fury/COLAB/remote-Android`. Follow its remote ownership model: edit Kotlin/resources/build configuration locally, commit and push the app repository, then build in Colab with `colab/MasterBuild.ipynb` from the tooling repository. MasterBuild provisions JDK 17 and Android API 37, generates the Gradle Wrapper in the Colab checkout, and invokes `assembleDebug`.

The tooling notebook needs a reachable Git remote URL for this app repository. This workspace did not contain a Git repository or configured app remote when implementation began, so no APK can be reported from this environment. The documented Colab commands are:

```bash
./scripts/remote/android-build.sh build
./scripts/remote/android-build.sh test
./scripts/remote/android-build.sh lint
```

Those scripts run from the checked out tooling repository in Colab with `ANDROID_PROJECT_DIR` pointing to the synchronized app. Do not add `gradlew`, `gradle/wrapper/`, `local.properties`, `.gradle/`, `build/`, or APK files to this repository; the sync script rejects tracked Wrapper files.

## Features

- Compose standard, BigTextStyle, InboxStyle, BigPictureStyle, MessagingStyle, and decorated collapsed/expanded RemoteViews notifications.
- Edit notification ID/tag, title/body/subtext/summary, category, app-owned small icon, accent color, timestamp, visibility, public version, priority, progress, grouping, badge, timeout, and display hints. Notifications use a built-in person avatar as their large icon.
- Create and inspect channel groups and channels; configure initial channel importance, sound, vibration, lights, badge, lock-screen visibility, and bubble allowance; open Android Settings or explicitly reset a channel after confirmation.
- Add up to three local demo or inline-reply actions with distinct PendingIntent identities. Only reply PendingIntents are mutable.
- Update by reusing `(tag, ID)`, cancel one notification, or cancel all notifications from this app.
- Save and load named notification compositions directly from Compose, then edit and post them. MessagingStyle compositions store structured participants/messages and optional avatars for each participant and the local sender. The Presets page also supports update, duplicate, delete, import, and export of versioned JSON definitions.
- Show a rough editor preview, permission/capability information, effective channel readback, post result, warnings, and session-only posted identities.

## Native Android limits

The app cannot change its originating package or verified sender. Android System UI and OEM software control notification appearance. On API 26+, existing channel settings are user/system-owned; channel importance requests do not guarantee heads-up display. API 33+ requires notification permission. API 31+ constrains decorated RemoteViews. Lock-screen visibility, sound, vibration, lights, badges, DND, grouping, and action placement are subject to system and user policy. See [API_CAPABILITY_MATRIX.md](API_CAPABILITY_MATRIX.md) and the in-app Capabilities page.

## Architecture and test notes

See [ARCHITECTURE.md](ARCHITECTURE.md) for responsibility boundaries, [API_CAPABILITY_MATRIX.md](API_CAPABILITY_MATRIX.md) for field mappings, [FEATURE_STATUS.md](FEATURE_STATUS.md) for implemented/deferred scope, and [TEST_REPORT.md](TEST_REPORT.md) for what is and is not verified. The local generator in the referenced tooling repository currently expects a different package-template path than its vendored template contains; the generated temporary scaffold was repaired in `/tmp` before being copied into this app workspace. The tooling repository itself was not modified.
