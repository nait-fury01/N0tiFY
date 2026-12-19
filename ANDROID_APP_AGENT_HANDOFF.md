# Android App Agent Handoff: Kotlin, Compose, and Colab Builds

Use this guide when another agent is asked to create or modify a separate Android app and build it with the existing Google Colab workflow. The app's requirements come from the user task; this file describes the project setup, coding boundaries, local resources, and remote build process.

## 1. Keep the app and tooling repositories separate

There are three distinct locations:

1. **The new app repository** is the source of truth for that app. It contains Kotlin source, Android resources, the manifest, Gradle project configuration, tests, and app documentation. Work on the user's intended app repository, preserving its existing Git history and uncommitted changes.
2. **The Android tooling repository** is `/home/fury/COLAB/remote-Android` (upstream: `https://github.com/nait-furry/COLAB-android-dev.git`). It contains the canonical starter template, the local project generator, Colab notebooks, and remote build scripts. Do not modify it to work around an app implementation issue.
3. **The Colab runtime** is temporary. It checks out the app repository, installs the pinned Android toolchain, generates the Gradle Wrapper, builds, and offers the APK for download. Do not use it as the durable source checkout or author app changes there.

The current project at `/home/fury/termux/messagingV1/kotlin-notification-handler` is the Notification Workbench app, not a general starter. It can demonstrate Kotlin/Compose patterns, but the other app must have its own repository, package/application ID, UI, resources, and product behavior. Do not copy the Workbench's notification-specific implementation or app icon unless the user explicitly asks for that.

## 2. Local resources to consult

Use these checked-in resources as the authoritative local references:

| Resource | Use |
|---|---|
| `/home/fury/COLAB/remote-Android/templates/android-kotlin-compose-template/` | Canonical Kotlin + Jetpack Compose starter, including the app module, manifest, theme, strings, and Gradle configuration. |
| `/home/fury/COLAB/remote-Android/scripts/local/create-android.sh` | Creates a new app from that template, substitutes the package/name/SDK values, and optionally initializes Git. |
| `/home/fury/COLAB/remote-Android/colab/MasterBuild.ipynb` | Normal end-to-end entry point for the Colab build and APK download. |
| `/home/fury/COLAB/remote-Android/scripts/remote/toolchain.env` | Single source for the JDK, Android platform, Build Tools, and Gradle pins. |
| `/home/fury/COLAB/remote-Android/scripts/remote/setup-android-colab.sh` | Provisions Java and Android SDK tools inside Colab. |
| `/home/fury/COLAB/remote-Android/scripts/remote/sync-project.sh` | Clones or fast-forwards the app checkout and checks its structure. |
| `/home/fury/COLAB/remote-Android/scripts/remote/android-build.sh` | Generates the remote Wrapper and exposes supported Gradle tasks. |
| `/home/fury/COLAB/remote-Android/docs/REMOTE_ANDROID_COLAB_DOCUMENTATION.md` and `docs/Prompt.md` | Detailed build ownership, setup, version pins, and troubleshooting contract. |
| `/home/fury/termux/messagingV1/kotlin-notification-handler/ARCHITECTURE.md` | Example of separating Compose, domain, data, and Android platform code in an app that needs those layers. |

For the current app's reusable architectural examples, inspect `app/src/main/java/com/example/notificationworkbench/` selectively: `ui/WorkbenchApp.kt` for Compose/state patterns, `domain/model/NotificationDraft.kt` for data-only models, `domain/validation/DraftValidator.kt` for pre-platform validation, and `data/presets/` for repository/JSON persistence. These are examples, not required files or dependencies for a different app.

Use artwork and data supplied for the new app first. Keep app-owned images under that app's `app/src/main/res/` in the correct Android resource type. Do not silently reuse Workbench-specific images from its `images/` directory or fetch third-party artwork with unclear licensing. For platform behavior, permissions, and APIs that may vary by Android release, check current Android developer documentation and report the applicable API limits in the app where useful.

## 3. Create or adopt the app repository

For a **new app**, run the generator from the tooling checkout:

```bash
cd /home/fury/COLAB/remote-Android
./scripts/local/create-android.sh /absolute/path/to/NewApp
```

The generator asks for the display name, Java/Kotlin package and application ID, minimum/target/compile SDKs, and whether to initialize Git. Its current defaults are min SDK 23, target SDK 37, and compile SDK 37. Choose the minimum API based on the app's actual feature requirements; keep `targetSdk <= compileSdk` and verify target-SDK behavior. Use a unique reverse-domain package/application ID. The generator makes source/configuration only; it does not install Android tools or build the app.

