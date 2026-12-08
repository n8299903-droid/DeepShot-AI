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
- Model discovery through `GET /v1/models`
- Non-streaming image analysis through `POST /v1/chat/completions`

## API configuration
The API base URL is configured internally and is not shown in Settings. The user only enters their own API key. The app first requests the account's model list and selects the preferred DeepSeek Flash model using the exact ID returned by the API. If the requested model is not listed, the app reports the available DeepSeek IDs instead of silently inventing a model name.

Never commit API keys, include them in build configuration, or paste them into GitHub issues.

## Build
GitHub Actions runs Gradle `assembleDebug` and uploads the debug APK as a workflow artifact.
