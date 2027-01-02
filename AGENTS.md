# Agents

Android app (Kotlin, no UI framework) that maps presses of the Moto AI key to actions. See
`README.md` for what it does.

## Checks

Before opening a pull request, run what CI's `build` job runs, until it passes:

```
./gradlew lintDebug testDebugUnitTest assembleDebug assembleRelease
```

- Unit tests live in `app/src/test/` and run on the JVM. Put logic worth testing in plain Kotlin
  with no Android types (as `Gestures.kt` does) so it can be tested there.
- E2E tests live in `app/src/androidTest/` and run only in CI's `e2e` job, on an x86_64 emulator.
  Locally, check they compile with `./gradlew compileDebugAndroidTestKotlin`. After pushing,
  `gh run watch` the `CI` run and read failures with `gh run view <id> --log-failed`; iterate
  until `build` and `e2e` are green.
- The AI key reaches the app as the broadcast `com.motorola.action.CQA_TEST_SYSTEM_KEY`; E2E
  tests simulate presses by sending it.

## Environment

- The SDK is read-only in some sandboxes: keep `compileSdk` 36 and let AGP pick build-tools
  35.0.0; a change that needs other SDK packages needs Jack.
- If `~/.gradle` is not writable, set `GRADLE_USER_HOME=$TMPDIR/gradle`.
- The first build downloads the sherpa-onnx AAR from GitHub releases into `app/libs/`.
- Gradle's JVM ignores `HTTPS_PROXY`; if dependency downloads fail behind a proxy, pass it as
  `-Dhttps.proxyHost=... -Dhttps.proxyPort=...`.

## Pull requests

CI publishes each PR's release APK as a `pr-<n>` prerelease and comments its install link on
the PR; Jack tests it on the phone from that link. Say in the PR description what to try on the
device.
