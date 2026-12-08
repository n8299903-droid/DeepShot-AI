# DeepShot AI

Android-first photo analysis app.

## Current implementation
- Kotlin and Jetpack Compose
- Graphite & Amber interface
- Android Photo Picker with up to 20 selected images
- Short-answer and step-by-step modes
- Custom instruction field
- One API-key field in Settings
- API key stored with AndroidX EncryptedSharedPreferences
- AIJuJu OpenAI-compatible API integration at `https://api.aijuju.rest/v1`
- Direct model selection (no extra `/models` request before analysis)
- Non-streaming image analysis through `POST /v1/chat/completions`
- Visible answer panel and explicit API/timeout error messages
- 45-second response timeout to prevent indefinite waiting

## API configuration
The API base URL is configured internally and is not shown in Settings. The user only enters their own API key. The app uses the configured DeepSeek Flash model ID directly, avoiding a separate model-list request before every photo analysis. The API key is the only setting the user needs to enter.

Never commit API keys, include them in build configuration, or paste them into GitHub issues.

## Build
GitHub Actions runs Gradle `assembleDebug` and uploads the debug APK as a workflow artifact.
