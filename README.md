# To-Do List (Android app + home screen widget)

A small, private to-do list for Android 12 and newer. It has a scrollable home screen
widget, works in English and Urdu, and has light and dark themes. Tasks and settings are
stored locally. The app has no internet permission, account, ads, analytics, cloud backup,
or Android device-to-device backup. Because backup and transfer are disabled, tasks will
not automatically move to a new phone and will be lost if the app is uninstalled or its
app data is cleared. There is no export/import feature yet.

## What it does

**Home screen widget**

- Shows a scrollable list of tasks.
- Tap the circle next to a task to mark it done. It stays in place with a line through it;
  tap the circle again to undo. **Clear completed** in the app removes ticked tasks.
- The **+** button opens a small window for adding a task without opening the app.
- Tap the app name in the widget to open the app.
- Resize the widget like any other widget: the list gets longer or shorter with it.
- Follows the app's language (Urdu is right to left) and light/dark theme.

**In the app**

- Add a task with the **+** button.
- Tap a task's title to edit it.
- Delete a task with the bin button.
- Tick a task with the circle button; it moves to the **Completed** section.
- Restore a completed task with the ↻ button, or delete all completed tasks.
- Unfinished tasks stay in the list until you complete them (or delete them).
- Switch language with the button in the top bar (English ⇄ اردو).
- Pick Light, Dark or System in the settings button in the top bar.

## Getting the APK

1. Open the repository's **Releases** page (right hand side of the GitHub page).
2. Open the newest release and download `todolist-v1.0.N.apk`.
3. On the phone, tap the file and allow "Install unknown apps" when Android asks.

Every release has a higher version code than the one before, so installing a new
release updates the app and keeps your tasks.

## Signing key secrets (one time setup)

The release APK is signed with one key that never changes. The key lives in two
GitHub Secrets, not in this repository:

| Secret name | What it holds |
| --- | --- |
| `SIGNING_KEY_1` | line 1: the keystore password; after it: the first half of the key, Base64 |
| `SIGNING_KEY_2` | the second half of the key, Base64 |

The release workflow joins the two halves, decodes them into `release.jks` and signs the
release APK with it (`KEY_ALIAS` is `todolist`). The key is split in two only
because GitHub's secret box on a phone cut a longer paste short.

To set them: open the repository on GitHub → **Settings** → **Secrets and
variables** → **Actions** → **New repository secret**, and add both. Use a
browser, not the GitHub app (the app has no Secrets page).

Keep the keystore file `todolist-release-keystore.jks` and its password
(`todolist-signing-key.txt`) somewhere safe. Without them you cannot sign updates
for the same app.

The signing details are read from environment variables in `app/build.gradle.kts`;
no password or key is written in the code. The keystore and `todolist-signing-key.txt` password file are listed in
`.gitignore` to reduce the risk of committing them by accident. Git does not ignore files
that are already tracked, so check the repository history before storing either file in
the project folder.

## How the build works

Two separate GitHub Actions workflows keep validation and release publishing apart.

### Pull requests and pushes to `main`

`.github/workflows/android.yml` runs for pull requests targeting `main` and for pushes to `main`:

1. Sets up Java 17, the Android SDK and Gradle.
2. Runs `./gradlew testDebugUnitTest` and `./gradlew lintDebug` in the test job.
3. Builds `app-debug.apk` with `./gradlew assembleDebug` in a separate job.
4. Uploads the debug APK as the `todolist-debug-apk` Actions artifact for 14 days.

The test and debug-build jobs run independently, so a test failure does not prevent the debug APK from being built. This workflow has read-only repository permissions, does not use the signing-key secrets, and cannot publish a GitHub Release.

The debug APK is a test build, not the signed release APK. It uses the separate `com.nehal.todolist.debug` package name.

### Publishing a release

`.github/workflows/release.yml` is manual-only. To publish a release:

1. Open **Actions** → **Publish signed Android release** → **Run workflow**.
2. Select the `main` branch and tick `confirm_release`.
3. The workflow reruns unit tests and lint, signs the release APK using `SIGNING_KEY_1` and `SIGNING_KEY_2`, then publishes it on GitHub Releases as `v1.0.<run number>`.

