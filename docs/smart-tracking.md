# Tempo 1.1 · Smart tracking field guide

## Which mode to use

**All day** is still the best choice for people who work rotating shifts, train twice a day, or want spontaneous visits detected. It keeps one Google Play services geofence. Tempo does not stream GPS fixes all day.

**Adaptive** is for people who train at similar times on each weekday. Select it under Settings → Your gym → Smart tracking. Review the seven-day preview before saving. Keep **Track all day while learning** checked for automatic discovery on uncertain training days. Uncheck it for narrower monitoring. With no history and that option off, use Track now or manual entries to get started.

**Manual** disables the geofence and preserves the pin and visits. Reminders have a separate switch. A manual-only user can still learn a reminder time from logged visits.

## How a window is chosen

For each target date, use the first visit on up to eight matching weekdays in the preceding 12 weeks. Include corrections and ignore repeat visits on the same date for prediction. Average only first-visit durations of 1–360 minutes with a recorded end. Estimated durations still count toward historical totals.

A prediction needs three examples. Tempo starts with the median. The two newest visits must fall within 90 minutes of the chosen center. At least three quarters of the starts should agree, or the latest three must fit within one hour. A recent cluster more than 90 minutes away from the old median can take over. Otherwise the app treats the schedule as variable. There is no server-side prediction service.

The window starts 60 minutes before the predicted time and runs at least 180 minutes after it. Both ends widen by the largest matching deviation, up to 90 minutes. A long average visit can extend the end. For example, a consistent 6 PM routine averaging 75 minutes is monitored from 5 to 9 PM. A qualifying exit ends that day's adaptive coverage early. A pending session can continue until its six-hour limit.

## Edge cases and residual risks

| Situation | Behavior and recommended check |
| --- | --- |
| Early or spontaneous visit | Outside a window the phone cannot learn about an unseen visit. Tap Track now for up to three hours of additional coverage before arriving, or correct it in Calendar. A late activation cannot reconstruct the true entry time. |
| Second workout or unplanned rest-day visit | Use Track now or All day. A planned rest day creates no window but an adjacent overnight window or open visit can overlap it. |
| Alternating shifts, travel or long break | Variable or sparse data uses the learning preference and reminder fallback. Even a once-accurate window can become stale. Past visits across gyms are combined, so check the preview after a move. |
| Enter near cutoff | A recorded entry keeps the fence open. A delayed ENTER that arrives after removal can be missed. DWELL and EXIT still use the same visit ID. A lost exit can leave a minimum estimate without a summary. |
| Drive-by, nearby home or shop | A short stay should fail the minimum. A long stay near the gym can still look like a workout. Check radius, minimum and pin before relying on unattended detection. |
| Midnight, daylight saving and travel | Predictions use local clock times. Windows can cross dates. An alert offset crossing midnight is capped at the edge of its training day. Recheck after a time-zone change. A zone change during an open visit may affect the displayed start date. |
| Phone asleep or battery saver active | Inexact alarms can delay starting or removing the geofence and delivering reminders. Background location permission remains necessary. Force-stop, Play services errors and OEM restrictions can interrupt monitoring. Check Tracking status after reopening. |
| Reminder arrives during a workout | An entry cancels the prompt and suppresses new ones while the session is open. Delayed location events can race a reminder. Quiet hours skip automated messages. A user-requested test still works. |
| Noisy notifications | Choose one prompt, either 30 minutes before or 45 minutes after the predicted start. Without a reliable prediction both use the selected fallback time. One optional update per local day follows an automatic qualifying exit. Goal and comeback text share the prompt. |
| Same account on two phones | Synced history can inform both forecasts. Pins, overrides and alarm state stay local. Keep automatic detection on one phone per workout to avoid duplicate sessions with different IDs. |
| Pause, change pin, switch profile or restore | Invalidates old registrations. Check that no previous profile's alarm starts a visit. A JSON restore replaces local data and can change synced history. Test with disposable profiles and back up first. |

## Before wider rollout

1. Export a private backup from v1.0 and install the signed v1.1 APK over it. Compare profile, visit IDs, minutes, plan and pin. Confirm the previous tracking preference remains intact.
2. Use a test profile with three matching weekdays. Inspect the forecast and try a full visit with the phone locked, a short pass, arrival just before cutoff, an unscheduled workout and two visits in one day. Check the local start date, elapsed minutes and absence of duplicate rows.
3. Repeat with no signal, battery saver, denied permissions, reboot and a changed clock. Switch between profiles before an alarm. Check reminder suppression, quiet hours, the chosen timing and one exit update. Confirm no background monitoring in Manual.
4. Compare All day and Adaptive over similar training weeks on the same device. Record missed or false visits, start and exit delay, notification delay and battery use for Tempo and Google Play services. Keep locations and identities out of logs. Fewer monitored hours do not establish a battery saving.
5. Keep All day as the default until these measurements show a worthwhile benefit without unacceptable missed sessions.
