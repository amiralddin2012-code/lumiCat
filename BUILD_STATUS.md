# Build verification status

- Source tree and Android resources are generated.
- Application ID: com.lumicat.app; minSdk 24; targetSdk 34; compileSdk 35.
- Manifest requests CAMERA only; images and videos are saved through MediaStore.
- CameraX Preview, ImageCapture and VideoCapture use cases are wired to the Activity lifecycle.
- Fixed the light-layer hit-testing issue in the updated local archive: the background now belongs to the gesture surface instead of covering it.
- Preview dimensions use the requested 7% / 9:16 formula from Compose window bounds.
- Not compiled or device-tested: no usable Gradle executable/wrapper or Android SDK is installed in this environment. No APK is claimed.
- Pre-release work: validate slow-swipe recording stop semantics, migrate remaining inline UI copy to localized resources, test CameraX rebinding/permission denial and run API 24/28/34 device tests.
- Recommended build environment: JDK 17, Android Gradle Plugin 8.7.3, Gradle 8.9, Android SDK Platform 35.
