# To-Do List (Android app + home screen widget)

A local-only to-do list for Android 12 and newer. Tasks and settings are stored in
Android app-private storage. The database is not separately encrypted by the app; it
relies on Android's application sandbox and device encryption. The app does not declare
the INTERNET permission and has no account, ads, analytics, cloud backup, or Android
device-to-device backup. Users can manually export an encrypted task backup to a
location they choose. Without such a backup, tasks are permanently lost if the app is
uninstalled or its app data is cleared. Task titles are shown in the home-screen widget
and may be visible on the launcher; do not put passwords or other secrets in task text.

## What it does

**Home screen widget**

- Shows a scrollable list of tasks.
- Tap the circle next to a task to mark it done. It stays in place with a line through it;
  tap the circle again to undo. **Clear completed** in the app removes ticked tasks after
  a confirmation.
- The **+** button opens a small window for adding a task without opening the app.
- Tap the app name in the widget to open the app.
- Resize the widget like any other widget: the list gets longer or shorter with it.
- Follows the app's language (Urdu is right to left) and light/dark theme.

**In the app**

- Add a task with the **+** button.
- Tap a task's title to edit it.
- Delete a task with the bin button and confirm the deletion in the dialog.
- Tick a task with the circle button; it moves to the **Completed** section.
- Restore a completed task with the ↻ button, or delete all completed tasks after a
  confirmation.
- Unfinished tasks stay in the list until you complete them (or delete them).
- Switch language with the button in the top bar (English ⇄ اردو).
- Pick Light, Dark or System in the settings button in the top bar.
- Export and restore password-encrypted task backups from the settings menu.

## Encrypted backup and restore

Use the settings button in the top bar, then choose **Export encrypted backup** or
**Import encrypted backup**. Backups contain task titles, completion state and task
timestamps. They do not include the app's language or theme preferences.

**Export:** enter a password of at least 12 characters twice, then choose a destination
in Android's system document picker. The app encrypts the backup before writing it.
The app does not save the password. Keep it separately and remember it: a forgotten
password cannot be recovered, and the backup cannot be decrypted without it.

**Import:** enter the backup password and choose the `.tdbackup` file. The app checks
the file's authentication tag and validates the complete task list before showing an
import preview. No database rows are changed before you choose an action.

- **Merge** keeps other local tasks and updates tasks previously imported from the same
  backup source. Repeated imports from that source do not create duplicate rows.
- **Replace all** requires a second confirmation and deletes the current task list before
  restoring the selected backup.

The backup file is encrypted with AES-256-GCM. Its key is derived from the password
using PBKDF2-HMAC-SHA256 with a random salt and 600,000 iterations. The app never sends
the backup to a server. You may choose a cloud drive in Android's document picker, but
that is an explicit user-selected file destination, not automatic app backup.

Android backup and device-to-device transfer remain disabled. Make and store a backup
yourself before uninstalling, clearing app data, or changing phones. Keep the password
separate from the backup file.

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

The release workflow joins the two halves, decodes them into `release.jks`, detects
whether the file is JKS or PKCS#12, validates that format with `keytool`, and passes the
detected store type to Gradle. It signs the release APK with alias `todolist`. The key is
split in two only because GitHub's secret box on a phone cut a longer paste short.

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
3. Builds the debug APK and an unsigned release variant in a separate job.
4. Runs Compose UI instrumentation tests on an Android 12 emulator.
5. Verifies the debug merged manifest has no INTERNET permission, no Android backup, and no unintended exported activities or receivers.

The jobs run independently. All have read-only repository permissions and do not use
signing-key secrets. Third-party Actions are pinned to reviewed commit SHAs. The Gradle
Wrapper distribution checksum is pinned and the Gradle setup Action validates the Wrapper
JAR. Maven Central has a mirror configured before the direct Central fallback to reduce
CI failures caused by rate limiting.

The debug APK is a test build, not the signed release APK. It uses the separate `com.nehal.todolist.debug` package name. CI does not distribute it. To build it locally, run `./gradlew assembleDebug`; the APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### Publishing a release

`.github/workflows/release.yml` is manual-only and runs from `main`. The build job
checks out the exact commit SHA that triggered the manual dispatch, rather than a later
moving `main` branch tip.

