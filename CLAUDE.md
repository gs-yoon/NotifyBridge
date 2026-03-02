# CLAUDE.md — NotifyBridge

## Project Overview

NotifyBridge is an Android application that intercepts device notifications from a user-configured allowlist of apps and syncs them to Firebase Firestore. It is designed for single-user use with anonymous Firebase authentication.

**Core data flow:**
1. `MyNotificationListener` (a `NotificationListenerService`) receives a posted notification.
2. The notification is filtered against `AppGraph.allowList`.
3. `NotificationParser` extracts structured data and computes stable deterministic IDs.
4. The parsed data is persisted locally to a Room database (`notify.db`).
5. A WorkManager one-shot job (`PublishWork`) serializes the data as `WireMessage` JSON and uploads it to Firestore.

---

## Repository Structure

```
NotifyBridge/
├── build.gradle.kts            # Root build file (plugin versions, google-services classpath)
├── settings.gradle.kts         # Module list (only :app), repository config
├── gradle.properties           # JVM args, AndroidX flag, Kotlin code style
└── app/
    ├── build.gradle.kts        # App module build config
    ├── proguard-rules.pro      # ProGuard rules (currently unused; minify disabled)
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── java/com/example/notifybridge/
        │   │   ├── App.kt                       # Application subclass
        │   │   ├── MainActivity.kt              # Only Activity; allowlist UI
        │   │   ├── di/
        │   │   │   └── AppGraph.kt              # Manual dependency injection singleton
        │   │   ├── model/
        │   │   │   └── WireMessage.kt           # Firestore DTO
        │   │   ├── notify/
        │   │   │   ├── MyNotificationListener.kt  # NotificationListenerService
        │   │   │   └── NotificationParser.kt      # Notification → Parsed data class
        │   │   ├── data/
        │   │   │   ├── Repo.kt                  # Data access: Room + Firestore
        │   │   │   └── db/
        │   │   │       ├── AppDb.kt             # Room database definition
        │   │   │       ├── Dao.kt               # ThreadDao + MessageDao
        │   │   │       └── Entities.kt          # ThreadEntity + MessageEntity
        │   │   ├── sync/
        │   │   │   └── PublishWork.kt           # WorkManager CoroutineWorker
        │   │   └── ui/theme/                    # Leftover Compose scaffolding (unused)
        │   │       ├── Color.kt
        │   │       ├── Theme.kt
        │   │       └── Type.kt
        │   └── res/
        │       ├── layout/activity_main.xml     # Traditional View XML layout
        │       ├── values/                      # strings, colors, themes
        │       └── xml/                         # backup_rules, data_extraction_rules
        ├── test/                                # JUnit4 unit tests (placeholder only)
        └── androidTest/                         # Espresso instrumented tests (placeholder only)
```

---

## Tech Stack

| Concern | Library / Version |
|---|---|
| Language | Kotlin (code style: `official`) |
| Android SDK | minSdk 31, targetSdk 34, compileSdk 34 |
| UI | Traditional Views + AppCompat + XML layouts (`compose = false`) |
| DI | Manual singleton (`AppGraph`) — no Hilt/Dagger |
| Local DB | Room 2.6.1 (kapt annotation processing) |
| Cloud DB | Firebase Firestore (via `firebase-bom:33.1.2`) |
| Auth | Firebase Auth — anonymous sign-in only |
| Background work | WorkManager 2.9.0 |
| Serialization | Gson 2.11.0 |
| Concurrency | Kotlin Coroutines 1.8.1 (`Dispatchers.IO`) |
| Build | Gradle Kotlin DSL (`.kts`) |

---

## Key Architectural Decisions

### Manual DI via `AppGraph`
`AppGraph` is a Kotlin `object` (singleton) that holds `AppDb`, `Repo`, and `allowList`. It is initialized in `App.onCreate()` after anonymous Firebase auth completes. All components that need DB or Firestore access retrieve them from `AppGraph`.

- **Do not** inject these dependencies through constructors when adding new classes — follow the existing pattern of referencing `AppGraph` directly.
- `AppGraph.userId` calls `Firebase.auth.currentUser!!.uid` and will throw if the user is not yet authenticated. Always ensure auth has completed before calling it (WorkManager handles this via `Result.retry()`).

### Allowlist (`AppGraph.allowList`)
The allowlist is a `Set<String>` of package names that defaults to four hardcoded entries (KakaoTalk, WhatsApp, Telegram, Gmail). `MainActivity` allows the user to modify it at runtime, but **there is no persistence** — changes are lost on process restart.

> **Known gap:** Persist `allowList` using DataStore or SharedPreferences if runtime changes must survive restarts.

### Stable Deterministic IDs
`NotificationParser.stableId()` computes a SHA-256 hash and takes the first 16 bytes (32 hex chars / 128 bits) as an ID string.

- `threadId` = SHA-256(`"$pkg|$shortcutId|$threadKey"`)
- `mid` = SHA-256(`"$pkg|$notifKey|$ts|${text.take(64)}"`)

