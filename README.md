# LifeTrack Hub (Android)

Native **Kotlin + Jetpack Compose** Android rewrite of **LifeTrack Hub** — a personal productivity, habit, finance, and VTU academics command center backed by **Firebase Authentication (Google Sign-In)** and **Cloud Firestore**.

## Core Features

- **Today**: Daily greeting hero banner, natural-language quick task add, priority queue (Overdue → Urgent → Due Today → Starred → Remaining), habit check-ins, monthly budget snapshot, upcoming exam countdowns, and daily check-in summary.
- **Tasks**: List, Kanban, Eisenhower Matrix, and Schedule views; natural-language task parsing (`#category`, `!priority`, dates, times, duration); subtasks; sprint templates; Pomodoro focus timer with work/short break/long break cycles and persistent session history; undo snackbars.
- **Calendar**: Monthly grid (Monday/Sunday week start preference) with task, exam, and transaction indicators plus selected-day agenda.
- **Academics & VTU Sync Hub**:
  - **Exams & Study**: Countdown cards, topic checklists, status cycling, and add/edit/delete.
  - **Calculator**: 2022 / 2021 / 2018 CBCS schemes, SGPA & CGPA (excluding F-grade courses from CGPA), `(CGPA - 0.75) × 10` percentage, degree class, USN decoder, pre-seeded lookups (`1MS22CS084`, `1RV21EC015`, `1BM23AI045`), pasted result text parser, and CIE → SEE grade targets.
  - **Attendance**: 85% / 75% thresholds, safe-to-bunk and must-attend class math, quick `+ Attended` / `+ Missed` tracking.
  - **Check**: Estimated class & university standing and percentile predictor from CGPA.
  - **Learn**: 2022/2021 CBCS syllabus modules, textbooks, PYQs, and study resource catalog.
  - **Connect**: Karnataka campus fests, internships, and student communities.
- **Finances**: Month switcher, income/expense/net summary, budget utilization meter, category breakdown bar chart (`Canvas`), category rollover budgets, recurring transactions, upcoming 30-day bills, ledger search & type/category filters, tap-to-edit transactions, and date-grouped ledger (UPI/Card/Cash/Bank Transfer/etc.).
- **Habits**: Exponential-decay habit strength scoring (`0–100`), streaks, daily / weekly target / custom-day schedules, 28-day heatmap, edit habit dialog, daily notes, vacation pause periods, and undo snackbar.
- **Notes**: Search, Pinned/Active/Archived tabs, default and custom categories, markdown-lite rendering (`**bold**`, `*italic*`, bullets), Android share sheet export, and undo snackbar.
- **Insights**: 7D / 30D / All statistical summaries, Daily Life Check-in dialog (sleep, mood, energy, stress, hydration, focus, steps, screen time, workout, journal), and deterministic Pearson correlations computed only when `n >= 3` paired days exist.
- **Settings & Auth**: Google Sign-In via Jetpack `CredentialManager`, local-first Room cache + Cloud Firestore sync status & force sync, WorkManager background sync, theme mode (System/Light/Dark), 12h/24h time format, week start preference, JSON backup/restore & CSV exports via Android SAF, sample data loader, reset data, and typed `DELETE` cloud account removal.

## AI-Free Architecture

LifeTrack Hub contains **zero AI integrations**: no Gemini, no OpenAI, no Firebase AI Logic, no chatbots, and no AI API keys or backend services. All insights, task parsing, habit scoring, financial summaries, and academic calculators run deterministically on-device using standard Kotlin calculations and database queries.

## Architecture & Tech Stack

- **Language & UI**: Kotlin, Jetpack Compose, Material 3, type-safe Navigation Compose (`@Serializable` routes), adaptive `NavigationBar` (+ More sheet) / `NavigationRail`, `enableEdgeToEdge()`, local Outfit & Plus Jakarta Sans typography.
- **Local-First Persistence & Sync**: Room SQLite (`lifetrack_hub.db`, KSP) for durable offline caching and Pomodoro session history, Cloud Firestore (`users/{uid}`) with named database ID from `firebase_applet_config.xml`, deterministic per-record `updatedAt` last-write-wins merge, WorkManager (`LifeTrackSyncWorker`) for connected background sync, and DataStore Preferences for client-only settings.
- **Authentication**: Google Sign-In exclusively via Jetpack `CredentialManager` (`GetSignInWithGoogleOption` & silent `GetGoogleIdOption`).

## Project Structure

- `app/src/main/java/com/aistudio/lifetrackhub/domain/` — Data models and pure Kotlin engines (`VtuEngine`, `VtuSyncCatalog`, `HabitScoringEngine`, `FinanceEngine`, `CorrelationEngine`, `NaturalLanguageTaskParser`, `DateUtils`, `SampleData`).
- `app/src/main/java/com/aistudio/lifetrackhub/data/` — `LifeTrackRepository`, `LocalPreferencesStore`, `FirestoreErrorHandler`, `local/` (`LifeTrackEntities`, `LifeTrackDao`, `LifeTrackDatabase`, `RoomLocalDataSource`), and `sync/` (`LifeTrackSyncWorker`).
- `app/src/main/java/com/aistudio/lifetrackhub/viewmodel/` — Auth-scoped `LifeTrackViewModel`.
- `app/src/main/java/com/aistudio/lifetrackhub/ui/` — Theme, `AuthScreen`, reusable components, screens, and adaptive `AppShell`.
- `app/src/test/java/com/aistudio/lifetrackhub/` — JVM unit tests (`DomainEnginesTest`) and Robolectric Room persistence tests (`RoomPersistenceRobolectricTest`).

## Notes & Limitations

- The Firestore security rules test suite (`firestore.test.js`) was authored for emulator verification, though `@firebase/rules-unit-testing` is not installed in the standalone Android workspace; rules were deployed directly via Firebase setup.
- Ambient focus audio synthesis / confetti effects and local push-notification scheduling from the web version are not bundled in this Android build (the reminder preference toggle is preserved for future scheduling).
- Release APK/AAB signing requires your own Play release keystore outside this cloud workspace.

