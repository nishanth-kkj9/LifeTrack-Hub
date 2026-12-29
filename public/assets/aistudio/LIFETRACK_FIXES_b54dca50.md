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

## Optional: the GitHub build file is out of date

`.github/workflows/ci.yml` builds modules `:shared` and `:androidApp`, which no longer exist (only `:app`). Remove those jobs, or ask me before replacing them with an `:app` build (it needs `google-services.json` as a secret and a debug keystore).
