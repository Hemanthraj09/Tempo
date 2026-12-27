# Tempo | Project handoff for a new session

Last updated 27 December 2026. Android GitHub beta v1.1, versionCode 10. This document is designed to be pasted into a new AI chat. A new chat still needs the actual project files to build or edit the app. The Markdown is a map of the working tree, not a source archive.

## Read this first

You are continuing Tempo, an Android gym attendance tracker for a small beta of about five people. The owner wants users to pin their gym once, train with their phone in their pocket and get useful recaps without having to check in. The priorities are accurate attendance, preserving real history, low battery use, smooth interactions and clean mobile design. Keep guest use and offline attendance available. Do not rewrite in Flutter. The current app uses Java and a local WebView.

The owner explicitly asked for this file to be updated with every project update. AGENTS.md repeats that instruction. Change this handoff alongside code, rules, configuration, tests or releases. Keep the current version, migration behavior, verification results and outstanding work accurate. Never paste private keys, Firebase login tokens, passwords, user attendance, emails or gym coordinates here.

**Where to pick up** — The owner requested Android Smart Tracking and reminders before any iPhone work. No iOS code or distribution was requested. The local beta is signed and non-debuggable. Start with the [1.1 field guide](docs/smart-tracking.md), especially a backed-up, in-place upgrade from 1.0. No physical phone or live user sign-in was used. Do not claim battery savings, field accuracy, account login, phone backup or cross-device restore without checking on devices.

## 1.1 GitHub release and updater

