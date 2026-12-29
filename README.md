# Tempo

A single-gym attendance tracker for Android. The native Java layer registers a Google Play services geofence, processes visits and stores history on the device. The interface runs in Android System WebView from bundled assets. The map is loaded only during setup. The dashboard, analytics, and Replay work offline.

## Try it

- Run `node tools/standalone.js` and open `dist/Tempo.html` in Chrome for a standalone preview. Choose **Explore demo history** on the first screen to try sample visits. Use **Demo → Use personal history** to switch back. Browser storage is separate from the app.
- Download [Tempo v1.2 for Android](https://github.com/Hemanthraj09/Tempo/releases/download/v1.2/Tempo-v1.2.apk). Use Android 8 or newer with Google Play services and an updated System WebView. Back up your history first and install over the existing app. Keep the existing app installed.
- First choose your training days. All other days are rest days. Choose a split or type your own labels, then set **Carry missed workouts forward**. The number of training days becomes your initial weekly goal. Setup is local and does not require an account.
- Tap **Set up gym**. Use your current location at the gym or tap the map. Check the pin, gym name, radius and minimum stay. Keep automatic detection checked and save.
- Allow precise location, then follow the background prompt. On newer Android versions open **Permissions → Location → Allow all the time**. Return to Tempo and check for **Tracking on**. You can pause in Settings.
- To correct a visit, open the calendar, tap the day and select the visit. Use **+** to enter a missed visit. Change your weekly goal under Settings.
- In Progress, select Week, Month or Year and browse with the arrows. Replay shows highlights for the selected period. The browser saves a JPEG, and Android opens the share sheet.

## Tempo 1.2 · Android beta

Tempo now checks the gym settings after saving. If it cannot confirm the save, it keeps the form open so you can retry. Home shows average visit duration for this week. Calendar shows total time for the selected month and the full weekly plan. Progress no longer repeats the plan or shows the Comeback tracker. A short logo animation plays on a fresh launch and respects reduced motion.

## Smart tracking and reminders

After pinning a gym, open **Settings → Your gym → Smart tracking**. All day remains the default for existing users. Manual stops detection and preserves the gym. Adaptive shows the next seven days and monitors one gym around each predicted arrival. A consistent 6 PM start with an hour at the gym gives a 5–9 PM window. Timing varies with the routine and Android alarm delivery.

- Adaptive needs at least three recent visits on the same weekday. **Track all day while learning** covers uncertain training days. With that option off, use **Track now** or log visits by hand until a pattern emerges. Scheduled rest days have no window of their own.
- **Track now** adds up to three hours to catch an unusual arrival. A pending visit can run past the window. A qualifying exit finishes that day's adaptive tracking. Use Track now again for another trip.
- **Settings → Smart reminders** lets you choose a reminder before your usual start or a check-in if you're still away. Open **Messages & workout updates** to customize goal and comeback messages or enable optional summaries and routine changes. Quiet hours can span midnight.
- See the [edge cases and phone test plan](docs/smart-tracking.md).

## Getting future updates

If **Settings → Check for updates** is missing, install the v1.2 APK manually over your existing installation and open it once.

Tempo checks the public GitHub release feed about once a day when online. Android may delay background work. Allow notifications for an alert or look for the in-app prompt. Use **Settings → Check for updates → Check now** to check immediately. The same panel offers Wi-Fi-only downloads and a shortcut to Android alert settings.

Read the release notes, choose **Update now** or **Remind me later**, and allow installs from Tempo if Android asks. Tempo checks the file size, checksum, package, version and signing certificate before handing the APK to Android. You confirm installation. No gym or account data is sent with these GitHub requests. GitHub receives ordinary network request information such as the device IP address.

## Tempo 1.0

This release packages the 0.7 improvements with Android version code 9. The attendance format and account sync are unchanged.

- Home, Calendar, Progress and Settings remember where you left off when you switch tabs. Calendar and Progress keep their selected dates.
- Use **Settings → Your gym → Automatic detection** to pause or resume the saved gym. Its pin, radius and minimum stay remain on this phone.
- The weekly plan focuses on training days, workout names and rest days. The **+** button logs a visit. The exercise editor has been removed.
- Returning to the app skips redundant widget refreshes, reminder scheduling and sync work when nothing has changed. See [power management](docs/power.md).

## What's new in 0.6

See [the project handoff](handoff_tempo.md) for setup and data recovery. Android supports Google and email accounts alongside guest mode. Upgrading keeps existing users in guest mode. In Settings choose **Sign in or create account** and turn on **Copy my guest history** before continuing. The guest copy remains separate. Verify email accounts, press **Sync now** and confirm the visit count. The browser preview has no Firebase login.

## What's new in 0.5

- The weekly card and widget count unvisited training dates from today through Sunday. The fraction still shows your actual weekly goal. After a Thursday visit with Sunday off, Friday and Saturday are the two training days left.
- **Settings → Smart reminders** shows the next scheduled time, skip reason and recent notifications. Use **Send test notification** to verify Android permissions. Tests do not consume the day's reminder. An already scheduled alert can catch up within 90 minutes on the same local date if it is still eligible.
- **Settings → Home screen widgets** shows installed counts, launcher feedback and a refresh button. If there is no prompt, long-press the home screen and drag a Tempo widget from the widget picker.
- **Settings → Tracking status** shows the last registration and gym signal for the current pin, with a reconnect action. Failed registration triggers up to four non-waking retries when location permissions are available.
- Restore filters invalid dates and times. Existing records with malformed timestamps are excluded from native scheduling and widget calculations.

## Scheduled attendance

- **Scheduled attendance** divides distinct training dates with a visit by all scheduled dates in the full month or year, including future dates. A Monday–Friday schedule has 23 eligible dates in December 2026 and 261 in the full year. A Sunday counts when it is a training day. Carry-forward changes the workout, not the training dates.
- **Schedule changes** take effect on the saved start date. For a full calendar denominator, the earliest saved weekly pattern also covers dates before initial setup. Those earlier days never count as missed workouts. Removing the plan stops eligible dates until the next plan. A period with no schedule shows totals without a fraction.
- **Extra gym days** are attended dates outside the plan. They add to overall gym days, visits and duration. The scheduled fraction excludes them from both counts. Each recorded date counts once even when there are multiple sessions.
- **Power management** uses event-driven widget updates, a single upcoming reminder and a bounded location request for choosing the gym. See [power management and device checks](docs/power.md).

## Workout plans

- **Browse** in setup or **Settings → Weekly plan** opens the [split library](docs/splits.md). Choose from 23 schedules, search for muscle groups, or build your own. Tap a weekday to change between training and rest. Type in the workout field to rename a session. Save the weekly plan after editing.
- **Most missed** compares unvisited scheduled days through yesterday using the plan in effect on each date. Rest days and dates without a plan are excluded. Planned Sundays can count as misses. Tied weekdays are shown together. Both figures appear in Progress, Replay and exported images.

## Tracking and reminders

- **Weekly plan** appears in full on Calendar. Edit it there, from today’s workout on Home or from Settings → Weekly plan. The plan starts today. With carry disabled, a missed Monday Push leaves Tuesday Pull unchanged. With carry enabled, Tuesday becomes Push, the next gym day becomes Pull, and the sequence continues across weeks. An extra visit on a rest day counts toward attendance but leaves the split unchanged. The workout name comes from the plan. Tempo cannot tell which exercises were performed.
- **Corrections** update the rotation for the affected plan. Editing a plan creates a revision effective today. The goal can be adjusted separately. Tap a visit to edit it or open the three-dot menu to log another visit at that gym.
- **Avg Gym time** on Home is the average duration per visit this week. **Total Gym time** on Calendar adds all visits in the displayed month.
- **Lifetime** in Progress includes Gym passport and milestones at 10, 25, 50, 100, 250, 500 and 1,000 hours, then every 500 hours.
- **Gym passport** groups visits by gym name, city and country. Enter consistent names to keep a single stamp. Only one geofence is active at a time. Log travel visits manually or change the pinned gym.
- **Smart reminders** are off by default. Android can send one reminder per eligible day and one optional update after a confirmed exit. Without a reliable prediction, reminders use the chosen fallback time. Scheduling is inexact. Rest days, attended days and weeks with a completed goal are skipped for training reminders.
- **Home screen widgets** are available on Android through the launcher or Settings on compatible devices. This week shows goal progress. Today shows the scheduled workout and lifetime hours. Visit and configuration changes trigger updates.
- **Interaction feedback** includes Android system haptics, an anchored visit menu, loading placeholders for startup and map tiles, and motion-sensitive cards. Reduced motion disables tilt and animated handoffs.

## Attendance rules

The defaults are 100 m and 20 minutes. Each week starts Monday. The Android receiver stores the time of entry. A dwell event confirms attendance even if the phone missed the entry. A qualifying exit also counts if dwell was missed. An exit updates the same visit with its duration. Without an exit, the recorded minimum is marked with a plus sign. Open visits expire after six hours to avoid treating a lost exit as an overnight session.

Multiple visits on one date count toward total duration but once toward gym days. A session is assigned to its start date. The current week has until Sunday to extend the streak. Changing the goal recalculates past streaks against the new target. No recorded visit means no attendance credit. Location cannot prove a workout took place.

## Privacy and limitations

One active gym per device. Guest data and unsynced changes can be lost by uninstalling. Verified accounts sync visits including place names, plans, goals, reminder preferences and profiles. Exact pins stay local except in manual JSON exports. Android and Google Play services provide geofencing. Opening the map requests the viewed tiles from [OpenStreetMap](https://www.openstreetmap.org/copyright). There is no iOS build.

Events may be delayed or missed due to indoor accuracy, nearby buildings, location services, manufacturer battery policies or a force stop. Review unexpected visits manually. A reboot and a package update trigger re-registration. Real devices are required to evaluate this behaviour.

## Development

Use JDK 21, Android SDK platform 36, build tools 36.0.0 and the checked-in Gradle wrapper. Set JAVA_HOME and ANDROID_HOME or configure the SDK through Android Studio. The assets under web are already bundled. No Node installation is needed to build the APK. Download the Android `google-services.json` from your Firebase project for `app.tempo.gym` and place it next to `build.gradle`. Enable Google and email sign-in and register your signing fingerprint. See [the handoff](handoff_tempo.md) for the Firestore rules, upgrade checks and signing requirements. Keep Firebase configuration and signing keys out of Git.

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
New-Item -ItemType Directory -Force -Path dist
Copy-Item -LiteralPath build/outputs/apk/debug/Tempo-debug.apk -Destination dist/Tempo-debug.apk
```

For UI development use Node 24 and Chrome.

```powershell
npm ci
npm test
npm run test:ui
node tools/standalone.js
node tests/standalone.js
npm start
```

The preview server listens on [localhost](http://127.0.0.1:4173). The browser tests use generated history, mock map tiles and a simulated Android interface. They regenerate images under docs/screens. The [artwork notes](docs/artwork.md) record the prompt. Font and Leaflet licenses are in web/vendor.

## Field checks before release

- Compare entry and exit timestamps against actual visits with the screen locked. Check a short pass, a qualifying stay, and two visits on one day.
- Test a basement gym and a nearby shop. Check false positives, missed visits, delays, and battery impact over a week.
- Verify permission denial, revocation, re-enabling, device restarts, and pin changes. Test image sharing with an installed share target.
- Pin both widgets, verify haptic feedback with system feedback enabled and disabled, and check reminder delivery across a rest day and a training day.
- Prepare production signing, a privacy policy, and the required background location disclosure and review before store distribution.
