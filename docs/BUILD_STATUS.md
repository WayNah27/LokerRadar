# Build status

**Source package:** LokerRadar `1.0.0-alpha.1`

**APK status:** Not built in the source-authoring environment.

Reason: this environment has Java 21 but does not have Gradle or Android SDK installed, and cannot download the Gradle distribution or Android dependencies from external hosts. No APK or CI success is claimed.

## Build verification path

1. Push the project to a GitHub repository on branch `main`.
2. Run the `Android Build & Checks` workflow from the Actions tab, or push a commit to `main`.
3. Require green completion of `testDebugUnitTest`, `lintDebug`, and `assembleDebug`.
4. Download the `LokerRadar-debug-apk` artifact and install it on a real Android device for smoke testing.

## Local build

Run `./tools/preflight.sh` first, then `./tools/build-debug.sh`. The machine needs JDK 17, Gradle 8.13 (or the included bootstrap script with network access), Android SDK platform 36, Build Tools 36.0.0, and network access to the Google/Maven repositories.

The generated workflow APK is a debug build and is not a Play Store release package. Release signing and device validation remain future tasks.
