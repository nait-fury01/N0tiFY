# Test report

## Environment and status

| Check | Result | Evidence / limitation |
|---|---|---|
| Initial project build | Blocked | Per `/home/fury/COLAB/remote-Android`, Gradle Wrapper and Android SDK/builds belong in Colab. The workspace has no app Git remote configured, so MasterBuild cannot synchronize this source. |
| XML/resource static check | Passed | Parsed all 8 Android XML files, resolved Kotlin `R.*` references, confirmed no template placeholders, and scanned source/docs whitespace. This does not substitute for Android resource compilation. |
| Debug APK | Not generated | No APK or build success is claimed. |
| JVM unit tests | Added, not run | `DraftValidatorTest` covers valid defaults, field validation, progress bounds, and color parsing. Run with the remote tooling `android-build.sh test`. |
| Instrumented tests | Added, not run | `DraftJsonTest` covers nested round-trip, unknown fields, and future schema rejection. No emulator/device connection or Colab connected-test run was available. |
| Android lint | Not run | Run `./scripts/remote/android-build.sh lint` in the Colab tooling checkout. |
| Device/API matrix | Not run | No device/OEM behavior is claimed. The requested API 26/28, 32, 33, 34/35/36/37 flows and target-SDK-37-specific behavior remain unverified. |

## Tests added

- `app/src/test/java/com/example/notificationworkbench/domain/validation/DraftValidatorTest.kt`
- `app/src/androidTest/java/com/example/notificationworkbench/domain/model/DraftJsonTest.kt`

## Required remote follow-up

1. Configure a reachable Git remote for this app repository and push the source/configuration commit.
2. Set `REPO_URL` and branch in `colab/MasterBuild.ipynb`, then run the notebook to generate Wrapper files and build the debug APK.
3. In the synchronized Colab project, run `android-build.sh test` and `android-build.sh lint`.
4. Run the functional matrix on API 26/28, 32, 33, and modern API 34–37 devices/emulators. Record permission denial, channel block/immutability, each style, ID replacement, cancellation, image URI, three actions/inline reply, grouping, progress, presets, lock-screen, large font, dark theme, and OEM results.

The app source currently provides the posting and management paths, but device behavior and buildability remain unverified until the remote workflow is run.