These IDs are stable across re-posts of the same notification, enabling idempotent upserts.

### Room Upsert Strategy
- `ThreadEntity`: `OnConflictStrategy.REPLACE` (always overwrite with latest title/timestamp)
- `MessageEntity`: `OnConflictStrategy.IGNORE` + manual `update()` if insert returns `-1L`
- DB migrations use `fallbackToDestructiveMigration()` — **schema changes wipe all local data**.

### WorkManager Upload
`PublishWork` is a `CoroutineWorker` enqueued by `MyNotificationListener` as a one-shot job with a `CONNECTED` network constraint. On failure it returns `Result.retry()`, relying on WorkManager's built-in backoff. The `WireMessage` is serialized to JSON and passed as a WorkManager input data string.

---

## Firebase Setup

`google-services.json` is **gitignored** and must be placed at `app/google-services.json` before building. Without it, the build will fail at the `google-services` Gradle plugin step.

Firestore data path:
```
users/{uid}/messages/{mid}  →  WireMessage document
```

Authentication is anonymous only. A new anonymous user is created on first launch; subsequent launches reuse the cached user.

---

## Build & Development

### Prerequisites
- Android Studio Hedgehog (or later) or a command-line Android SDK installation
- JDK 8+ (project targets `jvmTarget = "1.8"`)
- `app/google-services.json` from a Firebase project with Auth + Firestore enabled

### Build Commands
```bash
# Debug APK
./gradlew :app:assembleDebug

# Release APK (minify currently disabled)
./gradlew :app:assembleRelease

# Run unit tests (JVM)
./gradlew :app:test

# Run instrumented tests (requires connected device/emulator)
./gradlew :app:connectedAndroidTest
```

### Gradle Configuration
- JVM heap: `-Xmx2048m` (set in `gradle.properties`)
- Parallel builds: disabled (commented out in `gradle.properties`)
- R class: non-transitive (`android.nonTransitiveRClass=true`)

---

## Permissions

| Permission | Purpose |
|---|---|
| `INTERNET` | Firestore upload |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | Notification access (must be granted by user in system settings) |

The notification listener permission is **not** a runtime permission — the user must manually enable it via **Settings → Apps → Special app access → Notification access**. `MainActivity` provides a button that opens `Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS`.

---

## UI

The app has a single Activity (`MainActivity`) with a traditional XML layout:
- **User ID text view** — shows Firebase anonymous UID
- **"알림 접근 권한 열기" button** — opens notification listener settings
- **"앱 목록 새로고침" button** — reloads the installed-app list
- **Multi-select ListView** — lists launchable apps; checked items are added to `allowList`

> The `ui/theme/` package contains Jetpack Compose theme scaffolding that was generated by the Android Studio template but is **not used** — `buildFeatures { compose = false }` in `app/build.gradle.kts` disables Compose entirely. Do not add Compose dependencies without re-enabling this flag.

---

## Code Conventions

- **Language:** Kotlin throughout; no Java source files.
- **Comments:** Inline comments are written in Korean — maintain this style when editing existing files. English is acceptable for new logic.
- **Coroutines:** Use `Dispatchers.IO` for all database and network operations. Do not perform I/O on `Dispatchers.Main`.
- **Singletons:** Utility objects that have no state (`NotificationParser`) are declared as Kotlin `object`. Stateful singletons (`AppGraph`) are also `object` but contain `lateinit var` fields initialized via an explicit `init()` call.
- **Error handling:** Failures in background work return `Result.retry()`. Auth/init failures in `App.kt` are silently caught so that `AppGraph.init()` still runs.
- **Naming:** Follow Android/Kotlin conventions — `camelCase` for properties/functions, `PascalCase` for classes, `UPPER_SNAKE_CASE` for constants.

---

## Testing

Current test coverage is minimal (only placeholder tests). When adding tests:

- **Unit tests** (`src/test/`): Pure Kotlin/JVM tests using JUnit4. Room can be tested with an in-memory database; Firestore should be mocked.
- **Instrumented tests** (`src/androidTest/`): Require a connected Android device or emulator running API 31+.
- `NotificationParser` is a pure function (no Android framework dependency beyond `Notification` extras) and is a good candidate for JVM unit tests.

---

## Known Limitations & Future Work

1. **No allowlist persistence** — `AppGraph.allowList` resets on process restart. Migrate to DataStore or SharedPreferences.
2. **`fallbackToDestructiveMigration()`** — Local message history is wiped on any schema change. Implement proper Room migrations before production use.
3. **Hard-coded package name** — `applicationId = "com.example.notifybridge"` uses the example namespace. Rename before publishing.
4. **Single-device / single-user assumption** — Anonymous auth ties data to a single device installation. Multi-device support would require a persistent identity.
5. **No pagination / cleanup** — Firestore messages accumulate indefinitely; there is no TTL or local cache eviction.
6. **Compose theme files are dead code** — Remove `ui/theme/` or re-enable Compose if a richer UI is needed.
