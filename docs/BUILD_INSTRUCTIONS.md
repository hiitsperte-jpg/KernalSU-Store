# Build Instructions — KSU Store APK

## Prerequisites
- Android Studio (latest stable) or JDK 17 + Android SDK
- Gradle wrapper (`./gradlew` included in project)

## Build Debug APK
```bash
./gradlew :app:assembleDebug
```
Output: `app/build/outputs/apk/debug/app-debug.apk`

## Build Release APK
Configure your signing keystore environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) and run:
```bash
./gradlew :app:assembleRelease
```
Output: `app/build/outputs/apk/release/app-release.apk`

## ARM64 Support
KSU Store is pure Kotlin/Jetpack Compose with no incompatible native ABI restrictions, so the generated APK installs natively on `arm64-v8a` Android devices as well as `armeabi-v7a` and `x86_64` emulators.

## Run Unit Tests
```bash
./gradlew :app:testDebugUnitTest
```
