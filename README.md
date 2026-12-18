# lumiCat

Android screen-fill selfie light with a compact CameraX preview.

## Stack
- Kotlin 2.0.21, Android Gradle Plugin 8.7.3, JDK 17
- Jetpack Compose + Material 3
- CameraX 1.4.1: Preview, ImageCapture, VideoCapture
- Preferences DataStore; AppCompat application locales
- minSdk 24, targetSdk 34 (compileSdk 35)

## Build
Open this directory in Android Studio (Ladybug or newer), allow Gradle sync, then run `:app:assembleDebug`. Install Android SDK Platform 35 first. GitHub Actions also builds a debug APK on pushes and manual workflow dispatch; download it from the Actions run artifacts.

## Permissions and storage
The app requests CAMERA only. Photos and videos are written to MediaStore under `Pictures/lumiCat` and `Movies/lumiCat`; no storage permission is requested.

## Implemented interaction
- Screen-wide color fill and brightness control
- 8 light presets, hue/saturation/brightness controls
- Small 9:16 preview sized from the 7% area formula
- Camera switching, optional front-camera mirroring and grid
- Double-tap photo, five-second hold video, compact shutter control
- 60-second default recording cap (user preference persisted)
- Settings, six locale choices, help/about, mail intent, Play Store fallback

## Verification
This is an initial source build, not a certified production release. The source must pass the GitHub Actions build and device testing before release. Validate camera lifecycle, gesture arbitration, video quality fallback, in-app review availability, and all six translated screens on physical devices. Some Compose labels are currently inline English and require a localization pass. 4K is requested from CameraX and may fall back on devices that do not support UHD.
