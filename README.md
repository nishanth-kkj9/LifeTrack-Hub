# LifeTrack Hub (Android)

Native **Kotlin + Jetpack Compose** Android rewrite of **LifeTrack Hub** — a personal tasks, calendar, money, habits, notes, and insights app backed by **Firebase Authentication (Google Sign-In)** and **Cloud Firestore**.

## Core Features

- **Today**: Daily greeting hero banner with daily completion progress bar and focus minutes, 1-tap Quick Action chips, natural-language quick task add, priority queue (Overdue → Urgent → Due Today → Starred → Remaining), habit check-ins, monthly budget snapshot, and daily check-in summary.
- **Tasks**: List, Kanban, Eisenhower Matrix, and Schedule views; search bar, sort selector (Smart, Due Date, Priority, Newest), category filter chips, Clear Done with undo; natural-language task parsing (`#category`, `!priority`, dates, times, duration); subtasks; sprint templates; Pomodoro focus timer with work/short break/long break cycles and persistent session history; undo snackbars.
- **Calendar**: Monthly grid (Monday/Sunday week start preference) with task and transaction indicator legend plus interactive selected-day agenda (tap tasks to inspect, tap sections to jump to Habits/Money).
- **Money**: Month switcher, Month vs Last 7 Days summary toggle, income/expense/net summary, budget utilization meter, native `Canvas` category donut chart and breakdown bars, category rollover budgets, recurring transactions, upcoming 30-day bills, ledger search & type/category filters, tap-to-edit transactions, and date-grouped ledger (UPI/Card/Cash/Bank Transfer/etc.).
- **Habits**: Exponential-decay habit strength scoring (`0–100`), streaks, daily / weekly target / custom-day schedules, 28-day heatmap, edit habit dialog, daily notes, vacation pause periods, and undo snackbar.
- **Notes**: Search, Pinned/Active/Archived tabs, default and custom categories, markdown-lite rendering (`**bold**`, `*italic*`, bullets), Android share sheet export, and undo snackbar.
- **Insights**: 7D / 30D / All statistical summaries, Focus & Task Velocity card powered by Room Pomodoro history, native `Canvas` Sleep & Mood trend chart, Daily Life Check-in dialog (with tap-to-edit past check-ins), and deterministic Pearson correlations computed only when `n >= 3` paired days exist.
- **Settings & Auth**: Google Sign-In via Jetpack `CredentialManager`, local-first Room cache + Cloud Firestore sync status & force sync, WorkManager background sync, offline daily local reminder notifications (`WorkManager` + Android 13+ `POST_NOTIFICATIONS` permission + preview button), theme mode (System/Light/Dark), 12h/24h time format, week start preference, JSON backup/restore & CSV exports via Android SAF, sample data loader, reset data, and typed `DELETE` cloud account removal.

## AI-Free Architecture

LifeTrack Hub contains **zero AI integrations**: no Gemini, no OpenAI, no Firebase AI Logic, no chatbots, and no AI API keys or backend services. All insights, task parsing, habit scoring, and financial summaries run deterministically on-device using standard Kotlin calculations and database queries.

## Architecture & Tech Stack

- **Language & UI**: Kotlin, Jetpack Compose, Material 3, type-safe Navigation Compose (`@Serializable` routes), adaptive `NavigationBar` (+ More sheet) / `NavigationRail`, `enableEdgeToEdge()`, local Outfit & Plus Jakarta Sans typography.
- **Local-First Persistence & Sync**: Room SQLite (`lifetrack_hub.db`, KSP) for durable offline caching and Pomodoro session history, Cloud Firestore (`users/{uid}`) with named database ID from `firebase_applet_config.xml`, deterministic per-record `updatedAt` last-write-wins merge, WorkManager (`LifeTrackSyncWorker` for connected background sync and `LifeTrackReminderWorker` for offline daily reminder digests), and DataStore Preferences for client-only settings.
- **Authentication**: Google Sign-In exclusively via Jetpack `CredentialManager` (`GetSignInWithGoogleOption` & silent `GetGoogleIdOption`).

## Project Structure

- `app/src/main/java/com/aistudio/lifetrackhub/domain/` — Data models and pure Kotlin engines (`HabitScoringEngine`, `FinanceEngine`, `CorrelationEngine`, `NaturalLanguageTaskParser`, `TaskFilterSortEngine`, `ReminderDigestBuilder`, `DateUtils`, `SampleData`).
- `app/src/main/java/com/aistudio/lifetrackhub/data/` — `LifeTrackRepository`, `LocalPreferencesStore`, `FirestoreErrorHandler`, `local/` (`LifeTrackEntities`, `LifeTrackDao`, `LifeTrackDatabase`, `RoomLocalDataSource`), `notifications/` (`LifeTrackReminderWorker`), and `sync/` (`LifeTrackSyncWorker`).
- `app/src/main/java/com/aistudio/lifetrackhub/viewmodel/` — Auth-scoped `LifeTrackViewModel`.
- `app/src/main/java/com/aistudio/lifetrackhub/ui/` — Theme, `AuthScreen`, reusable components, screens, and adaptive `AppShell`.
- `app/src/test/java/com/aistudio/lifetrackhub/` — JVM unit tests (`DomainEnginesTest`) and Robolectric Room persistence tests (`RoomPersistenceRobolectricTest`).

## Notes & Limitations

- The Firestore security rules test suite (`firestore.test.js`) was authored for emulator verification, though `@firebase/rules-unit-testing` is not installed in the standalone Android workspace; rules were deployed directly via Firebase setup.
- Ambient focus audio synthesis and confetti effects from the web version are not bundled in this Android build.
- Release APK/AAB signing requires your own Play release keystore outside this cloud workspace.

