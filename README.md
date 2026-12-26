# LifeTrack Hub (Android)

Native **Kotlin + Jetpack Compose** Android app for personal tasks, calendar, money, habits, notes, and daily insights, backed by **Firebase Authentication (Google Sign-In)** and **Cloud Firestore**.

## Core Features

- **Today**: One scrolling list with the date and greeting, up to 5 overdue/due-today tasks with a **View all** link, one-tap habit check-ins, this month's spending against budget, and a daily check-in row. The **+** button opens a quick-add bottom sheet focused on task entry with natural-language parsing (`#category`, `!priority`, date, time) plus one-tap Expense, Habit, and Note actions.
- **Tasks**: **List, Board, Priority, and Schedule** tabs; clean list rows with completion circle, star, and swipe-to-delete with Undo; search, sort, category chips, Clear done with Undo, templates, subtasks, recurring tasks, and Pomodoro focus timer with session history. Adding or editing opens a full-screen form (title, Material date picker, and optional Material time picker first; other fields under **More options**).
- **Calendar**: Clean month grid with small dots for tasks, habits, and transactions, respecting the Monday/Sunday week start preference, plus the selected day's items listed below.
- **Money**: Month switcher and a single summary card for income, expense, balance, and budget, with **Transactions** (date-grouped ledger with search, filters, and swipe-to-delete with Undo), **Budgets** (category chart and limits), and **Recurring** (including upcoming 30-day bills) tabs. Adding or editing opens a full-screen form with amount first, decimal keyboard, Income/Expense toggle, category chips, Material date picker, and payment method.
- **Habits**: Clean list with one-tap check-in, streak, and swipe-to-delete with Undo. Full-screen details hold the strength score, 28-day heatmap, daily notes, and vacation pauses with Material date pickers.
- **Notes**: Search bar, **Active, Pinned, and Archived** tabs, category chips, swipe-to-delete with Undo, markdown-lite previews, Android share export, and a full-screen editor with overflow actions.
- **Insights**: **7 days, 30 days, and All** tabs with a concise summary card, theme-colored sleep and mood trend chart, deterministic Pearson correlations (`n >= 3` paired days), recent check-ins, and a full-screen Daily check-in form with a Material date picker.
- **Search**: Full-screen Material 3 search bar covering tasks, habits, notes, and transactions.
- **Settings & Sign-in**: Grouped list rows for Account (including **Sync now** and **Sign out**), Appearance (System/Light/Dark), Calendar and time (24-hour time and week start), Data (JSON backup/restore, transactions & tasks CSV exports, sample data, reset data), and Delete account (typed `DELETE` confirmation). The reminders switch is currently hidden while keeping its saved value intact. Sign-in shows the app icon, name, one line of text, and the Google button.

## Navigation & Design

- **Bottom bar** (phones): **Today, Tasks, Calendar, Money, More** (`More` is a screen linking to Habits, Notes, Insights, and Settings with back navigation).
- **Navigation rail** (`>= 600dp` width): All 8 destinations side-by-side.
- **Material 3 styling**: Dynamic wallpaper colors on Android 12+ with a teal fallback on older versions, light and dark mode support, edge-to-edge layout with system bar and keyboard insets, 48dp minimum touch targets, `rememberSaveable` form state preservation across rotation, and Undo snackbars for deletes.

## AI-Free Architecture

LifeTrack Hub contains **zero AI integrations**: no Gemini, no OpenAI, no Firebase AI Logic, no chatbots, and no AI API keys or backend services. All insights, task parsing, habit scoring, and financial summaries run deterministically on-device using standard Kotlin calculations and database queries.

## Architecture & Tech Stack

- **Language & UI**: Kotlin, Jetpack Compose, Material 3, type-safe Navigation Compose (`@Serializable` routes), adaptive `NavigationBar` / `NavigationRail`, `enableEdgeToEdge()`, local Outfit & Plus Jakarta Sans typography.
- **Local-First Persistence & Sync**: Room SQLite (`lifetrack_hub.db`, KSP, schema version 1 unchanged) for durable offline caching and Pomodoro session history, Cloud Firestore (`users/{uid}`) with named database ID from `firebase_applet_config.xml`, deterministic per-record `updatedAt` last-write-wins merge, WorkManager (`LifeTrackSyncWorker`), and DataStore Preferences for client-only settings. Legacy unused academic data structures (`ExamReminder`, `ExamTopic`, `VtuProfile`, `VtuSemesterData`, `VtuSubjectRecord`, `ExamEntity`, and the `exams` table) remain preserved in the schema for saved-data compatibility.
- **Authentication**: Google Sign-In exclusively via Jetpack `CredentialManager` (`GetSignInWithGoogleOption` & silent `GetGoogleIdOption`).

## Project Structure

- `app/src/main/java/com/aistudio/lifetrackhub/domain/` — Data models and pure Kotlin engines (`HabitScoringEngine`, `FinanceEngine`, `CorrelationEngine`, `NaturalLanguageTaskParser`, `TaskFilterSortEngine`, `ReminderDigestBuilder`, `DateUtils`, `SampleData`).
- `app/src/main/java/com/aistudio/lifetrackhub/data/` — `LifeTrackRepository`, `LocalPreferencesStore`, `FirestoreErrorHandler`, `local/`, `notifications/`, and `sync/`.
- `app/src/main/java/com/aistudio/lifetrackhub/viewmodel/` — Auth-scoped `LifeTrackViewModel`.
- `app/src/main/java/com/aistudio/lifetrackhub/ui/` — Theme, `AuthScreen`, full-screen overlays (`TaskDialogs`, `TransactionFormScreen`, `HabitOverlays`, `NoteEditorScreen`, `DailyCheckinScreen`, `FullScreenSearch`, `QuickAddSheet`), shared components, screens, and adaptive `AppShell`.
- `app/src/test/java/com/aistudio/lifetrackhub/` — JVM unit tests (`DomainEnginesTest`) and Robolectric Room persistence tests (`RoomPersistenceRobolectricTest`).

## Notes & Limitations

- Automated verification in this workspace runs `compile_applet` and JVM/Robolectric unit tests; physical device / emulator UI checks (visual font scaling, live offline toggle, SAF file picker round-trip) should be confirmed on the streaming emulator or a real device.
- Release APK/AAB signing requires your own Play release keystore outside this cloud workspace.