- To build and verify a signed APK without publishing it, run **Build and publish signed Android release** with `prepare_signed_apk` enabled and `publish_release` disabled. The workflow downloads the published `v1.0.9` APK, verifies signing-certificate continuity and increasing version code, installs v1.0.9, creates a test task, updates to the new signed APK, and confirms that the task survives. It then checks a clean installation. The signed APK is uploaded as a temporary Actions artifact for review (7 days).
- To publish, explicitly enable both `prepare_signed_apk` and `publish_release`. The second job has `contents: write` permission and is the only job that can create a GitHub Release. The build/signing job has only `contents: read`.
- Pull requests and ordinary pushes to `main` cannot publish a release.

The repository already has a published `v1.0.9` release with version code `1009`. The new release workflow offsets its run counter from that baseline: run 1 produces `v1.0.10` with version code `1010`. Build-only runs consume run numbers, so later published labels may skip, but version codes always increase. Debug APKs use the separate application ID `com.nehal.todolist.debug`, so they can be installed alongside the production app without replacing its data.

## Tests

`app/src/test/java/com/nehal/todolist/` holds the unit tests, which run on a real
SQLite database through Robolectric.

- `TaskRepositoryTest` – adding, editing, completing, restoring and deleting tasks,
  blank titles, the ordering of pending and completed tasks, and the widget refresh
  after every change.
- `TaskPersistenceTest` – task records remain after the Room database is closed and
  reopened in a new database instance; this is a database persistence test, not a
  full device reboot test.
- `QuickAddViewModelTest` – duplicate submission protection and retry after a failed
  save without losing the draft.
- `ActivityLifecycleTest` – state survives Activity recreation.
- `SettingsStoreTest` – language and theme preferences persist.
- `WidgetComponentSecurityTest` – widget components are private/protected, Android
  backup is disabled, and the app does not request Internet access.
- `EncryptedTaskBackupCodecTest` – encrypted round trips, Unicode task titles, wrong
  passwords, tampering, malformed files, empty backups and password handling.
- `TaskBackupMigrationTest` – version-1 task data survives the version-2 backup-identity
  table migration.

`app/src/androidTest/java/com/nehal/todolist/TodoAppUiTest.kt` runs on the Android 12
emulator and covers the user-facing task flow, deletion confirmations, Urdu entry,
theme changes, Activity recreation, and merged-manifest privacy checks (no INTERNET
permission or Android backup, with only the expected components exported).

Run them yourself with:

```bash
./gradlew testDebugUnitTest lintDebug
```


## Known build-toolchain security advisory

The current Android Gradle Plugin (`com.android.tools.build:gradle:8.13.2`) brings in
`org.bouncycastle:bcprov-jdk18on:1.79` through its build-time `builder` dependency.
CVE-2026-8763 affects Bouncy Castle versions before 1.85 (upstream severity CVSS 9.1,
Critical). This is a Gradle/Android build-tool dependency, not a dependency declared by
the app and not a library observed in the APK runtime dependency set. It remains a
build-host supply-chain risk when the affected certificate-validation code path is used.
No compatible upstream AGP release with Bouncy Castle 1.85 or newer has been verified
for this project's toolchain. Do not force an arbitrary Bouncy Castle override into the
AGP classpath; upgrade when a compatible upstream release resolves it, or validate a
plugin-classpath override with complete build, lint, UI, signing and install/update tests.

The Daybreak automated security scanner and GitHub security-alert endpoints were not
available for this repository connection during this review. This review therefore does
not claim a clean automated vulnerability or secret scan.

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
  widget/TodoWidgetProvider.kt       exported Android widget-update receiver and widget renderer
  widget/TodoWidgetActionReceiver.kt private receiver for task-changing widget clicks
  widget/TodoWidgetService.kt        RemoteViewsService + factory for the scrollable list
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
8. **Delete** – tap the bin button, cancel once, then confirm; verify the task disappears.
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
16. **Network permission** – inspect the APK merged manifest and confirm that
    `android.permission.INTERNET` is not declared. INTERNET is not a runtime permission
    displayed in Android Settings.
