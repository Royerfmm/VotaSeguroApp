# mobile

Android app for voters, built with Kotlin and Jetpack Compose (MVVM). Voters sign in with their national id,
see their personal data and polling place, and update their contact data.

| Module  | Content                                                        |
|---------|----------------------------------------------------------------|
| `core/` | Plain Kotlin logic: API client, session, validation, screen state |
| `app/`  | Android UI                                                     |

## Configuration

`votaseguro.apiUrl` in `gradle.properties`: API gateway base URL.

## Build and test

Open the `mobile` folder in Android Studio, or:

```bash
./gradlew :core:test
./gradlew :app:assembleDebug
```
