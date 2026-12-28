# LifeTrack: make it feel like a real Android app

For Google AI Studio. Attach `LifeTrack screens.png` with this file.

Screens in the image, top row: Today, Tasks, Money, Habits. Bottom row: Quick add, Today (dark), Outside the app (notification, widget, app shortcuts).
The image shows layout and style. It uses sample data. On Android 12+ the colours come from the user's wallpaper.

## Rules (all phases)

1. Do ONE phase at a time. Build, run tests, report, then stop.
2. Do not change the package name, application ID, Firebase config, Room schema or saved JSON format.
3. Keep `AuthMode.LOGIN_REQUIRED = false`. Do not delete the login code.
4. Do not remove any feature. Controls may move into menus or sheets.
5. Do not add libraries or upgrade versions without asking me. In particular, keep Compose BOM `2025.09.00`. BOM `2026.12.00` reportedly needs compileSdk 37.1.
6. Keep 48dp touch targets, contentDescription on icon buttons, and support for large font size and dark theme.
7. In each report say what you checked on a device or emulator, and what you only checked by reading code or building.

## Phase 1: Fix what is broken

**1.1 Fonts.** `res/font/outfit.ttf` and `plus_jakarta_sans.ttf` each contain only the Regular weight and have no ₹ sign. So bold text is not really bold.
- In `ui/theme/Type.kt` use `FontFamily.Default` for every style. Keep sizes and weights. Delete the two font files.

**1.2 Greeting.** In guest mode `TodayScreen.kt` shows "Good evening, there".
- With no user name, show only "Good evening".

**1.3 Reminders never fire.** `LifeTrackReminderWorker.schedule` is only called from `setTaskRemindersEnabled`, no screen calls that function, and `POST_NOTIFICATIONS` is never requested.
- Add a "Daily reminder" switch in `SettingsScreen.kt`.
- Request the notification permission on Android 13+ when the user turns the switch on, or first saves a task with a due date. If refused, show the switch as off with a short explanation and a button to system notification settings.
- On app start, if the setting is on, schedule the work with `ExistingPeriodicWorkPolicy.KEEP`.
- Run it every 24 hours, with an initial delay to the next 9:00 AM. WorkManager timing is approximate; say so in the setting text ("around 9 AM").

**1.4 White flash in dark mode.** `res/values/themes.xml` is light only.
- Add `res/values-night/themes.xml` with parent `android:Theme.Material.NoActionBar`.
- Set `android:windowBackground` in both to the app background colour.

**Check:** ₹ and bold text render correctly; greeting is right; a test notification arrives; no white flash when opening in dark mode.

## Phase 2: Shared look

- Add one reusable grouped list component: rows on `surfaceContainerLow` (or a tone that contrasts with the background), 2dp gap, outer corners 20dp, inner corners 4dp, 16dp side margin. Use it on Today, Tasks, Money, More and Settings instead of full-width dividers.
- Section titles: `titleSmall` in `primary`.
- Bottom bar and rail: filled icon for the selected tab, outlined for the others (material-icons-extended is already in the project).
- One large title per screen (`MediumTopAppBar` that collapses on scroll). Top bar holds at most search and one overflow menu.
- Only one search per screen: remove the permanent search text fields on Tasks and Money and use the top bar search icon.

## Phase 3: Today

In this order:
1. Date (small), greeting (large), search icon.
2. One summary container with three numbers and thin progress bars: tasks done, habits done, spent today.
3. "Up next": overdue and today's open tasks, maximum 3, with "View all".
4. "Habits": a row of round toggle buttons (icon, short name, streak). Done = filled, rounded square, tick.
5. Money row (left this month + progress) and Daily check-in row.
6. Extended button "Add" that opens Quick add.

Keep the existing empty state and "Load sample data".

## Phase 4: Tasks and Money

**Tasks**
- One chip row only: Open (default), Today, Upcoming, Filter. Filter opens a bottom sheet with the remaining statuses, categories and sort.
- Move List / Board / Priority / Schedule, Templates, Focus timer and Clear done into the overflow menu. Remember the chosen view.
- List view groups: Overdue, Today, Tomorrow, Later, No date.
- Priority colours the check circle AND is written in the second line (not colour only).
- Swipe right = complete, swipe left = delete. Both show a snackbar with Undo.

**Money**
- Summary container: month arrows, large "Left to spend", progress bar, "spent of budget". If there is no budget, show Income, Expense and Balance instead.
- Segmented buttons: Activity, Budgets, Recurring (replaces the tab row). Keep the charts and category breakdown under Budgets or a "Charts" item in the overflow menu.
- Transactions grouped by day with a category icon and right-aligned amount. Income has a "+" and the primary colour.
- Extended button "Add expense".

## Phase 5: Habits and Quick add

**Habits:** one container per habit with icon, name, streak, a big tick button for today, and the last 7 days ending today. Do not allow marking future days. Add a back arrow (it is opened from More).

**Quick add (bottom sheet):** segmented Task / Expense / Habit / Note. The keyboard opens automatically. For tasks, show what `NaturalLanguageTaskParser` understood as chips (date, time, priority, category) while typing. "More options" opens the full form with the typed text kept. The Save button stays above the keyboard (`imePadding`).

## Phase 6: Feel like Android

- Make the full-screen forms (task, transaction, habit, note, check-in, search) real `NavHost` destinations instead of boolean overlays, so system back and the predictive back gesture animate correctly. Keep unsaved-changes handling and state after rotation.
- Use `Modifier.animateItem()` on list rows so completing and deleting animate.
- Light haptic on complete task, tick habit and save.
- Check edge-to-edge: nothing hidden under status bar, navigation bar or keyboard.

## Phase 7: Outside the app

- **Themed icon:** add a `<monochrome>` layer to both files in `mipmap-anydpi-v26`.
- **App shortcuts** (`res/xml/shortcuts.xml`): New task, Add expense, New note. Make `MainActivity` `singleTop` and handle the intent in both `onCreate` and `onNewIntent`.
- **Notification actions:** "Mark first done" (name the task in the text) and "Snooze 1 hour". Tapping the notification opens Tasks. Use `PendingIntent.FLAG_IMMUTABLE`.
- **Home screen widget:** today's first 3 open tasks and an add button, built with plain `RemoteViews` (no new library). Refresh it whenever tasks change and after midnight. Support light and dark.

## Final check

Test on a small phone, a large phone and a tablet or landscape; light and dark; font size 200%; TalkBack on Today and Tasks; rotate during a form; kill and reopen the app and confirm data is still there.
