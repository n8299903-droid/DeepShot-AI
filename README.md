# DeepShot AI

Android-first photo analysis app.

## Current implementation
- Kotlin and Jetpack Compose
- Graphite & Amber interface
- Android Photo Picker with up to 20 selected images
- Short-answer and step-by-step mode selection
- Custom instruction field
- Initial API settings UI
- GitHub Actions debug APK build

## Integration note
The API client is not connected yet. The exact provider documentation, model identifier, image-input format, and endpoint must be confirmed before real image analysis can be enabled. Never commit API keys.

## Build
GitHub Actions runs Gradle assembleDebug and uploads app-debug.apk as the DeepShot-AI-debug artifact.