The release workflow only proceeds when it is dispatched from `main` and `confirm_release` is true. It is the only workflow with release signing secrets and `contents: write` permission. Pull requests and ordinary pushes to `main` do not publish releases.

The repository already has a published `v1.0.9` release with version code `1009`. The new release workflow has its own run counter, so the build offsets that counter from the existing release: its first run produces `v1.0.10` with version code `1010`, and later releases continue increasing. Debug APKs use the separate application ID `com.nehal.todolist.debug`, so they can be installed alongside the production app without replacing its data.

## Tests

`app/src/test/java/com/nehal/todolist/` holds the unit tests, which run on a real
SQLite database through Robolectric:

- `TaskRepositoryTest` – adding, editing, completing, restoring and deleting tasks,
  blank titles, the ordering of pending and completed tasks, and the widget refresh
  after every change.
- `TaskPersistenceTest` – tasks are still there after the database is closed and
  opened again (a restart).

Run them yourself with:

```bash
./gradlew testDebugUnitTest lintDebug
```

## Project layout

```
app/src/main/java/com/nehal/todolist/
  MainActivity.kt            the app screen
  QuickAddActivity.kt        the small "add a task" window opened by the widget's + button
  data/Task.kt               Room table (id, title, isDone, createdAt, completedAt)
  data/TaskDao.kt            Room queries
  data/AppDatabase.kt        Room database, stored on the phone only
  data/TaskRepository.kt     the one place tasks are changed; refreshes the widget
  i18n/Strings.kt            every English and Urdu string
  settings/SettingsStore.kt  language and theme, saved in SharedPreferences
  ui/TodoApp.kt              the Compose screen (pending and completed lists)
  ui/TaskViewModel.kt        the screen's state
  widget/TodoWidgetProvider.kt   AppWidgetProvider: draws the widget, handles taps
  widget/TodoWidgetService.kt    RemoteViewsService + factory: fills the scrollable list
app/src/main/res/
  layout/widget_todo.xml          widget layout (list, + button, empty text)
  layout/widget_todo_item.xml     one task row (circle + title)
  xml/todo_widget_info.xml        widget info: resizable, 3x2 cells by default
```

## Phone checklist (not run on a real phone here)

These checks require an Android phone and are not covered by the GitHub Actions workflow:

1. **Install** – download the newest APK from Releases and install it. The app opens
   with the title "To-Do List".
2. **Add** – press +, type a task, press Add. It appears under "Pending".
3. **Widget** – long-press the home screen → Widgets → To-Do List → drag it out.
   The widget shows the pending task.
4. **Tick in widget** – tap the circle next to the task in the widget. It gets a line through it and stays
   in the widget and appears under "Completed" in the app.
5. **Scroll in widget** – add 10+ tasks and scroll inside the widget list.
6. **+ in widget** – tap + on the widget, add a task, and check it appears in the
   widget straight away.
7. **Edit** – tap a task's title in the app, change it, save.
8. **Delete** – tap the bin button on a task; it is gone from both lists.
9. **Restore** – tap the ↻ button on a completed task; it goes back to Pending.
10. **Urdu** – tap اردو in the top bar. The screen turns right to left and the widget
    turns right to left too. Tap English to switch back.
11. **Themes** – pick Light and Dark in the settings button; check both the app and
    the widget.
12. **Resize** – long-press the widget and drag its edges; the list grows and shrinks.
13. **Restart test** – force stop the app (Settings → Apps → To-Do List → Force stop),
    then reopen it: tasks are still there, widget still shows them.
14. **Phone restart test** – reboot the phone: the widget is still on the home screen
    and still shows the same tasks.
15. **App update test** – when a newer release appears, install it over the old one
    (do not uninstall): the tasks must still be there and the version number must go
    up (Settings → Apps → To-Do List → App info).
16. **No internet** – in Settings → Apps → To-Do List → Permissions, there should be
    no internet permission listed.
