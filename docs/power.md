# Tempo power management

## Background behaviour

| Trigger | Work |
| --- | --- |
| Pin a gym | An explicit location request accepts a fix up to 15 seconds old and times out after 15 seconds. A second tap reuses the pending request. Closing the picker, selecting a map point or leaving the activity stops the request. |
| Automatic attendance | Google Play services monitors one geofence and delivers entry, dwell and exit events. The app requests a two-minute responsiveness window. Android controls the actual event delay. No continuous app GPS stream runs between visits. All day keeps monitoring on rest days. |
| Adaptive tracking | One additional inexact wakeup for the next boundary. Recalculate on visit edits, live gym signals, plan changes, sync, restore, clock changes, boot and upgrade. Only switch the fence when required. No polling or exact alarm permission. Android may delay either boundary. See [edge cases](smart-tracking.md). |
| Add or edit a visit | Adaptive mode recalculates the window. Widget and reminder work remains conditional. A native snapshot for a pinned gym includes a forecast for the next seven days. |
| Home screen widgets | Widget refreshes follow visit, plan and clock changes, cold starts and manual refresh. Both widgets depend on today's date. One shared inexact, non-waking alarm handles the next local midnight. With no widgets there is no rollover alarm. |
| Smart reminders | One optional inexact wakeup alarm is allowed during idle. Android may delay it. An eligible scheduled reminder can catch up within 90 minutes on the same local date. Tests use a separate notification. |
| Geofence recovery | A failed registration with permissions granted can retry after 5, 15, 60 and 180 minutes. These alarms do not wake the phone. A successful connection clears the retry count. |
| Release checks | A persisted, network-constrained JobScheduler job requests the public latest release roughly daily. Opening Tempo catches up overdue checks. Successful metadata is cached for 24 hours. Automatic retries wait at least an hour after failure. The APK downloads only on user request. |
| Return to the app | Skip widget and alarm updates on a warm resume with the same profile, day and alert permissions if no reminder needs attention. Respect the geofence retry timer. |
| Account sync | Compare server snapshots with the last merged data. Group edits over 250 ms. Skip transactions for a clean matching profile. Changes to the local gym pin and detection toggle alone do not request uploads. |
| Leave the app | The activity pauses the WebView. The page stops its day-change timer and resets tilt. Native geofencing remains independent. Identical snapshots avoid repeat rendering and current recap calculations are reused until data or date changes. |

For platform behaviour see Android's guidance on [battery-efficient geofencing](https://developer.android.com/develop/sensors-and-location/location/geofencing), [widget updates](https://developer.android.com/develop/ui/views/appwidgets/advanced) and [inexact alarms](https://developer.android.com/develop/background-work/services/alarms).

## What was verified

Unit coverage includes no widgets, weekly-only and daily updates, daylight-saving boundaries, opt-in reminder scheduling logic, rest days, carry-forward, visits and goals. Robolectric covers ten unchanged resumes, changed permissions and dirty profiles. Browser tests cover switching tabs, pausing and resuming a saved gym, cancelling location setup and retaining the current screen when the Android data is unchanged. A simulated interface cannot measure phone energy usage.

## Physical-device validation

Compare equal periods on the same phone and OS with the same gym, screen time, connectivity, reminders and installed widgets. Record Android battery usage for Tempo and Google Play services, reminder lateness and missed or false visits. Repeat with both widgets removed, the weekly widget alone, and both active. Verify that the widgets roll over when the phone wakes and that a rest-day session still logs.

For an attached development phone, inspect the app's scheduled alarms and battery history without resetting the device's counters.

```powershell
adb shell dumpsys alarm | Select-String -Pattern 'app.tempo.gym' -Context 2,3
adb shell dumpsys batterystats app.tempo.gym
```

Device-specific battery and latency measurements are still pending.
