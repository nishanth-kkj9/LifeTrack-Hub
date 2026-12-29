# LifeTrack: fixes after checking Phases 1-7

For Google AI Studio. Checked against commit 956265a.

Rules: do one fix at a time, then build, run tests and report. Do not change the package name, Room schema, saved JSON format, Firebase config or library versions. Keep `AuthMode.LOGIN_REQUIRED = false`.

## Fix 1 (most important): "Mark first done" in the notification gets undone

**Cause.** `ReminderActionReceiver` writes straight to Room. `LifeTrackViewModel` keeps its own copy in `currentData`. In guest mode it loads Room only once (`loadGuestData` in `init`). If the app is still in memory, it keeps showing the task as open, and the next `persist()` writes the old copy back over Room.

**Do.**
- Add an app-wide `SharedFlow` in `LifeTrackApplication` that means "local data changed outside the UI".
- The receiver emits it after saving.
- `LifeTrackViewModel` collects it, reloads `localDataSource.loadUserData(userId)`, and updates `currentData` and `_uiState`. This applies to guest and signed-in users.
- Add a unit test for this.

**Phone test.** Open the app, press Home, tap "Mark first done" on the notification, return to the app. The task is done. Tick another task, close the app, reopen. Both stay done.

## Fix 2: Repeating tasks do not repeat

**Cause.** The task form saves `recurring` (daily, weekdays, weekly, monthly), but no code creates the next task.

**Do.**
- Put one function in `domain/` that marks a task done and, if `recurring != "none"`, adds the next occurrence.
- Use it everywhere a task can become done: `toggleTaskComplete`, the Board view (`TasksScreen.kt` calls `onUpdateTask` with status "done"), saving the task form as done, and `ReminderActionReceiver`.
- Next date: daily +1 day; weekdays next Mon-Fri; weekly +7 days; monthly +1 month. Count from the due date (today if it has none) and move forward until the date is after today.
- Copy the task with `completed = false`, `status = "todo"`, subtasks unticked and focus minutes empty.
- Give the new task an id made from the old series and the new date, so ticking twice never creates duplicates.
- Undo must also remove the new occurrence.
- Add unit tests for each repeat type and for undo.

## Fix 3: Guard against double taps

No screen uses `dropUnlessResumed`. Tapping Save or Back twice quickly may save twice or leave a blank screen. (Found by reading code; not reproduced.)

- Make each form save only once, and only call `popBackStack()` while the screen is resumed.

## Fix 4: Smooth transitions between tabs and screens

**Cause.** The `NavHost` in `AppShell.kt` sets no transitions, so it uses the default slow cross-fade. The shared top bar is also removed for Today, and both bars are removed on full-screen forms. They appear and disappear instantly, so the content jumps.

**Do.**
1. Give `NavHost` a short "fade through" for tabs (about 300 ms in total):

```kotlin
enterTransition = { fadeIn(tween(210, delayMillis = 90)) +
    scaleIn(tween(210, delayMillis = 90), initialScale = 0.96f) },
exitTransition = { fadeOut(tween(90)) },
popEnterTransition = { fadeIn(tween(210, delayMillis = 90)) +
    scaleIn(tween(210, delayMillis = 90), initialScale = 0.96f) },
popExitTransition = { fadeOut(tween(90)) },
```

2. Forms, detail screens and search: slide in from the right and slide back out, set on those `composable<...>` entries only:

```kotlin
enterTransition = { slideInHorizontally(tween(300)) { it / 4 } + fadeIn(tween(300)) },
popExitTransition = { slideOutHorizontally(tween(300)) { it / 4 } + fadeOut(tween(200)) },
```

3. Stop the jump: move the top bar out of the outer `Scaffold` into each destination (Today already draws its own header), so it moves with its screen. Keep each screen's collapse behaviour.
4. Show and hide the bottom bar with `AnimatedVisibility` (slide plus fade), not a plain `if`.
5. Keep `saveState` / `restoreState` in `navigateSingleTop`, so each tab keeps its scroll position.

**Phone test.** Switch quickly between all five tabs, open a form and go back with the back gesture. No jumping, flashing or blank frames. Turn on "Remove animations" in the phone's accessibility settings and check the app still works.

## Optional: the GitHub build file is out of date

`.github/workflows/ci.yml` builds modules `:shared` and `:androidApp`, which no longer exist (only `:app`). Remove those jobs, or ask me before replacing them with an `:app` build (it needs `google-services.json` as a secret and a debug keystore).
