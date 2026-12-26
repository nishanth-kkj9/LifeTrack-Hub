# LifeTrack Hub: redesign instructions

## How to use this file

Do **one phase at a time, in order**. After each phase, build the app, fix any errors, list what you changed, then **stop and wait** for my approval.

## Goal

Turn LifeTrack Hub into a simple, clean app that feels like a normal Android app (like Google Tasks or Google Calendar), not a web dashboard. Remove all VTU and academic features. Keep every other feature working.

This is an existing native app written in Kotlin and Jetpack Compose. **Edit it. Do not rebuild it from scratch.**

## Rules for every phase

1. Kotlin, Jetpack Compose and Material 3 only. No WebView, HTML, React or TypeScript.
2. No AI features, Gemini calls or API keys.
3. Do not change the package name, application ID, Firebase configuration or sign-in method.
4. Do not change the saved data format. Keep the Room tables, entity fields, database version, Firestore field names and `firestore.rules` exactly as they are.
5. Do not add, remove or upgrade libraries unless a phase cannot be done without it. If so, ask me first.
6. Keep every non-academic feature. If one does not fit the new design, move it and tell me where. Never delete it silently.
7. Every screen needs light and dark mode, plus loading, empty and error states.
8. Touch targets are at least 48dp. Every icon button has a content description. Text follows the system font size.
9. Keep edge-to-edge layout. Nothing may hide behind system bars, the keyboard or the + button.

## Design rules

- **Lists, not boxes.** Use `ListItem` rows with section headers and spacing. Use a card only for a single summary that must stand out.
- **No banner images** or gradients.
- **One main action per screen**, shown as a floating action button (FAB).
- **Top app bar:** screen title and at most two icons.
- **Tabs** (`PrimaryTabRow`) to switch between views. **Filter chips** only to filter a list.
- **Forms:** adding or editing opens a full screen (or a bottom sheet for quick add), not a large dialog. Dialogs are only for short confirmations.
- **Dates and times:** use the Material date and time pickers, never typed text. Time is always optional for tasks.
- **Delete:** swipe or menu, followed by an Undo snackbar.
- **Spacing:** 16dp screen margin, steps of 4dp and 8dp.
- **Colour:** use wallpaper colours on Android 12 and later (`dynamicLightColorScheme` / `dynamicDarkColorScheme`). On older versions use the current teal theme. Use colours from `MaterialTheme.colorScheme`, not hard-coded values in screens.
- **Type:** use `MaterialTheme.typography` styles. Avoid extra bold overrides.
- **Words:** short, plain, sentence case.

## New navigation

Bottom bar with five items: **Today, Tasks, Calendar, Money, More**.

**More** is a normal screen (not a bottom sheet) listing Habits, Notes, Insights and Settings. On screens 600dp and wider, use a navigation rail.

Each screen opened from More has a back arrow. The system back button must return to the previous screen.

---

## Phase 1: Remove VTU and academic features

Remove the whole Academics section: exams, attendance, marks, SGPA/CGPA, rankings, syllabus, question papers, campus and job listings.

- Delete `AcademicsScreen.kt`, `VtuHubTabs.kt`, `VtuEngine.kt`, `VtuSyncCatalog.kt` and `img_academics_banner.jpg`.
- Remove the Academics route and tab. Until Phase 3, the bottom bar is Today, Tasks, Money, More, with Calendar under More.
- Remove exams from Today, Calendar, search and sample data.
- Remove the exam and VTU functions in `LifeTrackViewModel.kt`.
- Remove the VTU tests in `DomainEnginesTest.kt`. Keep the other tests.
- Remove VTU and academic wording from `strings.xml`, the sign-in screen, `metadata.json` and `README.md`.
- In `SampleData.kt`, remove the exam records and the `pyq` tag.

**Important, to protect saved data:** keep `ExamReminder`, `ExamTopic`, `VtuProfile`, `VtuSemesterData`, `VtuSubjectRecord`, `ExamEntity`, the `exams` table and the `exams` and `vtuProfile` fields in sync, backup and restore. Mark them as unused legacy data. Where `VtuEngine.initialProfile()` is used, use `VtuProfile()` instead.

**Done when:** the app builds, tests pass, no academic feature is visible, and existing tasks, money, habits and notes still load.

## Phase 2: Theme and shared components

- Update `Color.kt`, `Theme.kt` and `Type.kt` to follow the design rules, including wallpaper colours.
- In `CommonComponents.kt`, create shared pieces: section header, task row, empty state, loading state and error state.
- Replace the bordered card style used for ordinary lists.

**Done when:** light and dark mode are readable and the app builds.

## Phase 3: Navigation

- Build the new five-item bottom bar, navigation rail and More screen in `AppShell.kt`.
- Simplify the top bar. Search stays as an icon. Show a sync icon only while syncing, offline or failed; "Sync now" also lives in Settings.
- Move the focus timer off the global top bar to the Tasks screen and task details.

**Done when:** every screen is reachable and back behaves correctly.

## Phase 4: Today and quick add

Today is one scrolling list:

1. Date and a short greeting as plain text
2. **Tasks:** overdue and due today first, maximum 5, then "View all"
3. **Habits:** one tap to check in
4. **Money:** one row showing this month's spending against budget
5. **Daily check-in:** one row

Remove the photo banner and the four stat tiles.

The **+** button opens a bottom sheet with a task field focused and the keyboard open. Saving a task needs only a title. Keep natural-language parsing (`#category`, `!priority`, date, time). Offer Expense, Habit and Note as one-tap alternatives.

**Done when:** a task can be added with: tap +, type, save.

## Phase 5: Tasks

- Tabs: **List, Board, Priority, Schedule** (the existing list, Kanban, Eisenhower and schedule views).
- Tap a row to open details. Tap the circle to complete. Keep the star.
- Full-screen add/edit form. Show title and due date first; put other fields under "More options".
- Keep subtasks, templates, recurring tasks, focus timer and session history.

## Phase 6: Money

- Top: month switcher and one summary of income, expense, balance and budget.
- Tabs: **Transactions** (grouped by date, search and filters), **Budgets** (category chart and limits), **Recurring** (including upcoming bills).
- FAB adds an expense. The form shows amount first with a number keyboard, then category, date and payment method. Income is a toggle.

## Phase 7: Habits and Notes

- **Habits:** a list with one-tap check-in and streak. Details screen holds the heatmap, strength score, daily notes and vacation pauses.
- **Notes:** list with search, tabs for Active, Pinned and Archived, category chips, full-screen editor, and share.

## Phase 8: Calendar and Insights

- **Calendar:** month grid with small dots, selected day's items listed below. Respect the week start setting.
- **Insights:** 7 days, 30 days and All tabs. Few, clearly labelled summaries. Daily check-in opens full screen. Keep the existing correlation rules.

## Phase 9: Settings, sign-in and search

- **Settings:** grouped list rows: Account, Appearance, Calendar and time, Data (backup, restore, CSV, sample data, reset), Delete account. Keep the typed `DELETE` confirmation. Hide the reminders switch, because reminders are not built yet; keep its saved value.
- **Sign-in:** app icon, name, one line of text and the Google button.
- **Search:** full-screen Material search bar covering tasks, notes, habits and transactions.

## Phase 10: Final check

Go through every screen and report pass or fail for each:

- Light and dark mode
- Largest system font size
- Small phone and tablet width
- Offline, then back online
- Rotating the screen while filling in a form
- Undo after delete
- Backup, then restore
- No academic or VTU wording anywhere visible
- All unit tests pass

Fix failures, then update `README.md`.