- [Release v1.1](https://github.com/Hemanthraj09/Tempo/releases/tag/v1.1) and [Tempo-v1.1.apk](https://github.com/Hemanthraj09/Tempo/releases/download/v1.1/Tempo-v1.1.apk). Final `dist/Tempo-v1.1.apk` is 2,417,810 bytes, SHA-256 `AEB5A4A1F43B07AA04A904AABB3B11585C0F4BC53C4A9B6E830727C39EDA1C8D`. Preserved `dist/Tempo-v1.0.apk`, original ID `app.tempo.gym` and signing certificate. This replaces the earlier local v1.1 artifact. Users on v1.0 or the earlier local v1.1 without the updater must install this file manually over the app and open it once. No silent install or push to existing devices. No new libraries, Firestore deployment or migration. Updated build.gradle and MainActivity's user agent. For the next release increment both versionName and versionCode, use the same signing key and compare against the published v1.1 APK.
- MainActivity and web/features.js expose Settings → Check for updates via TempoNative.updates(). UpdateJob.java schedules a persisted network-required daily Android job. Opening the app catches up. Device preferences named updates hold last attempt, last successful metadata, Wi-Fi option, notification marker and per-tag snooze. Manual checks bypass the cache. Automatic alerts need notification access and use a separate low-importance channel. UpdateUi.java handles release notes, 24-hour deferral, download progress, cancellation, retry and install confirmation. The manifest adds ACCESS_NETWORK_STATE and REQUEST_INSTALL_PACKAGES for direct APK distribution. FileProvider adds a cache-only updates directory in res/xml/replays.xml. Review distribution policy and replace the direct updater before Play publication.
- Release.java fetches the public GitHub releases/latest REST endpoint for Hemanthraj09/Tempo. Use a stable, latest release tagged vX.Y or vX.Y.Z with its asset named Tempo-vX.Y.apk or Tempo-vX.Y.Z.apk. Publish from a draft after uploading. The tag must match the APK versionName with a v prefix. The APK needs a higher versionCode, identical package and signer, GitHub sha256 digest, and size up to 64 MiB. No auth tokens are embedded. Only metadata is fetched automatically. Updates are user initiated. Android may require enabling installs from this source. There is no Play or Firebase distribution integration.
- Test the next update end to end on a real phone. Check a current version, a newer signed APK, denied install access, offline retry, Wi-Fi restriction, notification tap, snooze, returning from Android settings and preservation of profile and history. Tests simulate metadata, scheduling, older Android signer comparisons and malformed downloads. No physical installer or live background job was exercised.
- The 1.1 behavior here supersedes older descriptions of tracking and reminders below. Settings → Your gym → Smart tracking appears for a pinned gym. All day remains the default. Manual disables the existing enabled flag. Adaptive adds device-local config flags adaptiveTracking and learnAllDay. The latter is offered checked when choosing the new mode and can be turned off for strict windows. The prior pause switch retains mode, radius and pin. A seven-day forecast shows estimated windows, routine consistency and the current weekday's average duration. Between windows Home offers Track now. Extra tracking lasts up to three hours, or until qualifying exit. End extra tracking returns to the schedule and preserves an open visit.
- Java paths below remain relative to src/main/java/app/tempo/gym/. Routine.java is a pure Java predictor and window calculator. Training.java records the first start per day with estimated lengths excluded from averages. See docs/smart-tracking.md for the 12-week lookback, eight-date limit, three-sample minimum, sustained change and variability checks, widening, rest days and overnight behavior. Average lengths and arrival forecasts are calculated from local history, including manual edits and synced visits. Predictions are per profile and weekday across gyms. Travel or irregular changes can reduce accuracy.
- Adaptive.java schedules one inexact RTC_WAKEUP window boundary via the existing FenceReceiver. Pending visits protect up to six hours from arrival. A qualifying exit ends that day's adaptive monitoring, so use Track now for a second visit. The local profile stores outside, boundary, completedDay and trackUntil. Version rotation rejects stale events. Registration, retries, boot, app update and added clock/time-zone broadcasts consult the current plan. Store.java recalculates on edits, plan, restore and events. Cloud.java refreshes on merged data. Accounts.java clears temporary overrides on profile activation. No new bridge methods. Store.snapshot includes routine and save consumes transient trackNow/stopNow commands.
- Companion.java and Training.java support one eligible reminder per day, either before or late, plus an opt-in exit summary and/or routine change in one extra notification per day. An entry cancels the reminder. Quiet hours can cross midnight. Updated preferences under the existing shared reminders key are prompt, late, weekly, comeback, summary, changes, quiet, quietFrom and quietTo. Goal and comeback preferences affect reminder text. Routine changes compare predictions around a recent three-week shift and throttle by weekday. No new delivery state syncs. web/app.js, web/features.js and web/app.css provide controls. web/core.js validates backup options, retaining backup version 4. Exact pins remain private except manual exports.
- Checks passed using JDK 21, SDK 36, Node 24 and local Chrome. Release assemble and lint passed (0 errors, 15 warnings). 47 JVM/Robolectric tests passed (16 AndroidFlowTest, 8 RoutineTest, 10 TrainingTest, 8 VisitRuleTest, 5 UpdateTest). 26 Node tests passed. Regenerated dist/Tempo.html and ran standalone and mobile/desktop browser checks. Browser tests mock Android. See generated docs/screens/smart-tracking.png and reminder-controls.png. Verified the release with apksigner against v1.0, aapt package/version, new permissions and non-debuggable status, and 15 preserved bridge method names in the R8 mapping. No rules changed or deployed. No real geofence, battery, notification timing, live login or upgrade tests. Field checks and risk analysis are in docs/smart-tracking.md and docs/power.md.

## 1.0 GitHub release

The owner chose the exact tag `v1.0` for the first [GitHub release](https://github.com/Hemanthraj09/Tempo/releases/tag/v1.0). The downloadable asset is [Tempo-v1.0.apk](https://github.com/Hemanthraj09/Tempo/releases/download/v1.0/Tempo-v1.0.apk). The APK is attached to the release separately from source control. The 0.7 maintenance changes below are included. Android versionName is 1.0, versionCode is 9, and MainActivity uses TempoGym/1.0. No app data format or feature changes were made for this version bump.

Use the release variant with R8 and resource shrinking. The Gradle property `-PtempoBetaSigning=true` opts into using the established local debug signing identity for direct APK upgrades. Without it the release variant remains unsigned. The APK is non-debuggable. Protect the original signing key. An unrelated machine's debug key will break upgrade compatibility. Do not use this signing setup for Play publication.

The release build and lint passed with 0 errors and 15 warnings. The Android unit suite runs against debug, with 30 passing tests. The 25 Node tests, standalone and mobile/desktop Chrome checks passed. Checked the APK package, version, absence of the debuggable flag, signing certificate match to 0.7, Firebase resource names and all 14 JavaScript interface method names in the R8 mapping. A physical-device upgrade, authentication, background location and battery measurements remain unverified.

## 0.7 maintenance pass

This release is limited to fixes, lower background activity, cleaner screens and the requested removal of exercise logging. Group features remain deferred. No account migration, Firebase schema change, rules deployment or new permission was needed.

- In web/app.js, navigate stores the outgoing scroll offset, reuses a detached main frame per tab and restores the offset synchronously. Home's mini calendar has a separate month. Progress retains its unit and period. Explicit month/history jumps open the requested destination. Changed snapshots and day rollovers invalidate rendered frames. These are in-memory tab positions, so a process restart still opens Home. Modal forms are separate from tab state.
- For a valid local pin, Settings → Your gym → Automatic detection toggles only enabled. Home offers Resume tracking while paused. A user can still edit the gym separately. Permission or GPS repair can still be required. Store.save rotates the geofence version on pause/resume, clears pending detection state and keeps the pin, radius, minimum stay and recorded visits. FenceReceiver honors scheduled retry delays and checks that a registration callback belongs to the current profile.
- The exercise editor, sets/reps, copying exercises and the workout-detail sheet were removed from setup and plan editing. The home workout opens the weekly plan. Keep all 23 split templates, editable names, training/rest days, carry-forward and manual visit logging. Old exercises arrays remain readable in backups and the plan model for compatibility. They are hidden, and no exercise list is built for the dashboard. Do not run a destructive data cleanup. Paired sessions on Home use compact two-line names. Full labels remain in the weekly plan.
- Cloud.pending checks for missing base or cloudDirty. An older profile without that flag reconciles once. Store marks shared edits dirty, including manual and automatic visits. Local pin-only edits skip uploads. Cloud.request coalesces bursts over 250 ms, keeps changes pending on failure and watches the current profile in the foreground. A clean matching server snapshot skips the transaction. Manual sync still forces reconciliation. Subsequent status-only changes use window.tempoCloud so the account label can change without rebuilding statistics. Initial restore still goes through full refresh.
- Companion.resume skips repeat widget and alarm work while profile, day, enabled alerts and future due time are current. Changes to visits, plan, clock or notification permission still refresh the relevant state. See docs/power.md for field checks.

## Product direction

The owner wants Tempo to stay simple and useful. Prioritize reliable automatic attendance, easy corrections and progress people can understand at a glance. A normal gym visit should require zero taps.

For future design decisions, keep today's workout or rest day, visit status and weekly progress easy to find. Keep detailed analysis and occasional settings available when requested. Before suggesting another feature, identify a specific problem it solves and consider whether improving an existing screen would solve it with less effort for the user. Use feedback from the small beta to guide priorities.

The owner explicitly requested removing exercise logging. Keep attendance and workout scheduling as the focus.

## Workspace and release

- On the original Windows machine use `$HOME\OneDrive\Desktop\files\project\Gym_tracker`. Git remote `origin` targets https://github.com/Hemanthraj09/Tempo.git on branch main. Run `git status --short --branch` and `git log -1` before continuing. Generated APK, HTML, docs/screens, signing keys and google-services.json are excluded from Git. Regenerate outputs on a clean checkout.
- Android package and namespace `app.tempo.gym`. Root project `Tempo`. There is no nested app module. Minimum SDK 26, compile and target SDK 36, Java source 17, JDK 21, Gradle wrapper 9.3.1, Android Gradle plugin 9.1.1.
- `dist/Tempo-v1.0.apk` is the previous signed GitHub release. Size 2,398,650 bytes. SHA-256 file checksum `5E8908BF9CDA124C0B4A95F6A57B7D7871F8474851731781D776DC2EB8143A99`. Compare this with the downloaded GitHub asset. The file hash differs from the signing certificate fingerprint.
- `dist/Tempo.html` is the generated desktop preview. The preview supports local data and demo mode. It does not use native authentication, Android geofencing, widgets or notification delivery. Test the APK on Android for those.
- Previous Android build 0.7.0 used versionCode 8. v1.0 was checked against its signing certificate and matches. Install over the previous version. Never uninstall, clear storage, regenerate the signing key or change the application ID to solve an upgrade error. If Android refuses the update, inspect package, version code and signer first.
- The original debug APK in dist was the v0.7 signing reference. Keep the current debug keystore on the original computer safe. Do not distribute the private key. A different computer may silently generate a different key. Plan a separate release signing and beta data transfer strategy before Play publication.
- `README.md` provides a quick start. `docs/power.md` covers background behavior. `docs/splits.md` records split research. `docs/artwork.md` contains artwork notes. `docs/screens/` contains generated screenshots with synthetic data.

## How the user upgrades without losing visits

1. Before updating, open Settings → Backup → Export JSON backup. Save the file privately and confirm it is readable. The export includes the exact pin. Note the number of visits and a few dates. No external backup of the user's actual phone was made by the developer.
2. Install the new APK over the installed version. Keep the same account or guest profile. Guest users upgrading from v0.5 open in guest mode automatically. Check Calendar. Their old Android preferences are still named `tempo`.
3. In Settings choose Sign in or create account. **Turn on Copy my guest history before choosing Google or email.** It is opt-in to avoid uploading private history to the wrong identity. If missed, open the signed-in account in Settings and choose Copy guest visits. This is a one-time import per account on this phone. It does not continuously mirror guest activity.
4. Email registrations get a verification link. Verify, return and tap I verified my email or Sync now. Google accounts normally have verified email. Check that the account reports Synced. Compare calendar dates and total visits, not just days. Several visits on one date count as one attended day.
5. Keep the JSON backup until a separate device restores the verified data. If history appears empty, stop editing, check which account is active and whether the guest copy was imported. Sign out and choose Continue as guest to inspect the original. Never reset or restore over a populated account as a first troubleshooting step. Restore replaces local history and can propagate changes to the cloud.
6. A second phone must configure its own pin and Android permissions. A guest copy on that device is independent. Only one phone should log the same workout automatically during testing. Distinct visit IDs can represent the same physical session and add duplicate minutes.

## What exists and where

All Java paths below are relative to `src/main/java/app/tempo/gym/`.

| File | Responsibility |
| --- | --- |
| MainActivity.java | WebView, local asset origin, Android insets, lifecycle, native bridge, account refresh, file chooser, maps, photo and backup import, sharing, permissions, haptics and pinning |
| Store.java | Synchronized local writes, snapshots, config revision, manual visits, restore, automatic visit upserts, scheduling and sync triggers |
| VisitRule.java | Entry, dwell, exit and six-hour expiry arithmetic |
| FenceReceiver.java | Play services geofence registration, version checks, retry alarms and transition handling |
| Companion.java | Smart reminders, notification channel, test notification, alarms, widget refresh and layouts |
| Training.java | Native mirror of schedule logic, reminder timing, weekly remaining days and milestones |
| TodayWidget.java and WeekWidget.java | Android widget provider callbacks |
| Accounts.java | Email and Google authentication, password reset, verification, switching, logout and deletion |
| AccountData.java | Guest copy, per-user preference names, cloud field whitelist and three-way history merge |
| Cloud.java | Verified identity guard, foreground document listener, transaction, conflict handling and status |

`src/main/AndroidManifest.xml` defines permissions, activity, receivers and FileProvider. Widget XML and native styles are under `src/main/res`. `proguard-rules.pro` protects JavaScript bridge methods. The WebView serves packaged files at `https://appassets.androidplatform.net/`. Exact origin restrictions, file access restrictions and the CSP in `web/index.html` protect the native bridge. Do not load arbitrary remote HTML inside it.

| Web file | Responsibility |
| --- | --- |
| web/app.js | State, routing, home, calendar, settings, dialogs, manual entry, maps, backup, replay controls and Android callbacks |
| web/accounts.js | Account gate, guest copy switch, email forms, Google action, profile editing, sync controls and deletion confirmation |
| web/core.js | Dates, visit indexing, streak and period statistics, demo data, backup parsing |
| web/training.js | Plan versions, carry-forward sequencing, remaining days, journey, scheduled attendance and missed weekdays |
| web/features.js | Plan controls, milestones, passport, reminders and widget previews |
| web/welcome.js, web/builder.js, web/splits.js | Training days first, 23 templates plus custom workout names and rest days |
| web/motion.js, web/app.css, web/icons.js | Haptic hooks, tilt, anchored menus, skeleton transitions, styling and icons |
| web/postcard.js | Exportable Replay images |
| tools/preview.js, tools/standalone.js | Local web server and single-file HTML bundler. Add new modules to the bundler list. |

The app uses cream backgrounds, orange athlete artwork, charcoal typography, lavender accents and rounded cards. Preserve the artwork and fonts in web/media, local vendor assets and licenses. CSS handles the responsive layout. Native FrameLayout insets protect the status bar, cutouts, keyboard and navigation. Do not add a second fixed notch offset. The visual regression example is docs/screens/thursday.png.

## Behavior that must stay consistent

- First-time users choose training days before their split. Unselected days are rest. The initial goal is the number of selected days. A user can later change the goal separately. The default gym radius is 100 m and minimum stay 20 minutes. Radius and minimum are configurable. Single active geofence, no continuous route stream. Location must be precise and allowed in the background.
- ENTER opens a session. DWELL confirms a minimum-length visit even if ENTER was missed. EXIT can qualify a session without DWELL and updates the same ID when confirmation already exists. A missing exit leaves estimated minutes. Sessions expire after six hours. A visit belongs to its local start date. Version tokens reject stale signals from an old pin. Failed registration has bounded retries after 5, 15, 60 and 180 minutes. Check Settings → Tracking status before diagnosing a missed visit.
- Weekly periods start Monday. A fixed schedule skips missed workouts. Carry-forward advances on an attended training date only, including across week boundaries. An extra rest-day visit contributes to overall attendance but does not advance the workout sequence.
- The home score is distinct gym days divided by the weekly goal. The subtitle counts remaining unvisited scheduled dates through Sunday including today when still open. Thursday attended with Sunday off must show 1/6 and 2 training days left. The native widget must agree.
- Monthly and yearly Replay use distinct scheduled visits over the full period's scheduled dates, including future eligible dates. Schedule revisions change the mask from their effective dates. The earliest mask provides the calendar denominator before setup. Do not penalize pre-setup dates, today, future dates or rest days when computing the most missed weekday. Ties can be shown together. Week, month and year have replay slides and image sharing.
- Comebacks require at least seven full days away. Hour thresholds are 10, 25, 50, 100, 250, 500, 1000, then every 500. Passport groups by gym name, city and country.
- Reminders are optional, use local alarms, and skip visits already logged, rest days and completed goals. Adaptive time uses the median of up to eight prior first visits for that weekday minus 30 minutes, with a fallback until three examples exist. A previously armed reminder can catch up within 90 minutes on the same day. Test notifications do not consume a training alert. Both widgets share an inexact non-waking midnight rollover. Launcher support for direct pinning varies. There is a manual widget picker fallback.

## Firebase and user data

Project `tempo-66f93` on Spark. Default Firestore database, region `asia-south1`. Email/password and Google providers were enabled by the owner. `google-services.json` belongs at the project root next to build.gradle and is ignored. Recover it from Firebase Project settings → General → Android app if missing. Its web OAuth client supplies `R.string.default_web_client_id`. Android OAuth must match the APK package and certificate. The debug signing SHA-1 is `27:A6:A1:9A:40:18:5D:DE:C4:83:5D:FF:57:6B:54:E2:D7:87:10:3A`. Register future release or Play signing fingerprints separately.

- `build.gradle` uses Google Services 4.4.4, Firebase BoM 34.7.0, Auth, Firestore, AndroidX Credentials 1.5.0 and Google ID 1.1.1. No service account key is needed in the app. No FCM, Crashlytics, Analytics or Cloud Storage feature was added in this update.
- `firebase.json` targets the default database. `firestore.rules` replaced deny-all rules using the Firebase CLI on 17 December 2026. Rules allow a verified owner to get, create and update only `users/{uid}`. Owner deletion is allowed. Listing, unrelated paths and cross-account operations are denied. Only schema and data fields are allowed. The rules validate the envelope, not every nested JSON field.
- The document has numeric `schema` equal to 1 and string `data` containing JSON with visits and config. Local byte limit 950,000. No subcollections yet. Store exact coordinates, detection enablement, radius, minimum stay, permission status, live fence state and notification delivery state locally. The cloud whitelist contains goal, plans, reminders, onboarded and profile. Visit names, cities, countries, dates, times and durations are personal data and do sync. Profile includes display name and an optional center-cropped 144 px JPEG data URL. Manual backups can contain more sensitive fields than Firestore.
- Android preferences `session` contain uid and guest. `tempo` is legacy guest history, `user_<uid>` holds each signed-in profile, and `signed_out` is blank after logout so prior guest tracking does not silently resume. Guests are local, without Firebase anonymous identities. Logout preserves the account cache on this phone for later offline use. Account deletion requires recent login, typing DELETE and online access. Cloud deletion precedes Firebase Auth deletion. These are separate operations. Do not promise atomic deletion across services or remote wiping of offline devices.
- Local visits have stable id, name, city, country, day, time, mins, auto and optionally estimated. Plans include from, seven Monday-first slots with empty strings for rest, carry, offset and optional legacy exercise lists. Preserve IDs during import. On guest copy, existing account rows with matching IDs and existing account config keys win. Guest preferences are retained. The imported marker prevents repeating the one-time copy.
- `Cloud.start` watches the current user's document while foregrounded. Shared config, manual edits, restore and geofence writes request sync. Transactions merge current local data against the last acknowledged base and the latest server record. A new device cannot delete server rows through an empty local snapshot. Independent visits combine by ID. A local deletion only removes a matching unchanged server row. Same-visit edits and config conflicts are resolved at the row or top-level key level, not field by field. A missing previously synced document pauses reconciliation. Do not replace this with an unconditional set of the phone's entire history.
- Local recording works offline after setup. A failed transaction leaves changes local. Reopen the app or use Sync now after reconnection. There is no durable background work queue guaranteeing upload while Android has killed the app. First-time account restore requires connectivity. The current single-document approach is for the small beta. Plan a versioned migration to per-visit documents before large histories approach the byte limit. Do not change rules and schema independently.

## Reproduce from a clean session

Run from the workspace root. This machine has JDK 21 and SDK 36 in the paths below. On another machine install equivalents and point the environment at them. Use Node 24 and installed Chrome for web checks. npm ci is needed on a clean checkout. Gradle may need network access on its first run.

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

The browser suite regenerates docs/screens using a fixed test calendar and mock native bridge. `npm.cmd start` serves the web assets for interactive checks. The emulator command must use a demo project and local emulator host. The access test refuses nonlocal hosts. Deploying rules is separate from building an APK. Only deploy intentional reviewed rule changes to the correct real project. The previous deployment command was `npx.cmd --yes firebase-tools@14.27.0 deploy --only firestore:rules --project tempo-66f93 --non-interactive`.

Before replacing the distributed APK check the old and new certificate fingerprints and version. Keep the old file available for comparison. Only copy after a successful build and matching signer.

```powershell
$apk="build/outputs/apk/release/Tempo-release.apk"
$signer="$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat"
$old=& $signer verify --print-certs dist/Tempo-v1.0.apk | Select-String "certificate SHA-256 digest"
$new=& $signer verify --print-certs $apk | Select-String "certificate SHA-256 digest"
if (!$new -or "$old" -ne "$new") { throw "Signing certificate mismatch" }
& "$env:ANDROID_HOME\build-tools\36.0.0\aapt.exe" dump badging $apk | Select-Object -First 1
Copy-Item -LiteralPath $apk -Destination dist/Tempo-v1.1.apk
Get-FileHash dist/Tempo-v1.1.apk
```

## Test evidence and open work

- Android build passed. 30 Android/JVM tests passed across AndroidFlowTest, VisitRuleTest and TrainingTest including guest preservation, migration with duplicate IDs, per-account isolation, first sync and offline changes. The Robolectric tests use simulated Android APIs. Lint had zero errors and 15 warnings including dependencies, newer widget attributes and WebView JavaScript. Reports are under build/reports.
- v0.7 regression coverage includes clean profiles and pending offline changes, ten unchanged warm resumes, tab frame reuse and scroll restoration, selected periods, custom workout persistence, absence of exercise controls, status-only sync labels and switching detection off and on with identical gym settings. Simulated Thursday is 17 December 2026. Generated references include thursday.png, settings-paused.png and split.png.
- 25 Node tests passed. Standalone HTML and desktop/mobile browser tests passed including simulated email login, Google action, verification, profile UI and deletion guard. See docs/screens/sign-in.png and account.png. Browser tests mock Firebase bridge actions. They do not sign into real Google accounts.
- During v0.6, nine emulator checks passed for owner access, isolation, unauthenticated and unverified denial, listing denial and owner deletion. Deployment succeeded separately. This verifies rules behavior, not actual production account flows.
- No physical sign-in, cloud restore with two live devices, real gym arrival/exit, OEM power behavior, haptic quality or launcher-specific pinning was verified during this release. No production test identity was created. Do not use the owner's real account for destructive testing.

### Next acceptance pass

1. Check the v0.7 upgrade and export flow above. Verify local data before signing in, immediately after copying and after a restart. Compare unique visit IDs, days, total minutes and plan.
2. With disposable testers cover Google chooser cancel and success, email signup, verification, reset, bad passwords, logout, guest return, account switching and persistent login. Confirm another user's widgets, notifications, profile and history do not appear. Test deletion only on a disposable identity with approval.
3. Sign into the same verified test account on a second phone. Check schedule restore and local-only pin. Add independent offline visits on each phone. Reconnect and verify both appear once. Try concurrent edits, profile photo, JSON restore and sync failures on disposable data.
4. Switch between scrolled tabs with a previous month and week selected. Pause the gym, restart, resume and confirm the same pin, radius and duration. Verify entry, dwell and exit while locked, a sub-threshold drive-by, GPS disabled, permission revocation, phone reboot, tracking reconnect and a second visit on the same date. Check reminder lateness, rest days, weekly goal completion, widget refresh on delete and midnight rollover. Log model, OS and time deltas without private coordinates.
5. Before public distribution review release signing, privacy disclosures, retention/deletion, background location review, App Check, performance at large history sizes, and whether to add durable retry work. These are follow-ups, not completed features.
