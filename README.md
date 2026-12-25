# To-Do List (Android app + home screen widget)

A small, private to-do list for Android 12 and newer. It has a scrollable home screen
widget, works in English and Urdu, and has light and dark themes. Everything stays on
the phone: the app has no internet permission, no account, no ads and no analytics.

## What it does

**Home screen widget**

- Shows a scrollable list of unfinished tasks.
- Tap the circle next to a task to mark it done. The task leaves the widget at once.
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

The release APK is signed with one key that never changes. The key lives in GitHub
Secrets, not in this repository. Four secrets are needed:

| Secret name | What it holds |
| --- | --- |
| `KEYSTORE_BASE64` | the whole keystore file, written as one line of Base64 text |
| `KEYSTORE_PASSWORD` | the keystore password |
| `KEY_ALIAS` | the name of the key inside the keystore (`todolist`) |
| `KEY_PASSWORD` | the key password |

Add these four secrets once, before the first build. To set them, do this:

1. Keep the keystore file `release.jks` and its password somewhere safe (a password
   manager). Without them you cannot sign updates for the same app.
2. Turn the keystore file into one line of text:

   ```bash
   base64 -w0 release.jks > release.jks.b64
   ```

   On macOS use `base64 -i release.jks -o release.jks.b64`.
3. On GitHub open the repository → **Settings** → **Secrets and variables** →
   **Actions** → **New repository secret**, and add the four secrets above.
   Paste the contents of `release.jks.b64` into `KEYSTORE_BASE64`. (On a phone
   use a browser, not the GitHub app: the app does not show this page.)
4. Push any change to `main` (or press **Run workflow** on the Actions page).
   The workflow runs the tests, runs Android lint, builds and signs the release APK
   and publishes it on the Releases page.

The signing details are read from environment variables in `app/build.gradle.kts`;
no password or key is written in the code. The keystore file itself is listed in
`.gitignore` so it can never be committed by accident.

## How the build works

`.github/workflows/android.yml` runs on every push to `main`:

1. Sets up Java 17 and the Android SDK.
2. Decodes `KEYSTORE_BASE64` into a keystore file in the runner's temporary folder.
3. Runs `./gradlew testDebugUnitTest` (the unit tests) and `./gradlew lintDebug`.
4. Runs `./gradlew assembleRelease` and signs the APK with the secrets.
5. Publishes the APK on GitHub Releases as `v1.0.<run number>`.

The version code is `1000 + the GitHub run number`, so it goes up on every build and
Android accepts the new APK as an update of the old one. (Locally, without GitHub,
the version code stays at 1000.)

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

The code builds and the unit tests pass, but no Android phone or emulator was
available while it was made. Please check these on your phone:

1. **Install** – download the newest APK from Releases and install it. The app opens
   with the title "To-Do List".
2. **Add** – press +, type a task, press Add. It appears under "Pending".
3. **Widget** – long-press the home screen → Widgets → To-Do List → drag it out.
   The widget shows the pending task.
4. **Tick in widget** – tap the circle next to the task in the widget. It disappears
   from the widget and appears under "Completed" in the app.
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
