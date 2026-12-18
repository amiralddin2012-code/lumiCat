# lumiCat

Android screen-fill selfie light with a compact CameraX preview.

## Stack
- Kotlin 2.0.21, Android Gradle Plugin 8.7.3, JDK 17
- Jetpack Compose + Material 3
- CameraX 1.4.1: Preview, ImageCapture, VideoCapture
- Preferences DataStore and AppCompat application locales
- minSdk 24, targetSdk 34, compileSdk 35

## Build
Open in Android Studio, install Android SDK Platform 35, sync Gradle, then run `:app:assembleDebug`.
This source archive does not bundle Gradle wrapper or Android SDK.

## Permissions and storage
The app requests CAMERA only. Photos/videos are saved through MediaStore under Pictures/lumiCat and Movies/lumiCat.

## Status
First source delivery. Not yet compiled or device-tested. Validate camera lifecycle, gesture arbitration, locale strings, supported video qualities, and preview sizing on physical devices before production release.
