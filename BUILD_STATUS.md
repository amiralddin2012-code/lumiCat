# Build status

- Android project sources and resources uploaded to this repository.
- Application ID: `com.lumicat.app`; minSdk 24; targetSdk 34; compileSdk 35.
- Manifest requests CAMERA only; media is saved through MediaStore.
- CameraX Preview, ImageCapture and VideoCapture use cases are wired to the Activity lifecycle.
- The main light surface is also the gesture surface (no opaque light overlay above the gesture detector).
- Preview size uses the requested 7% / 9:16 calculation.
- GitHub Actions workflow added to compile `:app:assembleDebug` and publish the APK as an artifact.
- Local environment does not provide an Android SDK or usable Gradle installation, so no local APK build is claimed.
- Release gate: inspect GitHub Actions result and run camera/permission/gesture tests on physical devices.
