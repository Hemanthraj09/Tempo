# Tempo | Start here in a new chat

**Tempo is an Android gym attendance tracker for a small beta of about five people.** A user chooses a weekly workout plan, pins one gym and carries their phone as usual. Tempo can record visits while the screen is locked. It shows which days they attended, how long they stayed, how consistently they followed their plan and what workout comes next. A normal visit should take zero taps. Location can indicate presence near the gym. It cannot establish what exercises someone did.

**Tempo v1.2 · 29 December 2026** is the published Android release, versionCode `11`, package `app.tempo.gym`. [Release page](https://github.com/Hemanthraj09/Tempo/releases/tag/v1.2) · [Tagged source at ee08e3e](https://github.com/Hemanthraj09/Tempo/tree/v1.2). This update simplifies the dashboard, checks gym saves and animates fresh launches. Physical-device validation is still open. There is no shipped iPhone app, Play Store build or server that runs the attendance logic.

[User journey](#the-user-journey) · [Attendance](#how-attendance-works) · [Progress and reminders](#plans-progress-and-reminders) · [Architecture](#architecture-and-data-flow) · [Data and sync](#accounts-storage-and-sync) · [Upgrades](#upgrades-and-recovery) · [Build and release](#build-test-and-release) · [Open work](#verification-and-next-steps) · [UX audit](docs/ux-audit.md) · [File tree](#project-work-breakdown)

## Instructions for the next chat

- Treat this document as the starting context. Follow the owner’s latest request. If they paste only the handoff, acknowledge the current state and ask what they want to work on. Treat the backlog as context. Wait for an explicit request before publishing a release or deploying rules.
- With repository access, read `AGENTS.md` and this handoff first. Run `git status --short --branch` and `git log -1 --oneline`. Check for newer changes and preserve uncommitted work. Without the source, use this document for explanation and planning. Request the relevant files or checkout before editing or claiming a build.
- **Update `handoff_tempo.md` in the same change as every project update.** Record behavior, paths, architecture or schema changes, setup, actual checks, release artifacts, limitations and next steps. Keep the file tree current. Never include credentials, private keys, login tokens, personal backups, emails, real visits or gym coordinates.
- **Protect installed history, the package ID and original signing identity.** Keep guest use, offline recording, low battery use, easy corrections and smooth navigation. Stay with Java and the bundled web UI. The owner ruled out a Flutter rewrite and removed exercise, set and rep logging. Keep old exercise fields readable. Group features are deferred.

## The user journey

On a fresh launch Tempo animates Tempo’s orange bars, reveals the wordmark and fades into the appropriate screen. Returning from another app or permission request skips the animation.

1. **Start or return.** A fresh Android install offers Continue as guest, Google, email sign-in or email registration. A guest can start offline. A fresh account without local setup may first show email verification or wait for its first online restore. Existing guest data and previously selected profiles should reopen without repeating setup.
2. **Make a weekly plan.** Choose training days first. The remaining days are rest days. Select one of 23 editable split templates or create a custom split, name each session and choose whether missed workouts carry forward. The plan starts today. The initial weekly goal equals the number of selected days. It can be changed independently later.
3. **Choose how to log visits.** The Home setup card opens a Leaflet map. Use a one-time location fix, tap the map or enter coordinates. Set the gym name, optional city and country, radius and minimum stay. Defaults are 100 m and 20 minutes. On Android 8 or newer, automatic detection needs Google Play services, device location, precise location and background access. Ask for foreground access first, then Allow all the time. Manual logging works without these permissions.
4. **Train and review.** After setup, the app opens Home. The four tabs below cover the everyday workflow. A visit is saved locally first. Verified accounts can also sync it. Guest users should export a private backup before moving phones.
5. **Correct a mistake.** Tap a date or a visit. The plus action adds a visit and the three-dot menu offers Edit visit, Log here today and Delete visit. Manual entries need a gym, a start no later than now and 1–1,440 minutes. Editing an automatic visit keeps its ID, marks it manual and clears the live session if it is the same one. Deleting a visit offers a short Undo action. Edits recalculate progress and can change the carried workout order.

| Tab | What the user sees and does |
| --- | --- |
| Home | Today’s workout or rest status, goal progress, remaining opportunities, streak, average visit duration this week, week strip, recent visits, Replay and tracking actions. Tap the workout to edit the weekly plan. |
| Calendar | Browse months, review monthly visits and total gym time, edit the full current weekly plan, open a date, add a visit or correct history. |
| Progress | Switch week, month or year, move between periods, review charts, attendance, milestones and Gym passport. Replay creates shareable recap slides. |
| Settings | Manage identity, gym pin, detection, tracking health, weekly goal, plan, reminders, widgets, Gym passport, backup, permissions and app updates. Smart tracking appears after saving a pin. |

Tabs retain their scroll positions in memory. Home and Calendar browse months independently. Progress keeps its selected period. Explicit history jumps take precedence. Snapshot changes and local day rollover invalidate cached screens. A process restart opens Home for an onboarded user.

## How attendance works

**Example.** On a training day, a user with a 20-minute minimum enters at 6 PM. At 6:20 PM a dwell signal records one estimated 20-minute visit. An exit at 7:15 PM updates that same visit to 75 minutes. A second 30-minute visit that day gives two visits, 105 total minutes and one attended day. Adaptive users can tap Track now for the second trip.

### Tracking modes

| Mode | When the gym is monitored |
| --- | --- |
| All day | Default when automatic detection is enabled. Google Play services watches one geofence, including rest days. Tempo does not continuously record a GPS route. |
| Adaptive | Watches around a learned start on each planned training day. A seven-day preview shows predicted windows. For uncertain days the user can allow all-day tracking while learning or leave monitoring off. A planned rest day creates no window of its own. |
| Manual | Disables the geofence and keeps the saved pin and history. Notifications have their own controls. Users can log visits without a pin. |

**Learning.** For each weekday, use the first visit on up to eight matching dates in the preceding 12 weeks. Manual, corrected and synced visits contribute across gyms within the active profile. Average duration uses completed first visits of 1–360 minutes and excludes estimates. At least three examples are needed. Start from the median. A tight cluster of the latest three can replace an old pattern. Both latest starts must fall within 90 minutes of the chosen center. Require at least 75% agreement unless the latest three fit within one hour. Otherwise show a variable routine and use the chosen learning preference.

**Window.** Start 60 minutes before the prediction and end at least 180 minutes after it, or average duration plus 60 minutes after it if longer. Widen both sides by the largest matching deviation, up to 90 minutes. A consistent 6 PM start with a 75-minute visit gives 5–9 PM. Alarms are inexact. Windows can cross midnight. A session that has started can continue beyond the cutoff within its six-hour limit. A qualifying automatic exit closes that day’s adaptive window. **Track now** adds up to three hours for an unexpected arrival. Ending the override returns to the schedule and protects an open visit.

**Learning limitation.** When the phone is outside every window, Tempo has no arrival signal to learn from. For shifting schedules, use All day, enable learning coverage, tap Track now before arriving or log missed visits manually. A late activation cannot recover the true arrival time. Nearby homes and shops can produce false visits. A smaller radius can increase missed visits.

### From location signal to saved visit

| Event | Result |
| --- | --- |
| ENTER | Open a pending session. A fresh entry can reset an unconfirmed start after a missed short exit. |
| DWELL | Confirm the minimum stay, inferring a start when needed. Store an estimated visit with a stable ID. |
| EXIT | Discard a short stay. A qualifying exit can create a visit without DWELL or update the same estimated row with elapsed whole minutes. |
| No exit | Keep a confirmed minimum estimate. An unconfirmed session alone earns no visit. Stale sessions expire after six hours. |
| Pause, re-pin or switch profile | Protect history, rotate registration identity and reject stale signals. Pause clears pending detection and retains the gym, radius, stay and selected automatic mode. |

Assign the visit to the local start date. Use Settings → Your gym → Tracking status to check permissions, last registration, last signal and retry state. Failed registrations can retry after 5, 15, 60 and 180 minutes. Reboot, package replacement, clock changes, profile changes and edits trigger relevant repairs or schedule recalculation. Android can delay events or suspend work after force-stop. Verify device behavior before claiming battery savings or reliable arrival timing.

## Plans, progress and reminders

- **Fixed and carry-forward plans.** Weeks start Monday. Fixed plans skip a missed slot. Carry-forward advances once per attended training date, even across weeks. A rest-day visit counts toward the weekly goal without advancing the split. Revisions take effect on their saved date. Same-day edits replace that revision. A rename with the same training-day pattern should preserve an existing delay.
- **Goal and streak.** Home counts distinct attended dates against the weekly goal. Its subtitle counts unvisited training dates remaining through Sunday, including today if still open. With Monday–Saturday scheduled, a goal of six and only Thursday attended by Thursday evening, show 1/6 and two training days left. The weekly widget must agree. An incomplete current week can still be completed, so count the streak back from the previous week until this week qualifies. Changing the goal recalculates past streaks.
- **Replay.** Sum every visit’s minutes. Count dates once for attendance. Month and year fractions use distinct attended training dates over all scheduled dates in the full period, including future dates. Use the earliest schedule as the calendar baseline before setup. Exclude pre-setup days, today, future dates and rest days from missed-weekday rankings. Ties are valid. Extra days are shown separately. The exported image omits exact gym names and individual visit timestamps.
- **Lifetime progress.** Hour milestones are 10, 25, 50, 100, 250, 500, 1,000 and every 500 thereafter. Gym passport groups visits by gym name, city and country.
- **Smart reminders.** Off by default. Choose a fixed time or learn the usual weekday start. Offer one prompt either 30 minutes before or 45 minutes after the prediction. Use the configured fallback when no prediction is reliable. Skip rest days, open sessions, recorded days and completed weekly goals. Arrival cancels the prompt. A previously armed and still eligible alarm can catch up within 90 minutes on the same date. Tests do not consume the day’s reminder.
- **Optional updates.** Goal progress and comeback encouragement customize the reminder text. A qualifying automatic exit can trigger one additional daily update combining a workout summary and a routine change. The change check looks for a shift of at least 90 minutes and throttles each weekday for 28 days. Quiet hours may cross midnight. Reminder offsets that cross midnight are capped at the edges of the training day. App release alerts have a separate channel.
- **Widgets.** Today shows the workout or rest status and lifetime hours toward the next milestone. This week shows goal progress and remaining days. Both share one inexact non-waking midnight refresh. If direct pinning is unavailable, use the launcher’s widget picker.

## Architecture and data flow

Tempo is a single Android application built in Android Studio. The root Gradle project packages plain HTML, CSS, JavaScript, fonts and images from `web/`. Android System WebView renders those files locally. Java runs the phone integrations and is responsible for durable Android state. No separately hosted website, Node server or AI service runs the installed app.

### How the files work together

| Task | Follow the flow |
| --- | --- |
| Open the app | `build.gradle` packages `web/`. `MainActivity.java` loads `index.html`, which starts `app.js`. The UI reads a snapshot from `Store.java` through `TempoNative`. |
| Detect a visit | In Adaptive mode, `Routine.java` predicts the window. `Adaptive.java` schedules it. `FenceReceiver.java` passes gym signals to `Store.java`, which applies `VisitRule.java` and saves the visit. |
| Refresh reminders and widgets | `Store.java` calls `Companion.java`, which uses `Training.java` to calculate reminders and populate the Today and weekly layouts. |
| Sync a profile | `Accounts.java` identifies the user. `Cloud.java` uses `AccountData.java` to merge local changes with Firestore under `firestore.rules`. |
| Install an update | `UpdateJob.java` checks GitHub. `UpdateUi.java` asks the user to proceed. `Release.java` verifies the download before Android opens the installer. |

### Editing the interface

The WebView serves packaged files at `https://appassets.androidplatform.net/`. Exact origin restrictions, file access restrictions and the CSP in `web/index.html` protect the native bridge. Do not load arbitrary remote HTML inside it. Add new JavaScript modules to the bundle list in `tools/standalone.js`.

The app uses cream backgrounds, orange athlete artwork, charcoal typography, lavender accents and rounded cards. Preserve the artwork and fonts in web/media, local vendor assets and licenses. CSS handles the responsive layout. Native FrameLayout insets protect the status bar, cutouts, keyboard and navigation. Do not add a second fixed notch offset. The visual regression example is docs/screens/thursday.png.

### Native bridge and lifecycle

`MainActivity.Bridge` exposes 15 methods. Keep their names in the release R8 mapping. All calls originate from the bundled UI.

| Area | `window.TempoNative` methods | Contract |
| --- | --- | --- |
| Data | `snapshot`, `save`, `manual`, `restore`, `exportBackup` | Read a JSON string synchronously. Save a complete config, change a row by ID, replace data after confirmation or share JSON. An empty row string deletes that ID. |
| Accounts | `account` | Send a command and JSON fields. Authentication and sync finish asynchronously. |
| Location and permissions | `locate`, `cancelLocation`, `permission` | Get or cancel a single setup fix and open the appropriate Android permission or repair flow. Background events are independent. |
| Phone actions | `feedback`, `share`, `testReminder`, `pin`, `refreshWidgets`, `updates` | Trigger haptics, share a Replay, test notifications, add or refresh widgets, or open update controls. |

The snapshot includes visits, config, account, tracking status, live visit ID, forecast, alarm state and widget counts. The UI rereads it after writes. `window.refreshTempo` handles native changes, `tempoCloud` updates only the sync label, `accountResult` reports account actions, `tempoPosition` returns a fix, `tempoPinResult` reports widget pinning and `backTempo` handles Android Back. Keep `web/training.js` and `Training.java` consistent so screens, reminders and widgets agree.

On resume, refresh the active profile, observe preferences, start the verified account listener, check alarm and fence state, and catch up on release checks. Pause stops UI observation and the cloud listener. The geofence can still deliver events without an open WebView. Warm resumes skip redundant alarm and widget work. An unchanged snapshot avoids recalculating screens.

**Browser preview.** With no bridge, `web/app.js` uses separate `localStorage` keys `tempo-personal` and `tempo-preview`. Explore demo history uses synthetic data. The preview supports manual entries, plans, reports and file exports. It cannot validate background sensing, Android permissions, live auth, notification delivery, installer behavior or launcher widgets. The browser suite mocks native actions.

## Accounts, storage and sync

Project `tempo-66f93` on Spark. Default Firestore database, region `asia-south1`. Email/password and Google providers were enabled by the owner. `google-services.json` belongs at the project root next to build.gradle and is ignored. Recover it from Firebase Project settings → General → Android app if missing. Its web OAuth client supplies `R.string.default_web_client_id`. Android OAuth must match the APK package and certificate. The debug signing SHA-1 is `27:A6:A1:9A:40:18:5D:DE:C4:83:5D:FF:57:6B:54:E2:D7:87:10:3A`. Register future release or Play signing fingerprints separately.

- `build.gradle` uses Google Services 4.4.4, Firebase BoM 34.7.0, Auth, Firestore, AndroidX Credentials 1.5.0 and Google ID 1.1.1. No service account key is needed in the app. The app does not use FCM, Crashlytics, Analytics or Cloud Storage.
- `firebase.json` targets the default database. `firestore.rules` replaced deny-all rules using the Firebase CLI on 17 December 2026. Rules allow a verified owner to get, create and update only `users/{uid}`. Owner deletion is allowed. Listing, unrelated paths and cross-account operations are denied. Only schema and data fields are allowed. The rules check the outer document structure. The clients validate the JSON inside it.
- The document has numeric `schema` equal to 1 and string `data` containing JSON with visits and config. Local byte limit 950,000. No subcollections yet. Store exact coordinates, detection enablement, radius, minimum stay, permission status, live fence state and notification delivery state locally. The cloud whitelist contains goal, plans, reminders, onboarded and profile. Visit names, cities, countries, dates, times and durations are personal data and do sync. Profile includes display name and an optional center-cropped 144 px JPEG data URL. Never derive a new device’s pin from a synced gym name.
- Android preferences `session` contain uid and guest. `tempo` is legacy guest history, `user_<uid>` holds each signed-in profile, and `signed_out` is blank after logout so prior guest tracking does not silently resume. Guests are local, without Firebase anonymous identities. Logout preserves the account cache on this phone for later offline use. Account deletion requires recent login, typing DELETE and online access. Cloud deletion precedes Firebase Auth deletion. These are separate operations. Do not promise atomic deletion across services or remote wiping of offline devices.
- Local visits have stable id, name, city, country, day, time, mins, auto and optionally estimated. Plans include from, seven Monday-first slots with empty strings for rest, carry, offset and optional legacy exercise lists. Preserve IDs during import. On guest copy, existing account rows with matching IDs and existing account config keys win. Guest preferences are retained. The imported marker prevents repeating the one-time copy.
- `Cloud.start` watches the current user's document while foregrounded. Shared config, manual edits, restore and geofence writes request sync. Transactions merge current local data against the last acknowledged base and the latest server record. A new device cannot delete server rows through an empty local snapshot. Independent visits combine by ID. A local deletion only removes a matching unchanged server row. Changes to an existing visit replace the row. Config conflicts resolve one top-level key at a time. A missing previously synced document pauses reconciliation. Do not replace this with an unconditional set of the phone's entire history.
- Local recording works offline after setup. A failed transaction leaves changes local. Reopen the app or use Sync now after reconnection. There is no durable background work queue guaranteeing upload while Android has killed the app. First-time account restore requires connectivity. The current single-document approach is for the small beta. Plan a versioned migration to per-visit documents before large histories approach the byte limit. Do not change rules and schema independently.

### Data formats and privacy boundaries

| Record | How to interpret it |
| --- | --- |
| Local visit | `day` is the local start date as `YYYY-MM-DD`, `time` is `HH:mm`, `mins` is duration, `auto` identifies automatic detection and `estimated` marks a provisional minimum. Use the stable ID for edits, deletes, restore and sync. |
| Local detection | `lat`, `lng`, `radius`, `minutes`, `enabled`, `adaptiveTracking` and `learnAllDay` belong to the device. `trackNow` and `stopNow` are transient save commands. `outside`, `boundary`, `completedDay` and `trackUntil` store runtime state per profile. |
| Synced reminder preferences | `on`, `prompt`, `adaptive`, `time`, `late`, `weekly`, `comeback`, `summary`, `changes`, `quiet`, `quietFrom` and `quietTo` travel with the account. Actual delivery times, permissions and alarm state stay local. |
| Firestore schema 1 | `users/{uid}` contains `schema` and `data`. The string inside `data` decodes to `visits` and the shared subset of `config`. `base` is the last acknowledged record. `cloudDirty` indicates pending shared edits. A missing baseline triggers reconciliation. |
| JSON backup version 4 | Includes `app`, `version`, `exportedAt`, `config` and `visits`. Can contain the exact pin. `parseBackup` sanitizes fields, skips invalid rows and assigns fresh IDs to missing or repeated IDs. Restoring replaces the active profile’s local visits and configuration and can sync those changes. |
| External requests | Leaflet fetches OpenStreetMap tiles for the viewed map area. Firebase handles account actions and approved sync fields. GitHub receives normal release lookup and download requests without attendance or account payloads. Sharing a backup explicitly sends its contents to the chosen destination. |

Shared changes are grouped over 250 ms. A clean matching snapshot skips a transaction. Manual sync forces reconciliation. Keep cloud format version 1 separate from backup version 4 and Android versionCode 11. No backend migration was required for v1.2.

## Upgrades and recovery

**An app upgrade does not require a new account.** From the published v1.1 use Settings → Check for updates → Check now. Users without this panel must install the v1.2 APK manually over the current app and open it. If they already use the same signed-in identity, keep it. Guest-to-account transfer is optional.

1. Before updating, open Settings → Backup & restore → Export JSON backup. Save the file privately and confirm it is readable. The export includes the exact pin. Note the number of visits and a few dates. No external backup of the user's actual phone was made by the developer.
2. Install the new APK over the installed version. Keep the same account or guest profile. Guest users upgrading from v0.5 open in guest mode automatically. Check Calendar. Their old Android preferences are still named `tempo`.
3. Only when moving from guest to a cloud account, in Settings choose Sign in or create account. **Turn on Copy my guest history before choosing Google or email.** It is opt-in to avoid uploading private history to the wrong identity. If missed, open the signed-in account in Settings and choose Copy guest visits. This is a one-time import per account on this phone. It does not continuously mirror guest activity.
4. Email registrations get a verification link. Verify, return and tap I verified my email or Sync now. Google accounts normally have verified email. Check that the account reports Synced. Compare calendar dates and total visits, not just days. Several visits on one date count as one attended day.
5. Keep the JSON backup until a separate device restores the verified data. If history appears empty, stop editing, check which account is active and whether the guest copy was imported. Sign out and choose Continue as guest to inspect the original. Never reset or restore over a populated account as a first troubleshooting step. Restore replaces local history and can propagate changes to the cloud.
6. A second phone must configure its own pin and Android permissions. A guest copy on that device is independent. Only one phone should log the same workout automatically during testing. Distinct visit IDs can represent the same physical session and add duplicate minutes.

### If something goes wrong

| Symptom | First checks |
| --- | --- |
| History looks empty | Verify guest vs account, email verification, first restore and copy status. Preserve the local cache and private export. Never uninstall, clear storage or blindly restore over a populated profile. |
| Missing or short visit | Check mode, forecast, rest day, active profile, permission, location service, minimum stay and last signal. An estimate means EXIT may be missing. Correct the visit in Calendar. |
| Reminder missing | Check the notification permission and channel, master and prompt switches, quiet hours, fallback, open visit, goal, rest day and recent reminder log. A workout summary needs a qualifying exit. |
| Sync stays pending | Check connection, active verified UID, record size and whether the document disappeared after an earlier sync. Preserve unsent edits. Try Sync now. |
| Update not offered | Confirm the installed build includes Check for updates. Check connectivity, snooze, alert permissions, GitHub latest tag and asset name. Use Settings → Check for updates → Check now. |
| Android refuses the APK | Compare package ID, versionCode and signing certificate against the installed release. Check permission to install from this source. Do not bypass verification or regenerate a key. |

## Build, test and release

### Environment

- On the original Windows machine use `$HOME\OneDrive\Desktop\files\project\Gym_tracker`. Git remote `origin` targets https://github.com/Hemanthraj09/Tempo.git on branch main. Run `git status --short --branch` and `git log -1` before continuing. Generated APK, HTML, docs/screens, signing keys and google-services.json are excluded from Git. Regenerate outputs on a clean checkout.
- Android package and namespace `app.tempo.gym`. Root project `Tempo`. There is no nested app module. Minimum SDK 26, compile and target SDK 36, Java source 17, JDK 21, Gradle wrapper 9.3.1, Android Gradle plugin 9.1.1. Use Android SDK Build Tools 36.0.0 for the APK checks.

Run from the workspace root. This machine has JDK 21 and SDK 36 in the paths below. On another machine install equivalents and point the environment at them. Use Node 24 and installed Chrome for web checks. Run `npm.cmd ci` once on a clean checkout for the web tools. Gradle may need network access on its first run.

```powershell
$env:JAVA_HOME="$HOME\AppData\Local\Android\jdk-21.0.12.1+1"
$env:ANDROID_HOME="$HOME\AppData\Local\Android\Sdk"
$env:Path="$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat --console=plain -PtempoBetaSigning=true assembleRelease testDebugUnitTest lintRelease
npm.cmd test
node tools/standalone.js
node tests/standalone.js
npm.cmd run test:ui
npx.cmd --yes firebase-tools@14.27.0 emulators:exec --only firestore --project demo-tempo "node tests/firestore.mjs"
```

The browser suite regenerates docs/screens using a fixed test calendar and mock native bridge. `npm.cmd start` serves the web assets for interactive checks. The emulator command must use a demo project and local emulator host. The access test refuses nonlocal hosts. Deploying rules is separate from building an APK. Only deploy intentional reviewed rule changes to the correct real project. For historical reference, the previous deployment command was `npx.cmd --yes firebase-tools@14.27.0 deploy --only firestore:rules --project tempo-66f93 --non-interactive`.

### Published releases and signing

The v0.5 guest store survived the v0.6 introduction of accounts. v0.7 removed the exercise editor and improved navigation, detection controls and battery use. v1.0 packaged those changes without changing the attendance format. v1.1 added routine learning, adaptive tracking, reminder controls and verified GitHub updates. The updater added `ACCESS_NETWORK_STATE` and `REQUEST_INSTALL_PACKAGES` to the manifest.

| Release | Role | SHA-256 of the APK |
| --- | --- | --- |
| v0.7, code 8 | Original local signing reference in `dist/Tempo-debug.apk` | Verify the certificate with `apksigner`. |
| [v1.0, code 9](https://github.com/Hemanthraj09/Tempo/releases/tag/v1.0) | First GitHub release. `dist/Tempo-v1.0.apk` is 2,398,650 bytes. | `5E8908BF9CDA124C0B4A95F6A57B7D7871F8474851731781D776DC2EB8143A99` |
| [v1.1, code 10](https://github.com/Hemanthraj09/Tempo/releases/download/v1.1/Tempo-v1.1.apk) | Published smart tracking and updater build. `dist/Tempo-v1.1.apk` is 2,417,810 bytes. | `AEB5A4A1F43B07AA04A904AABB3B11585C0F4BC53C4A9B6E830727C39EDA1C8D` |
| [v1.2, code 11](https://github.com/Hemanthraj09/Tempo/releases/download/v1.2/Tempo-v1.2.apk) | UI, launch and pinned gym checks. `dist/Tempo-v1.2.apk` is 2,420,330 bytes. | `FB77A3508B10F4DEB257FDF2468A4B8D3D548AFA3DBDD638760DBA95EE888090` |

The owner chose direct GitHub APK distribution. The release variant is non-debuggable with R8 and resource shrinking. `-PtempoBetaSigning=true` selects the original machine’s established debug signing identity for these beta upgrades. Without it the release variant is unsigned. A fresh machine can create an incompatible debug key. Protect the original private key. The file hash above identifies one APK. Only the signer comparison checks signing continuity.

When preparing a future update, obtain the published v1.2 APK as the reference if it is absent. Run these read-only checks from the project root after building. Never overwrite the reference.

```powershell
$apk = "build/outputs/apk/release/Tempo-release.apk"
$signer = "$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat"
$old = & $signer verify --print-certs dist/Tempo-v1.2.apk | Select-String "certificate SHA-256 digest"
if ($LASTEXITCODE -ne 0 -or !$old) { throw "Reference APK verification failed" }
$new = & $signer verify --print-certs $apk | Select-String "certificate SHA-256 digest"
if ($LASTEXITCODE -ne 0 -or !$new -or $old.Line -ne $new.Line) { throw "Signing certificate mismatch" }
& "$env:ANDROID_HOME\build-tools\36.0.0\aapt.exe" dump badging $apk | Select-Object -First 3
Get-FileHash -LiteralPath $apk -Algorithm SHA256
```

### How the updater works

1. `UpdateJob` schedules a persisted network-required job about once a day. Opening Tempo checks for overdue work. Automatic checks cache success for 24 hours and wait at least an hour after a failed attempt. Manual checks bypass the cache. The device-wide `updates` preferences hold metadata, Wi-Fi choice, notification marker and per-tag snooze.
2. The app reads `https://api.github.com/repos/Hemanthraj09/Tempo/releases/latest` without credentials. A newer stable version can trigger an in-app prompt or a notification if allowed. Remind me later defers that version for 24 hours. Background timing is controlled by Android.
3. Only the user starts the APK download. Wi-Fi-only mode applies to the APK. Android may ask the user to allow installs from Tempo. `Release.java` restricts HTTPS redirects, checks size and SHA-256, and verifies package, version and signer. `UpdateUi.java` uses FileProvider to open the system installer for confirmation. No silent install, push service or automatic app replacement is involved.

### Checklist for the next authorized release

1. Increment both `versionName` and `versionCode` in `build.gradle`. Keep `app.tempo.gym`, update the `TempoGym/1.2` user agent in `MainActivity.java` and update docs, tests and handoff.
2. Run the checks above. Verify the release is non-debuggable, the package is unchanged, versionCode increased, all bridge methods survive R8 and the signer matches the published APK. Keep previous builds. Copy the new APK to a distinct `dist/Tempo-vX.Y.apk` path.
3. Publish the reviewed source and matching Git tag. Attach the APK separately to a GitHub draft. The updater requires a stable tag `vX.Y` or `vX.Y.Z` matching the embedded versionName, an asset named `Tempo-<tag>.apk`, a GitHub SHA-256 digest and a size no larger than 64 MiB. Mark it latest after the upload is verified. A source-only tag is insufficient.
4. Verify the public latest-release response and anonymously downloaded APK against the local hash. Record the release link, size, checksum and actual test evidence here. A future Play release needs a separate signing, data-transfer and distribution plan. Review the direct installer and `REQUEST_INSTALL_PACKAGES` permission before any Play submission.

## Verification and next steps

**v1.2 release checks.** Ran the release build with the existing beta identity and offline Gradle cache. Lint reported 0 errors and 11 warnings, including vector sizing and compatibility hints. All 48 Android tests (17 AndroidFlowTest plus the 31 routine, training, visit and update checks), 26 Node tests, standalone export and the checked-in desktop/mobile Chrome suite passed. Verified the non-debuggable APK, package, increased version, matching v1.1 signing certificate, updater permissions, all 15 bridge names in the R8 mapping and the changed web assets against their packaged bytes. Kept v1.1 intact. No data migration, Firestore changes or rules deployment.

**Publication verified on 29 December 2026.** Pushed main and tag `v1.2` together at `ee08e3e`. Verified the uploaded draft asset before publishing as latest. The public feed returned stable `v1.2`, the expected APK URL, uploaded state, size and SHA-256. An anonymous download using the updater user agent returned HTTP 200 after one redirect and matched the signed local file byte count and hash above. This verification note follows the tagged commit and changes documentation only. The physical Android upgrade remains to be tested.

**Evidence from v1.1 at `e9afe48`.** Release assemble and lint passed with 0 errors and 15 warnings. The 47 Android tests passed across AndroidFlowTest (16), RoutineTest (8), TrainingTest (10), VisitRuleTest (8) and UpdateTest (5). All 26 Node tests, standalone HTML and desktop/mobile Chrome checks passed. The mapping preserved 15 JavaScript interface method names. Package, certificate match to v1.0, non-debuggable status and updater permissions were checked. The published GitHub tag and main branch matched at release time. An anonymous download matched the local APK and the public latest feed reported v1.1.

**Limits of that evidence.** Robolectric simulates Android. Browser tests mock the native bridge and use synthetic data. The nine Firestore emulator checks and owner-only rules deployment date to v0.6. v1.1 made no rules changes. No physical upgrade, live account verification, cross-device restore, locked-screen gym visit, phone battery measurement, notification timing or real installer flow has been confirmed.

### Animated launch logo · v1.2

- `MainActivity.java` requests the animation for a newly created activity without saved state when Android animators are enabled. A matching orange vector in `res/drawable/launch_mark.xml` covers the WebView until its first visible page commit. `res/values/styles.xml` defines the base theme and `res/values-v31/styles.xml` matches the Android 12+ starting window to the mark and cream background. The launcher icon is unchanged.
- The first local page load uses `index.html#launch`. The fragment stays local. `web/app.js` renders the usual account gate, setup or Home, then calls `launchLogo` from `web/motion.js`. It removes the fragment with replaceState so account reloads skip the intro. Resumes do not reload the page. No extra activity, bridge method, network request, stored flag or setting. No visit, account, persistence, package, signing or version changes.
- `web/index.html` and `web/app.css` replace the loading skeleton with three SVG paths based on `web/media/mark.svg` and the existing DM Sans wordmark. The beats, slide, reveal and fade take 960 ms total. The overlay leaves on animation end, when the document is hidden or after a 1.2 s fallback. Reduced motion skips the animation. The browser preview simulates a launch on full document loads. Use `npm.cmd start` with existing dependencies to preview.
- Verified the launch sequence in local Chrome, including simulated fresh/repeated launches, sign-in gate, tab changes, fragment removal, account reload, visibility interruption, restored state and reduced motion. Captured a 360 × 800 synthetic preview in ignored `docs/screens/launch/Tempo-launch.gif`. The release browser suite now checks the launch flag and reload.
- Next verify on physical devices. Fully close and relaunch, then background and resume. Check logo alignment at the OS-to-WebView transition on Android 12+ and older Android, rotation, motion disabled and update prompts. Browser captures cover the web animation only.

### UX changes after the audit · v1.2

- `web/app.js` uses the existing weekly `stats().avg` for Home’s **Avg Gym time**. It rounds to whole minutes, counts multiple visits individually and shows 0m when empty. Calendar’s **Total Gym time** sums the selected month. Calendar alone renders the full weekly plan. Settings and the compact Home workout retain editing. Progress ends with milestones and Gym passport after Replay.
- `web/features.js` removes the Comeback tracker dialog, Progress row and Home welcome-back banner. The existing reminder preference for comeback encouragement is independent and unchanged. `web/training.js` still returns its existing journey data. `web/app.css` removes the banner style and fits both time labels at 320 px. Updated the usage notes in `README.md`.
- `Store.java` and `FenceReceiver.java` require a valid coordinate pair for status and forecast. Ordinary settings saves without a valid pair preserve a previously pinned gym and its local detection preferences in the same profile. Explicit restore/reset still replaces data. `web/app.js` normalizes numeric coordinate strings, uses one pin check across both screens and treats an inconsistent setup status with a saved pin as pending or paused. After saving, it compares the submitted gym fields to the refreshed config. An exception or mismatch keeps the draft visible with a warning. No automatic retry or invented pin.
- No change to visit logic, saved formats, sync, rules, bridge methods, package or signing. The audit below describes the original build. The owner chose to keep the weekly plan on Calendar and remove the comeback UI.
- `AndroidFlowTest.java` now covers stale settings, invalid coordinates and reset. `tests/browser.js` verifies the time metrics, Calendar-only plan card, removed tracker, failed readback and retry. Chrome checks at 320/360/390/1024 px covered the average, month total, duplicate sessions, empty data, weekly plan placement and tracker removal. Mocked Android checks covered stale replies, retry, pause, permissions and missing/valid pins. Screenshots are in ignored `docs/screens/minimal/`.
- **Next checks.** Recheck on a physical phone after saving, returning from permissions and reopening the same profile. No physical cause was confirmed. Use the checks below if setup recurs.

### Original v1.1 UX audit and next steps

- Read [docs/ux-audit.md](docs/ux-audit.md) for the 360 × 800 control inventory, nine task paths, evidence and five ranked simplifications. Proposals only. This documentation pass changed no app behavior, architecture, data formats, rules, tests, build files, package or signing. No new release artifacts, publication or deployment.
- **First investigate gym setup on Android.** The reported symptom is “Choose a gym location” and “Set up gym” immediately after submitting the gym form, with Home still asking for a pin. On a disposable profile compare coordinate presence and types at `web/app.js` gymForm submission, `MainActivity.Bridge.save`, `Store.save`, the refreshed snapshot and a cold start. Check `FenceReceiver.status` and profile continuity. Do not log coordinates or user data. Missing latitude yields setup before permission checks. No device cause is established.
- A deliberately unchanged simulated snapshot reopened the form with detection enabled and displayed “Gym saved” with detection disabled. Check feedback against the refreshed pin before considering the UI proposals. Preserve existing history and disabled or Adaptive preferences. Do not clear storage or reinstall as a diagnostic.
- Existing dependencies sufficed. Ran `npm.cmd start` and local Chrome via Playwright Core against `tools/preview.js` with demo data and synthetic Android snapshots. Checked manual corrections, reloads, reminders, radius, JSON and Replay exports, dialogs and menus. Local screenshots are in ignored `docs/screens/ux-360/`. Map tiles were unavailable. Reviewed native paths in source only. No live accounts, phone checks, automated project suites or Android builds in this pass.

### Next acceptance pass

1. Back up privately, then verify v1.1 → v1.2 in place. Compare IDs, days, minutes, plan, profile and gym settings before and after restart. Confirm the Check for updates row. Test the full installer path, denial, Wi-Fi restrictions, snooze and interrupted download.
2. Use disposable profiles to test Google cancellation and success, email verification and reset, guest import, sign-out, account switching and a second phone. Add independent visits offline, reconnect and verify each appears once. Check widget and alert isolation. Test deletion only with approval on a disposable account.
3. Compare All day and Adaptive under similar conditions with the phone locked. Test a short pass, normal stay, late arrival, second visit, lost exit, rest day, clock change, reboot and revoked permissions. Check pre- or post-start prompts, quiet hours, summaries, widget deletion and midnight rollover. Record delays and battery use without personal data.
4. Recheck tab scroll retention, calendar history, weekly forecast, plan changes, correction, Replay export and sharing. Use `docs/screens/thursday.png`, `smart-tracking.png` and `reminder-controls.png` as synthetic references.
5. Before wider distribution review signing, privacy disclosures, retention and deletion, background location review, App Check, large histories and durable sync retry. These are open decisions.

### Product direction and iPhone discussion

Android remains the priority. Keep today’s workout, visit status and weekly progress easy to find. Ask what user problem a new feature addresses and consider improving an existing screen first. Keep the current interaction style, compact two-line Home labels and full weekly plan labels.

One beta user has an iPhone. The recommended future approach was a separate Swift and WKWebView target sharing `web/`, with an asynchronous platform adapter around the current synchronous bridge. It would need native iOS persistence, Core Location entry and exit handling, Firebase integration with the same schema, notification and widget equivalents, Mac/Xcode access, Apple signing and real-device testing. Validate locked-screen attendance and the lack of an Android-style DWELL event first. A hosted web app could support manual logging. The iPhone work is paused. No iOS target, hosted PWA or TestFlight release exists.

## Project work breakdown

### Tracked files

The tree covers the 87 files returned by `git ls-files` at `e9afe48` (v1.1) plus the subsequent UX audit and two launch resources. Each branch starts at the project root. Single-child folders share a line, so `src/main/java/app/tempo/gym/` is the full path to the Android classes. There is no separate `app/` Gradle module.

```text
Gym_tracker/
├── AGENTS.md           — Sets the handoff, data preservation and signing rules for contributors.
├── README.md           — Explains installation, features, development and phone checks.
├── handoff_tempo.md    — Records project structure, decisions, release evidence and open work.
├── .gitattributes      — Sets line endings for scripts and marks binary assets.
├── .gitignore          — Excludes build outputs, local settings, keys and private backups.
├── settings.gradle     — Names the root project Tempo and selects plugin and dependency repositories.
├── build.gradle        — Builds the Android app, bundles web/ and configures release signing.
├── gradle.properties   — Sets AndroidX, JVM memory, text encoding and Gradle worker limits.
├── gradlew             — Runs the pinned Gradle version on Unix-like systems.
├── gradlew.bat         — Runs the pinned Gradle version on Windows.
├── proguard-rules.pro  — Keeps the JavaScript bridge methods accessible after R8 optimization.
├── package.json        — Defines Node preview and test commands and development dependencies.
├── package-lock.json   — Pins the dependency versions that npm ci installs.
├── firebase.json       — Points the Firebase CLI at the default database and its rules file.
├── firestore.rules     — Restricts access by user and validates the cloud document format.
├── gradle/wrapper/
│   ├── gradle-wrapper.jar         — Downloads and starts the Gradle distribution selected by the wrapper.
│   └── gradle-wrapper.properties  — Pins Gradle 9.3.1 and configures download and cache locations.
├── src/
│   ├── main/
│   │   ├── AndroidManifest.xml  — Declares permissions, the launcher, receivers, update job and file provider.
│   │   ├── java/app/tempo/gym/
│   │   │   ├── MainActivity.java   — Hosts the WebView and bridges permissions, files, sharing and device actions.
│   │   │   ├── Store.java          — Saves local profiles and visits, restores backups and builds UI snapshots.
│   │   │   ├── FenceReceiver.java  — Registers the gym geofence, retries failures and receives location events.
│   │   │   ├── VisitRule.java      — Decides when entry, dwell and exit qualify a visit or expire a session.
│   │   │   ├── Routine.java        — Predicts weekday arrival times and calculates tracking windows.
│   │   │   ├── Adaptive.java       — Schedules the next tracking boundary and applies Track now overrides.
│   │   │   ├── Training.java       — Calculates workouts, weekly progress, milestones and reminder timing.
│   │   │   ├── Companion.java      — Schedules alarms, sends workout notifications and refreshes both widgets.
│   │   │   ├── TodayWidget.java    — Asks Companion to refresh when the Today widget changes.
│   │   │   ├── WeekWidget.java     — Asks Companion to refresh when the weekly widget changes.
│   │   │   ├── Accounts.java       — Handles Google and email sign-in, verification, switching and deletion.
│   │   │   ├── AccountData.java    — Isolates profiles, copies guest visits and merges local and cloud edits.
│   │   │   ├── Cloud.java          — Watches the verified user’s Firestore document and syncs it transactionally.
│   │   │   ├── UpdateJob.java      — Schedules daily GitHub checks and posts alerts about new releases.
│   │   │   ├── Release.java        — Reads release metadata and verifies the APK checksum, version and signer.
│   │   │   └── UpdateUi.java       — Shows update choices, download progress and the Android install prompt.
│   │   └── res/
│   │       ├── drawable/
│   │       │   ├── launch_mark.xml   — Matches the system splash and first frame of the Tempo bars.
│   │       │   ├── notification.xml  — Defines the small icon for training and update notifications.
│   │       │   ├── tempo.xml         — Defines the Android app icon.
│   │       │   ├── today_panel.xml   — Draws the rounded lavender background for the Today widget.
│   │       │   └── week_panel.xml    — Draws the rounded charcoal background for the weekly widget.
│   │       ├── layout/
│   │       │   ├── tempo_widget.xml  — Lays out the heading, value, progress bar and detail shared by both widgets.
│   │       │   ├── today_widget.xml  — Places the shared widget content on the Today panel.
│   │       │   └── week_widget.xml   — Places the shared widget content on the weekly panel.
│   │       ├── values/
│   │       │   ├── strings.xml  — Provides the Wi-Fi-only download setting label.
│   │       │   ├── styles.xml   — Sets the Android theme, window background and accent color.
│   │       │   └── widgets.xml  — Provides the shared widget title and default launch text.
│   │       ├── values-v31/
│   │       │   └── styles.xml   — Sets the Android 12+ splash icon and background.
│   │       └── xml/
│   │           ├── extraction.xml    — Excludes shared preferences from cloud backup and device transfer.
│   │           ├── replays.xml       — Limits FileProvider sharing to cached Replay images and update APKs.
│   │           ├── today_widget.xml  — Sets the Today widget’s initial layout, size and resizing rules.
│   │           └── widget.xml        — Sets the weekly widget’s initial layout, size and resizing rules.
│   └── test/java/app/tempo/gym/
│       ├── AndroidFlowTest.java  — Simulates profile changes, sync, geofences, notifications and widgets.
│       ├── RoutineTest.java      — Tests prediction, shift changes, overnight windows and daylight saving.
│       ├── TrainingTest.java     — Tests workout order, goal progress, reminder eligibility and timing.
│       ├── UpdateTest.java       — Tests release filtering, downloads, signing checks, scheduling and snooze.
│       └── VisitRuleTest.java    — Tests visit qualification, missing signals and session expiry.
├── web/
│   ├── index.html   — Defines the page shell, content security policy and JavaScript entry point.
│   ├── app.js       — Routes screens and handles visits, gym setup, tracking, backups and Replay.
│   ├── app.css      — Styles responsive screens, dialogs, navigation and transitions.
│   ├── accounts.js  — Renders sign-in, guest import, profile, sync and account deletion controls.
│   ├── core.js      — Calculates attendance and streaks, creates demo data and parses backups.
│   ├── training.js  — Builds schedules, charts, milestone history and attendance reports.
│   ├── features.js  — Renders plan, passport, reminder, widget and update controls.
│   ├── welcome.js   — Guides first-time users through training days and split selection.
│   ├── builder.js   — Builds and edits the weekly workout and rest-day form.
│   ├── splits.js    — Defines the 23 templates, custom option, search and day assignment.
│   ├── icons.js     — Supplies SVG icons, the Tempo logo and Replay ring graphics.
│   ├── motion.js    — Handles the launch logo, haptics, tilt, contextual menus and screen transitions.
│   ├── postcard.js  — Draws a shareable Replay image without gym names or visit timestamps.
│   ├── media/
│   │   ├── barlow.woff2  — Provides Barlow Condensed for display text and Replay graphics.
│   │   ├── dm.woff2      — Provides the variable DM Sans font for interface text.
│   │   ├── mark.svg      — Supplies the Tempo brand mark and browser tab icon.
│   │   └── tempo.webp    — Provides the orange athlete artwork for the dashboard and Replay.
│   └── vendor/
│       ├── barlow-license.txt   — Contains the license for Barlow Condensed.
│       ├── dm-license.txt       — Contains the license for DM Sans.
│       ├── leaflet-license.txt  — Contains the license for the bundled Leaflet map library.
│       ├── leaflet.css          — Styles the Leaflet map, layers and controls.
│       └── leaflet.js           — Powers the interactive map used to pin a gym.
├── tests/
│   ├── browser.js        — Exercises desktop and mobile UI flows in Chrome with a mock Android bridge.
│   ├── core.test.js      — Checks date math, visit totals, streaks and backup validation.
│   ├── firestore.mjs     — Checks access rules against a local Firestore emulator.
│   ├── splits.test.js    — Checks template selection, rest days and scheduled attendance reports.
│   ├── training.test.js  — Tests plan revisions, carry-forward, milestones and chart totals.
│   └── standalone.js     — Opens the bundled HTML in Chrome and tests persistence and Replay export.
├── tools/
│   ├── preview.js     — Serves web/ on localhost for interactive development.
│   └── standalone.js  — Bundles scripts, styles, fonts and artwork into dist/Tempo.html.
└── docs/
    ├── artwork.md         — Records the source prompt and asset details for the athlete poster.
    ├── power.md           — Explains background work and how to measure battery impact.
    ├── smart-tracking.md  — Documents prediction rules, edge cases and on-device checks.
    ├── splits.md          — Explains the workout templates, selection rules and research sources.
    └── ux-audit.md        — Inventories controls, walks through nine tasks and ranks simplifications.
```

### Local files and generated outputs

These paths are outside version control. The tree groups caches, dependencies, screenshots and build products by folder. Keep signing keys and personal backups out of the repository.

```text
Gym_tracker/
├── google-services.json  — Supplies the Android Firebase configuration for local builds.
├── firestore-debug.log   — Captures local Firestore emulator diagnostics.
├── .git/                 — Stores local Git history, branches and repository settings.
├── .gradle/              — Caches Gradle project state between builds.
├── node_modules/         — Holds the development packages installed by npm ci.
├── build/                — Holds generated Android files and build intermediates.
│   ├── outputs/apk/      — Contains the APKs produced by Gradle.
│   ├── outputs/mapping/  — Contains R8 mappings used to check bridge names.
│   ├── reports/          — Contains human-readable test and lint reports.
│   └── test-results/     — Contains machine-readable unit test results.
├── docs/screens/         — Holds browser test screenshots and Replay samples.
│   ├── ux-360/           — Holds local 360 × 800 preview and simulated WebView evidence for the UX audit.
│   ├── minimal/          — Holds post-audit layout and pin feedback screenshots.
│   └── launch/           — Holds the local animated logo preview and launch checks.
└── dist/
    ├── Tempo-debug.apk   — Preserves the original v0.7 signing reference on this machine.
    ├── Tempo-v1.0.apk    — Provides the previous release for upgrade comparisons.
    ├── Tempo-v1.1.apk    — Contains the signed release with smart tracking and updates.
    ├── Tempo-v1.2.apk    — Contains the signed UI and gym save update.
    └── Tempo.html        — Opens the standalone browser preview with local or demo data.
```