For an **existing app**, inspect its `git status`, README, package, Gradle configuration, and resources before editing. Preserve its established structure unless the task requires a change. Do not replace the repository with the starter template just to adopt the Colab build workflow; the workflow only needs a valid Android project root containing `settings.gradle(.kts)`, a root `build.gradle(.kts)`, and an `app/` module.

Before substantial implementation, turn the user's request into a small feature checklist and identify relevant screens, persisted state, platform APIs, permissions, and resources. Ask for missing product decisions only when the implementation cannot be inferred safely; continue independent work while waiting. Keep changes scoped to the requested app and feature.

## 4. Coding conventions for the new app

- Use Kotlin and Jetpack Compose as the starter does. Keep the launcher `Activity` focused on app entry and window/system setup; put screen composables and app state in the app's UI layer.
- Organize by responsibility when the app benefits from it: UI and state, domain models/validation, data/repositories, and Android platform integration. Keep a small app simple; do not add abstraction layers that have no use case.
- Prefer immutable data models and state updates. Keep domain models independent of Android framework objects where practical. Store durable user data in an appropriate repository; do not persist secrets or sensitive content without an explicit product requirement and a clear storage design.
- Validate user input before calling platform APIs. Handle permission denial, missing or stale content URIs, API-level differences, and platform failures in the UI with useful messages.
- Request only permissions the feature needs, at the point they are needed. Do not add broad storage, contacts, SMS, call-log, or background permissions speculatively. Keep non-launcher manifest components non-exported unless external access is an explicit feature.
- Use Android resources for user-facing strings, themes, simple vector artwork, and app icons. Keep launcher artwork in the launcher resource families and notification/action artwork in their appropriate drawable resources. Use the user's supplied assets; do not confuse a notification small icon with a launcher icon.
- Build responsive Compose screens with accessibility labels/content descriptions where needed, sensible touch targets, and light/dark theme compatibility. Avoid hard-coded screen sizes and avoid blocking the main thread for I/O.
- Add focused tests for pure domain behavior and important data migrations when the task requires verification. Use instrumentation/UI tests only when Android framework or UI behavior needs them. Keep test claims aligned with what actually ran.
- Add or update a concise README for the new app that states what it does, required permissions, persistence/network behavior, and how to use the Colab build path. Do not copy this Notification Workbench's feature documentation into the new app.
- Keep dependencies minimal. If a dependency is needed, verify it is compatible with the pinned Android Gradle Plugin/Kotlin/Compose setup and explain why it is being added. Do not change shared toolchain pins to resolve a source-level issue.

## 5. Build ownership and version pins

The local checkout owns source and app configuration. **Do not generate or commit the Gradle Wrapper locally, run the Android SDK build locally as part of this workflow, or copy SDK/build output into the Git repository.** This machine's installed Gradle is 8.7 while the app plugin requires Gradle 9.5.0; local builds are not authoritative and fail before source compilation.

Current canonical template/toolchain versions are:

- JDK 17.
- Android SDK platform 37.0, used by project `compileSdk = 37` (and normally `targetSdk = 37`).
- Android Build Tools 36.0.0.
- Android Gradle Plugin 9.3.1.
- Kotlin Compose plugin 2.4.10.
- Gradle Wrapper 9.5.0, generated in Colab.
- Compose BOM 2026.08.00 in the current template.

The shared pins live in `scripts/remote/toolchain.env`; the template build files pin AGP/Kotlin/Compose. Keep these aligned. If the task truly requires changing versions, first inspect the tooling scripts and template, then make a coordinated compatibility change instead of editing only one version in the app.

Never commit these generated/runtime paths to the app repository:

```text
gradlew
gradlew.bat
gradle/wrapper/
local.properties
.gradle/
build/
**/build/
*.apk
*.aab
```

The generated `.gitignore` excludes them. The sync script explicitly rejects tracked Wrapper files. Keep the app repository's `.gitignore` intact and check `git status` before committing.

## 6. Don't Run the end-to-end Colab build

- Finish the implementation in the app repository. Review the diff and `git status`; Leave the commit and pushing to the owner.

`MasterBuild.ipynb` is the normal path. The setup, sync, and build notebooks are smaller components of the same workflow; they use the same scripts and version pins. Do not create a second Colab build method.

## 7. What to report when handing back the implementation

Summarize the user-visible behavior, important files or architecture choices, permissions/data/network behavior, and any known limitations.
