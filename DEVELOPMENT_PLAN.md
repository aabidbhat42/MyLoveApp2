# My Love App — Product Direction & Development Roadmap

## Product intention

My Love is a private, calm Android companion built around five ideas:

1. **Care without noise** — gentle, useful reminders and supportive messages, never a stream of intrusive notifications.
2. **Faith as a natural part of daily life** — Quran reading, prayer-time information and respectful Islamic reminders.
3. **Everyday wellbeing** — private cycle, mood and sleep tracking with transparent, non-diagnostic insights.
4. **Shared memories** — a simple private place for photos, captions and meaningful dates.
5. **Privacy by default** — personal records stay on the device unless the user deliberately chooses otherwise.

The app should feel personal and minimal, not like a medical dashboard or a collection of unrelated utilities. Use a restrained warm palette, consistent typography, generous spacing, quiet motion and clear navigation. Avoid decorative cards that contain placeholder information or controls that do nothing.

## Primary navigation

Keep the bottom navigation limited to five destinations:

- Home — a small daily overview and shortcuts to the companion chat and key features.
- Islam — prayer information and Quran.
- Cycle — period tracking, mood logging and cycle history.
- Memories — private photo gallery and special dates.
- Settings — notification preferences, privacy/data controls and AI configuration.

Sleep tracking and notification controls should be reachable from Home or Settings without requiring the user to open the AI chat.

## Architecture principles

- Native Android with Kotlin and Jetpack Compose.
- Room for local persistence; keep one canonical source of truth for cycle, mood, sleep, photo and special-date records.
- Repositories and ViewModels own data operations; composables render state and dispatch user actions.
- Background work should be scheduled with realistic Android guarantees. WorkManager is not an exact alarm service.
- Prayer times must be calculated for a user-selected or verified location and calculation preferences. Never silently substitute a different city.
- Cycle predictions are estimates, not medical conclusions. Show uncertainty and let the user correct dates.
- AI is optional enhancement. The core features must remain usable without an API key or network connection.
- Do not put service credentials in an APK. A production AI integration should use a server-side proxy; user-supplied keys are a development/personal-use fallback, not strong secret storage.

## Current implementation status

### Present in the repository
- Jetpack Compose application shell, welcome screen and bottom navigation.
- Home screen with quick access to chat, Islam, mood and memories.
- Quran/Islam screens and translation services.
- Room-backed cycle, mood, symptom, sleep, photo and special-date data.
- Cycle and mood ViewModels and screens.
- Sleep timer, sleep history and reminder UI.
- Photo gallery and private photo storage.
- Special-date notification/celebration logic.
- DeepSeek chat and API-key settings.
- Notification preferences and WorkManager scheduling.

### Known gaps to close
- The old development plan was stale and did not reflect the existing implementation.
- The menstrual module has a separate Room database and data model alongside the main cycle database. These must be consolidated with a deliberate, data-preserving migration.
- The former menstrual landing screen contained placeholder click handlers. The Cycle destination is being connected to the existing cycle/mood implementation instead.
- The AI destination previously had no matching main-screen content; AI chat remains accessible from Home.
- Prayer-time location and calculation preferences need a complete user flow before prayer reminders can be considered reliable.
- Prayer reminders need daily recalculation because prayer times change through the year; repeating yesterday's clock time is not sufficient.
- Notification permission, exact-alarm restrictions, reboot/time-zone changes and scheduling failures need clear handling.
- Database migrations and backup/export behaviour need tests before release.
- Home and Settings need a coherent route to sleep and notification controls.
- Automated build and test results must be green before merging.

## Sequential delivery plan

### Stage 1 — Security and build foundation
- Remove credential logging and HTTP body logging.
- Remove APK-bundled API credentials.
- Disable destructive database migration fallbacks.
- Correct the CI JDK and workflow triggers.
- Validate builds and tests.

### Stage 2 — Navigation and feature wiring
- Keep the five primary destinations.
- Ensure every visible navigation item opens a real screen.
- Connect Cycle to the existing cycle and mood implementation.
- Make Sleep and notification settings discoverable without entering AI chat.
- Remove or replace placeholder actions.

### Stage 3 — Data integrity
- Consolidate the duplicate menstrual database/model into the canonical cycle database.
- Migrate existing menstrual records without silently dropping them.
- Add explicit Room migrations and repository tests.
- Add data export and deletion controls with clear confirmation.

### Stage 4 — Prayer and notification reliability
- Add explicit location selection and permission handling.
- Expose calculation method and Hanafi/Shafi Asr preference where relevant.
- Display the location and calculation settings used for prayer times.
- Recalculate prayer reminders daily and after date/time-zone changes.
- Explain notification delivery limits and Android permission requirements.

### Stage 5 — Minimal UI system
- Apply one consistent spacing, shape, typography and colour system.
- Remove redundant cards, emoji-as-icons and placeholder copy.
- Add meaningful empty, loading, success and error states.
- Support light and dark themes with accessible contrast.
- Keep animations subtle and purposeful.

### Stage 6 — Feature completion
- Complete cycle logging, predictions, mood and symptom history.
- Complete sleep tracking and reminder flows.
- Complete photo add/view/edit/delete and special-date flows.
- Ensure Quran content and translations handle offline/loading/error states.
- Keep AI chat optional and isolated from core personal data unless the user explicitly enables sharing.

### Stage 7 — Verification and release
- Unit-test date calculations, repositories and notification scheduling.
- Run Android instrumentation/UI tests on supported API levels.
- Verify upgrade paths from existing database versions.
- Test permissions denied, offline mode, reboot and time-zone changes.
- Produce a signed release build only after CI is green and privacy/security checks pass.

## Working rule

Work in small, reviewable commits. Inspect the existing implementation before changing it, preserve user data, build/test after each coherent stage, and do not mark a feature complete merely because its screen exists.
