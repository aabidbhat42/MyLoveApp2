# My Love App

A private, calm Android companion built around faith, everyday wellbeing, and shared memories.

My Love is a personal space for gentle daily care — not a medical dashboard or a collection of unrelated tools. It keeps your data on the device by default and stays usable without an internet connection for its core features.

## Core ideas

- **Care without noise** — gentle reminders and supportive messages, never a stream of notifications.
- **Faith as part of daily life** — Quran reading, prayer times, daily duas, and a private tasbih counter.
- **Everyday wellbeing** — private cycle, mood, symptom, and sleep tracking with transparent estimates (not medical conclusions).
- **Shared memories** — a simple private gallery for photos and special dates.
- **Privacy by default** — personal records stay on the device unless you deliberately create an encrypted backup.

## Features

### Home
Daily overview with quick access to chat, Islam, cycle/mood, and memories.

### Islam
- Prayer times for a user-selected city (with calculation method and school preferences)
- Quran reader with Uthmani Arabic text and translations (including limited Roman Urdu)
- Daily verse, duas, and a private tasbih counter
- Offline-capable where possible

### Cycle
- Period tracking with start/end date logging and validation
- Mood and symptom logging
- Cycle history, estimates (fertile window, PMS window), and a month calendar
- Private insights and local reminders
- PIN protection for the cycle section
- Legacy data import from earlier versions

### Memories
- Private photo gallery with captions
- Special dates with celebration screens and notifications
- Photos stored only in app-private storage

### Settings
- Notification and reminder preferences
- Sleep tracking access
- Encrypted local backup and restore (password-protected, includes cycles, moods, symptoms, sleep, photos, and special dates)
- Privacy controls (Android automatic backup is disabled)

### Companion chat
Optional offline companion with local knowledge and limited internet fallback. Core features work without it. No personal cycle/mood/photo data is sent.

## Navigation

Bottom navigation with five primary destinations:

- **Home**
- **Islam**
- **Cycle**
- **Memories**
- **Settings**

Sleep tracking and detailed notification settings are reachable from Home or Settings.

## Technology

- Native Android with Kotlin and Jetpack Compose
- Room for local persistence (single canonical database for cycle, mood, sleep, photos, and special dates)
- WorkManager for background scheduling
- Encrypted local backups
- Continuous integration with unit and instrumented tests

## Privacy & security

- All personal records stay on the device by default.
- Android automatic backup is disabled.
- Encrypted backups are created only when you choose, protected by a password you control.
- API keys (when used for optional features) are stored with Android Keystore protection.
- No silent cloud upload of personal data.

## Status

The app is under active development. The current branch (`feat/menstrual-module`) has a green CI build that includes unit tests and instrumented cycle workflow tests on an Android emulator.

See `DEVELOPMENT_PLAN.md` for the product direction, known gaps, and sequential delivery roadmap.

## Building

1. Open the project in Android Studio.
2. Sync Gradle.
3. Run on a device or emulator.

Or use the Gradle wrapper:

```bash
./gradlew assembleDebug
```

---

Made with care for a private, gentle daily companion.
