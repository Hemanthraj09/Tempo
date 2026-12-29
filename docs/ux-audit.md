# Tempo UX audit · Android v1.1

**The main cost is finding the right control.** Seven of the nine tasks take at most three Tempo taps on a favorable path, including the check for updates. A missed date is surprisingly quick to fill. The bigger obstacles are the difference between placing and saving a pin, overlapping tracking controls, and unrelated content above visits and maintenance actions. This walkthrough of one build cannot estimate how often beta users struggle.

[Gym setup report](#why-tempo-may-ask-for-the-gym-again) · [Nine tasks](#nine-tasks-from-home) · [Five changes](#five-changes-in-priority-order) · [Inventory](#control-inventory) · [Screenshots and sources](#evidence-index)

## How to read the evidence

- **observed in preview** means a rendered control, measurement or interaction in local Chrome. I used `npm.cmd start` and the same `tools/preview.js` server via Playwright Core at **360 × 800 CSS px**, reduced motion, Thursday 17 December 2026 at 20:10 local time. Clean browser contexts used Explore demo history, with separate empty or synthetic histories for first-run and recovery cases. Demo edits varied by walkthrough. No personal data was used.
- **inferred from code** means the Android path, effect, conditional state or an interface outside the viewport was read from source. For Android-only WebView layouts I also fed synthetic snapshots to the unchanged web UI, following the approach in `tests/browser.js`. Such captures show the layout only. They cannot verify persistence on the owner's phone, permission prompts, registration, authentication, delivery, launcher behavior or the native updater.
- Counts start at the top of Home with setup complete. One activation counts as one tap, including Save. Opening a select and choosing a value count separately. Scrolling, typing, OS pickers, keyboard dismissal and system confirmations are outside the count. Extra field focus taps count. Unless stated otherwise the pin exists, the visit is recent and Progress starts on Month. The fixed bottom bar starts at **y = 727**. The app remembers tab scroll, so a return can look different.
- All interpretations of likely confusion and all recommendations are judgments based on the evidence tagged alongside them. No app changes were made.

## Why Tempo may ask for the gym again

**Owner report, cause open.** Home asks to track automatically and pin the gym. Settings → Automatic detection says “Set up gym” and the gym subtitle reads “Choose a gym location” **immediately after pressing Save and continue or Save gym**. Treat this as a possible recording blocker. A prompt alone cannot establish whether a previously saved pin was lost.

**observed in preview.** In the gym form, tapping the map drew a pin and radius. Saving required scrolling. With synthetic Android state the first-pin button started at **y = 931**. Closing instead of submitting left both reported messages visible. Pressing Save and continue in the same scenario sent two finite coordinates to the simulated bridge. With a saved pin and a simulated precise-permission problem the row instead showed “Allow precise location”. The browser preview also retained a 150 m pin after reload. Dismissal is a control case and does not explain the reported post-save timing. Map tiles were unavailable here. The ring, map tap, synthetic location fix, coordinate inputs and Save still worked. These checks reproduce the messages without reproducing a failed Android save.

[Pin before save](screens/ux-360/131-before-save.png) · [Save below the fold](screens/ux-360/131-before-save-2.png) · [Home after dismissal](screens/ux-360/132-dismissed.png) · [Settings after dismissal](screens/ux-360/133-dismissed-settings.png) · [Simulated save](screens/ux-360/134-after-save.png) · [Permission state](screens/ux-360/137-saved-precise-settings.png)

**observed in preview, forced failure.** I repeated the save with a deliberately unchanged simulated snapshot. Both coordinates reached the mock. With detection checked the gym form reopened. With it unchecked the form closed and said “Gym saved” even though the row still said “Choose a gym location”. [Reopened form](screens/ux-360/138-stale-enabled.png) · [Misleading confirmation](screens/ux-360/138-stale-paused.png) · [Unchanged settings](screens/ux-360/139-stale-settings.png). This tests feedback under a missing readback. It does not show that Android returned stale data.

**inferred from code.** Both labels read the same `state.status`. In `FenceReceiver.status()`, missing `lat` in the active local config yields `setup` before permission, pause, GPS or registration checks. `Store.snapshot()` supplies that status. Separately, `settings()` in `web/app.js` requires **both** numeric coordinates to show radius and stay. `gymForm().setPin` updates the draft fields, and only form submission calls `save`. The bridge passes the whole config to `Store.save()`, which writes it locally. The UI refreshes, then takes the next action without checking that the submitted pair survived. A gym name in history, the passport or a manual entry does not establish a saved detection pin.

| Check without changing history | Interpretation and next step | Evidence |
|---|---|---|
| Under Your gym, read the subtitle and check the active guest/account on this phone. | “Choose a gym location” means the UI lacks a usable pair. Check the existing Gym location form. For this report, first reopen without editing and compare the row. If still absent, treat automatic recording as unavailable and use manual entry for missed visits. | inferred from code |
| The row already shows radius and minimum stay alongside “Set up gym”. | Those states disagree for a normal fresh snapshot. Reopen Tempo on the same profile and compare both labels before changing anything. Record only the status text and whether it persisted. | inferred from code |
| The pin disappears after a confirmed save and reopen. | Reproduce on a disposable device/profile. Compare coordinate **presence and types only** at submit, bridge save, next snapshot and cold start. Also check for a stale screen. Do not reset, reinstall, import, switch accounts or overwrite an existing pin as a diagnostic. | inferred from code |
| A profile, phone or restore changed. | Guest and account preferences are separate. Optional guest copy can fill missing local keys once. Cloud sync excludes coordinates and preserves existing device keys. A JSON restore replaces local config and accepts only a valid numeric pair. These are possibilities, not a diagnosis. | inferred from code |

## Nine tasks from Home

| Task and starting condition | Shortest practical path and taps | Likely confusion or consequence | Evidence |
|---|---|---|---|
| 1. Log a missed visit this week | Tap empty Wed 16 → Save visit **(2)**. Calendar → empty date → Save **(3)** for another date this month. Add one per previous month. | Blank dates look like labels. The prior-day defaults were 18:00 and 60 min. Check them first. The persistent + starts today, so backdating there takes extra work. Reopening Wed showed the saved entry. | observed in preview |
| 2. Fix a wrong duration | Scroll → tap recent visit → 45m → Save visit **(3)**. Without scrolling, checked Thu → visit → 45m → Save **(4)**. Using ••• → Edit adds one. | The check opens a list even for one visit. Editing 66m to 45m changed Automatic to Manual. An exact minute value can replace the chip with one field tap plus typing. | observed in preview |
| 3. Change training days | Tap today's workout → Sat → scroll → Save plan **(3)** to make Sat rest. To swap Sat for Sun, also tap Sun and focus its blank name field, type, then save **(5)**. Settings → Weekly plan adds one. | The Done card is an editor. The tap instructions follow the rows. Removing Sat persisted and changed the split label to Design my own. The weekly goal stays separate. | observed in preview |
| 4. Change gym radius | With pin saved, tap Home gym name → Radius → 150 m → scroll → Save gym **(4)**. Settings → gym row instead **(5)**. | The map dominates a simple edit. Coordinates is optional. A saved 150 m radius survived reload. On first use place the pin as well. | observed in preview |
| 4. Android exception | Use Settings → gym row **(5 total)** if the Home chip opens permission help or the routine. | Re-saving a changed active radius resets pending detection and registration state. Check diagnostics first if a visit is missing. | inferred from code |
| 5. Turn off automatic tracking | Settings → Automatic detection switch **(2)**. No Save. Look for Tracking paused. | The saved-gym checkbox and Smart tracking → Tracking mode → Manual → Save tracking **(5)** look equivalent. Pause retains Adaptive. Saving Manual clears the Adaptive flag. Neither turns off reminders. | inferred from code |
| 6. Find why a visit was missed | Settings → Tracking status **(2)**. Check status, last registration, signal, minimum stay and retry. Check gym pin **(+1)** or close → Smart tracking **(+2)** for windows. | No pin means no status row. A rest day, completed window, short stay or missing signal can explain a gap. Only the latest signal is shown, so this cannot prove an earlier cause. Inspect before reconnecting or editing. | inferred from code |
| 7. Turn on reminders | Settings → Smart reminders → Smart notifications → Save reminders **(4)** with defaults. | The name changes mid-flow. A previously disabled Training reminder is behind Messages & workout updates **(+2)**. With just progress and encouragement selected, Save said “Choose at least one notification”. | observed in preview |
| 7. Android delivery | Same **4** plus any OS permission steps. Check the next reminder/status and use Send test notification if needed. | Saving preferences does not ensure delivery. Blocked channel, rest, attendance, goal, quiet time or an open session can prevent a prompt. A test does not use the daily slot. | inferred from code |
| 8. Export a backup | Settings → scroll → Backup & restore → Export JSON backup **(3)**. Footer Backup also takes **3**. | Two routes to one dialog. Demo offers export but restricts import. Verified a downloaded v4 file with 192 synthetic visits and the 150 m setting. | observed in preview |
| 8. Android destination | Same **3** to Android's chooser, then select a private destination and complete saving there. | Opening the chooser does not guarantee a stored copy. JSON can contain the exact pin. Account sync has different coverage. | inferred from code |
| 9. Check for an update | Settings → scroll → Check for updates → Check now **(3)**. | The first row opens version and download settings. Only Check now requests a manual check. Wi-Fi only governs download. Alerts opens Android notification settings. No download or install is needed to check. | inferred from code |

## Five changes in priority order

Priority favors a possible loss of automatic recording, then tasks that repeat, then maintenance. Effort is a relative UI estimate. Small means localized copy or ordering. Medium means state-dependent rendering and more interaction checks. Paths are **proposed only**.

| Rank | Change and evidence | Files affected | Risk, effort and check |
|---|---|---|---|
| 1 | **Make gym setup reflect the saved pin.** Check the refreshed pair before closing or reporting success. If missing, keep the draft and reuse the form warning instead of silently reopening or claiming success. Move the existing submit action into a visible footer within the sheet. Replace “Pin set” with “Pin selected. Save to apply.” Keep location disclosure and the first-pin opt-out above submission. Merge the two unpinned Settings rows into one “Set up gym” row. A forced missing readback exposed misleading feedback. **observed in preview** | `web/app.js` gymForm, settings, setupCard · `web/app.css` gym form | Medium risk, medium effort. Avoid obscuring the keyboard, disclosure or map. Dismiss must still discard. Verify saved, denied, paused and reopened states. Investigate any confirmed native persistence failure separately. |
| 2 | **Give detection one switch after setup.** Keep Settings → Automatic detection and the immediate permission opt-out. Drop the duplicate checkbox for existing pins. Keep All day and Adaptive as the schedule choices, with no second off action. Point “Tracking on” to existing Tracking status. Manual and pause currently differ on resume. **inferred from code** | `web/app.js` header, settings, gymForm, routine | Medium risk, medium effort. Preserve enabled, adaptiveTracking and learnAllDay independently. An unrelated gym or schedule save must never reactivate a paused profile. Verify both paused modes and active overrides. |
| 3 | **Put visit corrections before recaps.** Keep annual Replay in Progress only. Remove the current-week plan card from Calendar and keep the full card in Progress. Recent visits starts at y=790 and the first December list row at y=1105. November shows a December plan. **observed in preview** | `web/app.js` home, history · `web/app.css` mobile dashboard spacing | Low risk, small effort. Preserve date shortcuts, View all, month cursors, wider layouts and all Replay periods. Check first visit position after removal. Keep the Progress card explicitly labeled as this week. |
| 4 | **Shorten Settings and group maintenance.** Keep Gym passport in Progress only. Keep one Backup & restore row, followed by “App updates”, directly under existing Privacy & storage heading before its text. Drop footer Backup. Keep Training for goal, plan and reminders, then widgets. Both backup buttons open the same sheet. **observed in preview** · The update row currently sits under Training. **inferred from code** | `web/app.js` settings · `web/features.js` settingsRows | Low risk, small effort. Preserve guest/signed recovery choices, export warning and native-only visibility. Check the shorter list with and without a pin. No extra submenu. |
| 5 | **Expose the training reminder beside the master switch.** Use “Training notifications” for the row and “All training notifications” for the master. Move Training reminder out of the existing disclosure. Leave personalization and post-visit options inside. Remove redundant explanatory text when moving labels. The hidden switch can defeat the apparent master. **observed in preview** | `web/features.js` reminders, settingsRows | Medium risk, small effort. Keep updates-only users opted out of prompts. Preserve every field, timing, validation, quiet hours and test path. Verify off, prompt-only, updates-only and blocked. |

**Boundary for all proposals.** Reuse the existing type, artwork, colors, spacing system, cards and sheets. No new screen, setting, permission or feature. Removed shortcuts have no persisted value. Keep existing visits, IDs, revisions, legacy fields, profile isolation, reminder flags and pin settings. No changes to visit logic, storage or backup formats, Firestore, rules, bridge names, package ID or signing. Reordering alone cannot fix a native persistence fault.

## Control inventory

The inventory contains 294 rows across all states, including individual template choices and weekday fields. Only a subset appears at once. The heading supplies the screen unless a row names a narrower surface. **T** is minimum taps from Home through activation of that control, including its opener, conditional on the stated starting state. For fields it ends at focus, for selects at opening and for Save it assumes a valid form with no extra edits. Add the actual edits as in the walkthroughs. **S** is scrolling from the top along that route. **Y** means at least one scroll, **N** means reachable without scrolling, **V** varies with state, content or device. A partly visible target counts as reachable when its center is exposed. **Pre** means before Home and **Ext** means outside Tempo. A relative **+1** is one more tap from the named open surface.

Repeated records, calendar dates and identical template controls share a row per action. Separate buttons and independent preferences have separate rows. The same form is inventoried once with alternate entrances. Read-only counts, headings, charts' labels, progress meters and noninteractive artwork are excluded. “None” under loss means no current capability is sacrificed. A dash under alternate means no equivalent entry found. Split list scroll reflects the six-day demo. Weekly goal and other shared rows use the plain preview, with Android differences below the Settings table.

### Navigation and Home · 01, 38, 50, 65, 67, 74, 76, 89, 109, 113

| Control or setting | Purpose | T | S | Alternate entry | Verdict | Reason | Loss | Evidence |
|---|---|---|---|---|---|---|---|---|
| Tempo logo | Return Home | 1 | N | Home tab | Keep | Standard escape from any tab | None | observed in preview |
| Home tab | Open dashboard | 1 | N | Logo | Keep | Stable return target | None | observed in preview |
| Calendar tab | Browse dates | 1 | N | View all, Year bar | Keep | Reliable access beyond this week | None | observed in preview |
| + (Log visit) | Open today's manual entry | 1 | N | Empty date, empty states | Keep | Available from all four tabs | None | observed in preview |
| Progress tab | Review periods | 1 | N | Both Home metrics | Keep | Stable report destination | None | observed in preview |
| Settings tab | Manage app | 1 | N | Tracking on | Keep | Only general settings route | None | observed in preview |
| Tracking on | Open Settings | 1 | N | Settings tab | Move | Route to existing Tracking status for a direct explanation | Generic Settings shortcut | inferred from code |
| Resume tracking | Re-enable detection | 1 | N | Settings switch, status | Keep | Clear reverse of pause | None | inferred from code |
| Gym name / Manual tracking / Set up gym chip | Edit pin or follow status | 1 | N | Settings gym, setup card | Keep | Shortest radius route when active | None | observed in preview |
| Week date, empty | Log for that day | 1 | N | Calendar, chart | Keep | Saves date entry | None | observed in preview |
| Week date, checked | See all visits on that date | 1 | N | Calendar, chart | Keep | Disambiguates multiple visits | None | observed in preview |
| Workout / Rest day / Set your weekly plan | Open weekly editor | 1 | N | Settings, Calendar, Progress | Rename | Use “Edit plan” in the existing subtitle when planned. Done looks final | Some subtitle space | observed in preview |
| Welcome back after … days | See comebacks | 1 | N | Progress | Keep | Only appears on the return date | None | inferred from code |
| Goal streak | Open retained Progress view | 1 | N | Progress tab | Remove | Remove tap only. Month opened with no streak detail | Card shortcut only, value stays | observed in preview |
| Gym time | Open retained Progress view | 1 | N | Progress tab | Remove | Remove tap only. Retained Year can contradict weekly context | Card shortcut only, value stays | observed in preview |
| Setup card · Set up gym | Open first pin form | 1 | Y | Home chip, Settings | Keep | Explains the purpose before permissions | None | inferred from code |
| Setup card · current repair action | Open contextual instructions | 1 | V | Chip, Tracking status | Keep | Surfaces a blocked detector | None | inferred from code |
| Between windows · Track now · 3 hours | Request extra coverage | 1 | V | Smart tracking | Keep | Time-sensitive override | None | inferred from code |
| Between windows · View routine | See schedule | 1 | Y | Gym chip, Smart tracking | Rename | Use “Tracking schedule” to match Settings | Old terminology | inferred from code |
| Year Replay | Open current year recap | 1 | N | Progress → Year | Remove | Annual content precedes every recent correction | Two more taps for current year from fresh Progress | observed in preview |
| Recent visits · View all | Jump to latest visit month | 1 | Y | Calendar tab retains month | Rename | “View calendar” matches the landing screen | Less suggestion of full list | observed in preview |
| Empty recent list · Log a visit | Start first entry | 1 | Y | + | Keep | Teaches the meaning of + | None | observed in preview |
| Desktop Log visit | Open manual entry | — | — | Mobile + | Keep | Responsive equivalent hidden at 360 | None | inferred from code |
| Wider Home · Previous month | Browse embedded month back | — | — | Calendar | Keep | Hidden at 360, independent cursor | None | inferred from code |
| Wider Home · Next month | Advance embedded month | — | — | Calendar | Keep | Hidden at 360, capped at current month | None | inferred from code |
| Wider Home · date | Open day or log | — | — | Calendar | Keep | No mobile duplication at 360 | None | inferred from code |

### Calendar, visit lists and the ••• menu · 04–17, 24, 26–27, 63–66, 90, 125–129

| Control or setting | Purpose | T | S | Alternate entry | Verdict | Reason | Loss | Evidence |
|---|---|---|---|---|---|---|---|---|
| Calendar · Today | Return to current month | 2 | N | View all if latest is current | Rename | “This month” describes the reset | Shorter label | observed in preview |
| Previous month | Browse older visits | 2 | N | Year chart | Keep | Direct history access | None | observed in preview |
| Next month | Move forward | 3 | N | Today | Keep | Enabled after going back | None | observed in preview |
| Calendar date | Open list or predated log | 2 | N | Week, chart | Keep | Faster than scanning long lists | None | observed in preview |
| Weekly plan · Edit plan / Get started | Edit current schedule | 2 | N | Home, Progress, Settings | Remove | Remove this card. December workouts appeared in November history | Inline plan and shortcut here, revisions stay | observed in preview |
| Empty month · Log a visit | Start today's entry | 2 | V | + | Remove | A past empty month still starts today. Date buttons keep the month | Text shortcut in empty months | observed in preview |
| Home recent row | Edit that visit | 1 | Y | Checked day, ••• | Keep | Fastest direct correction | None | observed in preview |
| Home recent ••• | Open actions | 1 | Y | Other visit lists | Keep | Makes edit and reuse explicit | None | observed in preview |
| Calendar list row | Edit that visit | 2 | Y | Month grid, ••• | Keep | Useful for identifying by duration | None | observed in preview |
| Calendar list ••• | Open actions | 2 | Y | Date menu | Keep | Same tools in long history | None | observed in preview |
| Date sheet · visit row | Edit chosen visit | 2 | V | Recent, Calendar, stamp | Keep | Needed for two sessions on one day | None | observed in preview |
| Date sheet · ••• | Open actions | 2 | V | Other visit lists | Keep | Local actions without leaving date | None | observed in preview |
| Date sheet · Add another visit | Log same date again | 2 | V | + then change date | Keep | Carries date across | None | observed in preview |
| Stamp detail · visit row | Edit gym-specific visit | 4 | Y | Calendar, date | Keep | Useful gym filter | None | observed in preview |
| Stamp detail · ••• | Open actions | 4 | Y | Other lists | Keep | Preserves contextual reuse | None | observed in preview |
| Menu · Edit visit | Open editor | 2 | Y | Tap visit | Keep | Explicit discoverable label | None | observed in preview |
| Menu · Log here today | Prefill place for today | 2 | Y | + if default gym | Keep | Copies location details, not old duration | None | observed in preview |
| Menu · Delete visit | Open confirmation | 2 | Y | Editor Delete | Merge | Keep deletion in editor only to separate reuse from deletion | Direct menu action, same depth via row | observed in preview |
| Menu · outside tap | Dismiss menu | 2 | Y | Back | Keep | Safe exit | None | observed in preview |

### Log visit and Edit visit · 04, 07–14, 90, 126–128

| Control or setting | Purpose | T | S | Alternate entry | Verdict | Reason | Loss | Evidence |
|---|---|---|---|---|---|---|---|---|
| Gym name | Identify this visit | 2 | N | Log here today prefills | Keep | Manual visits work without a saved pin | None | observed in preview |
| City | Describe this visit's place | 2 | N | Gym default | Keep | Helps distinguish passport stamps | None | observed in preview |
| Country | Describe this visit's country | 2 | N | Gym default | Keep | Keeps optional location context | None | observed in preview |
| Date | Set local start date | 2 | N | Empty day | Keep | Supports backdating and corrections | None | observed in preview |
| Start time | Set arrival | 2 | N | — | Keep | Default can be wrong | None | observed in preview |
| Minutes | Enter 1–1440 minutes | 2 | N | Duration chips | Keep | Exact corrections | None | observed in preview |
| 30m | Set 30 minutes | 2 | N | Minutes | Keep | Single-tap duration without keyboard | None | observed in preview |
| 45m | Set 45 minutes | 2 | N | Minutes | Keep | Single-tap duration without keyboard | None | observed in preview |
| 60m | Set 60 minutes | 2 | N | Minutes | Keep | Single-tap duration without keyboard | None | observed in preview |
| 75m | Set 75 minutes | 2 | N | Minutes | Keep | Single-tap duration without keyboard | None | observed in preview |
| 90m | Set 90 minutes | 2 | N | Minutes | Keep | Single-tap duration without keyboard | None | observed in preview |
| Save visit | Commit new entry | 2 | N | — | Keep | Explicit confirmation before writing | None | observed in preview |
| Edit · Save visit | Commit corrected entry | 2 | Y | Date route 3 without list scroll | Keep | Shows automatic-to-manual consequence | None | observed in preview |
| Edit · Delete visit | Review removal | 2 | Y | Menu | Keep | Keeps destructive action with its record | None | observed in preview |
| Delete visit? · Delete visit | Confirm removal | 3 | Y | — | Keep | Protects history | None | observed in preview |
| Delete visit? · Cancel | Open editor again | 3 | Y | Close dismisses instead | Rename | “Back to edit” describes the destination even from menu | Generic cancel wording | observed in preview |
| Visit removed · Undo | Restore removed row | 4 | Y | — | Keep | Brief recovery from error | None | observed in preview |
| Sheet · Close × | Dismiss current sheet | +1 | V | Backdrop, Back | Keep | Consistent escape across dialogs | None | observed in preview |
| Sheet · backdrop tap | Dismiss current sheet | +1 | V | Close, Back | Keep | Fast exit, draft is discarded | None | observed in preview |
| Android Back | Dismiss top layer, return Home or background | 1 | N | Close, Home | Keep | System navigation convention | None | inferred from code |

### Progress, Lifetime and Replay · 18–27, 51–53, 63, 125, 129–130

| Control or setting | Purpose | T | S | Alternate entry | Verdict | Reason | Loss | Evidence |
|---|---|---|---|---|---|---|---|---|
| Week | Show weekly totals | 2 | N | — | Keep | Pairs with Home goal | None | observed in preview |
| Month | Show monthly totals | 2 | N | — | Keep | Default overview | None | observed in preview |
| Year | Show yearly totals | 2 | N | — | Keep | Only full annual series | None | observed in preview |
| Previous period | Browse earlier interval | 2 | N | — | Keep | Enables comparisons | None | observed in preview |
| Next period | Advance after going back | 3 | N | — | Keep | Prevents future browsing | None | observed in preview |
| Month chart · day bar | Open date or log | 2 | N | Calendar | Remove | Remove tap only. December hit areas were about 10 px wide | One-step chart drill-down, chart stays | observed in preview |
| Week chart · day bar | Open date or log | 3 | N | Calendar, Home | Keep | Wider 42 px target with weekday label | None | observed in preview |
| Year chart · month bar | Jump to Calendar month | 3 | N | Calendar arrows | Keep | Skips repeated month navigation | None | observed in preview |
| Monthly Replay | Open month story | 2 | Y | — | Keep | Recap matches chosen month | None | observed in preview |
| Weekly Replay | Open week story | 3 | Y | — | Keep | Compact weekly comparison | None | observed in preview |
| Year Replay | Open year story | 3 | Y | Home current year | Keep | One home for all recap periods | None | observed in preview |
| Time milestones | See earned and next hours | 2 | Y | — | Keep | Lifetime detail already secondary | None | observed in preview |
| Comeback tracker | See returns after gaps | 2 | Y | Conditional Home banner | Keep | Groups history of returns | None | observed in preview |
| Gym passport | Review gyms | 2 | Y | Settings | Keep | Collectible history fits Lifetime | None | observed in preview |
| Weekly plan · Edit plan / Get started | See and change current plan | 2 | Y | Home, Settings, Calendar | Rename | Call the card “This week's plan” even in old periods | Generic heading | observed in preview |
| Comeback · dated row | Open return date | 3 | Y | Calendar | Keep | Saves searching far back | None | observed in preview |
| Comeback · Log a visit | Add today | 3 | Y | + after closing | Remove | No date context passed | Must dismiss first | observed in preview |
| Passport · stamp | See matching visits | 3 | Y | Calendar lacks grouping | Keep | Only place-based list | None | observed in preview |
| Passport · Log a visit | Open default entry | 3 | Y | + after closing | Remove | No stamp is prefilled | Must dismiss first | observed in preview |
| Stamp · All stamps | Return to gallery | 4 | Y | Reopen passport | Keep | Avoids exit and re-entry | None | observed in preview |
| Locked Replay · Log visit | Log against story date | 3–4 | Y | Calendar | Keep | Useful empty-state route | None | observed in preview |
| Replay · Slide 1 | Jump to panel 1 | 2 | N | Next, Back, swipe | Keep | Skips linear navigation | None | observed in preview |
| Replay · Slide 2 | Jump to panel 2 | 2 | N | Next, Back, swipe | Keep | Skips linear navigation | None | observed in preview |
| Replay · Slide 3 | Jump to panel 3 | 2 | N | Next, Back, swipe | Keep | Skips linear navigation | None | observed in preview |
| Replay · Slide 4 | Jump to panel 4 | 2 | N | Next, Back, swipe | Keep | Skips linear navigation | None | observed in preview |
| Replay · Slide 5 | Jump to panel 5 | 2 | N | Next, Back, swipe | Keep | Direct route to export | None | observed in preview |
| Replay · Next | Advance one slide | 2 | N | Swipe left, slide buttons | Keep | Visible navigation | None | observed in preview |
| Replay · Back | Previous slide | 3 | N | Swipe right, slide buttons | Keep | Revisit a statistic | None | observed in preview |
| Replay · horizontal swipe | Change panel | 1 + swipe | N | Next, Back | Keep | Gesture is optional | None | inferred from code |
| Replay · Save image | Download recap JPEG | 3 | N | — | Keep | Verified week, month and year downloads | None | observed in preview |
| Replay · Share | Send recap via Android chooser | 3 | N | Browser Save image | Keep | Explicit destination choice | None | inferred from code |

### Setup and workout editor · 03, 28–29, 35–40, 108, 110–111, 118, 120

| Control or setting | Purpose | T | S | Alternate entry | Verdict | Reason | Loss | Evidence |
|---|---|---|---|---|---|---|---|---|
| When do you train? · weekday | Select training or rest | Pre | N | Builder toggles | Keep | Defines the initial split | None | observed in preview |
| Choose your split | Continue to builder | Pre | N | — | Keep | Guards against zero days | None | observed in preview |
| Build your split · Start my …-day plan | Save plan and initial goal | Pre | N | — | Keep | Sets clear initial commitment | None | observed in preview |
| Change training days | Return to step one | Pre | N | Day toggles, Android Back | Keep | Visible navigation for first run | None | observed in preview |
| Workout split · Browse | Open Split library | 2 | N | Setup step two | Keep | Templates stay out of main screens | None | observed in preview |
| Mon training day | Toggle Mon training/rest | 2 | N | Setup, split preview | Keep | Direct schedule edit without changing split | None | observed in preview |
| Mon workout | Name active Mon slot | 2 | N | Setup, split choice | Keep | Retains custom names | None | observed in preview |
| Tue training day | Toggle Tue training/rest | 2 | N | Setup, split preview | Keep | Direct schedule edit without changing split | None | observed in preview |
| Tue workout | Name active Tue slot | 2 | N | Setup, split choice | Keep | Retains custom names | None | observed in preview |
| Wed training day | Toggle Wed training/rest | 2 | N | Setup, split preview | Keep | Direct schedule edit without changing split | None | observed in preview |
| Wed workout | Name active Wed slot | 2 | N | Setup, split choice | Keep | Retains custom names | None | observed in preview |
| Thu training day | Toggle Thu training/rest | 2 | N | Setup, split preview | Keep | Direct schedule edit without changing split | None | observed in preview |
| Thu workout | Name active Thu slot | 2 | N | Setup, split choice | Keep | Retains custom names | None | observed in preview |
| Fri training day | Toggle Fri training/rest | 2 | N | Setup, split preview | Keep | Direct schedule edit without changing split | None | observed in preview |
| Fri workout | Name active Fri slot | 2 | N | Setup, split choice | Keep | Retains custom names | None | observed in preview |
| Sat training day | Toggle Sat training/rest | 2 | N | Setup, split preview | Keep | Direct schedule edit without changing split | None | observed in preview |
| Sat workout | Name active Sat slot | 2 | N | Setup, split choice | Keep | Retains custom names | None | observed in preview |
| Sun training day | Toggle Sun training/rest | 2 | N | Setup, split preview | Keep | Direct schedule edit without changing split | None | observed in preview |
| Sun workout | Name active Sun slot | 2 | N | Setup, split choice | Keep | Retains custom names | None | observed in preview |
| Carry missed workouts forward | Choose fixed or moving order | 2 | N | Setup step two | Keep | Independent schedule preference | None | observed in preview |
| Start from | Choose Today or This Monday | 2 | N | — | Keep | First plan only, midweek | None | observed in preview |
| Save plan | Apply draft | 2 | Y | — | Keep | Separates drafting from changes | None | observed in preview |
| Remove plan | Open removal warning | 2 | Y | — | Keep | Allows unplanned attendance | None | observed in preview |
| Remove weekly plan? · Remove plan | End plan from today | 3 | Y | — | Keep | Confirmation protects prior history | None | observed in preview |

### Split library and preview · 30–34, 140–141

| Control or setting | Purpose | T | S | Alternate entry | Verdict | Reason | Loss | Evidence |
|---|---|---|---|---|---|---|---|---|
| Search splits or muscles | Filter templates | 3 | N | Browse list | Keep | Shortens a 24-choice list | None | observed in preview |
| Design my own | Start blank | 3 | N | Setup, search | Keep | Supports custom schedules | None | observed in preview |
| Push / Pull / Legs | Preview template | 3 | N | Setup, search | Keep | Fits six days, preview precedes apply | None | observed in preview |
| Two muscles a day | Preview template | 3 | N | Setup, search | Keep | Fits six days, preview precedes apply | None | observed in preview |
| Upper / Lower | Preview template | 3 | N | Setup, search | Keep | Fits six days, preview precedes apply | None | observed in preview |
| Full body | Preview template | 3 | N | Setup, search | Keep | Fits six days, preview precedes apply | None | observed in preview |
| Full body A / B | Preview template | 3 | Y | Setup, search | Keep | Fits six days, preview precedes apply | None | observed in preview |
| Push / Pull | Preview template | 3 | Y | Setup, search | Keep | Fits six days, preview precedes apply | None | observed in preview |
| Cross-paired arms | Preview template | 3 | Y | Setup, search | Keep | Fits six days, preview precedes apply | None | observed in preview |
| Torso / Limbs | Preview template | 3 | Y | Setup, search | Keep | Fits six days, preview precedes apply | None | observed in preview |
| Arnold split | Preview template | 3 | Y | Setup, search | Keep | Fits six days, preview precedes apply | None | observed in preview |
| PPL × Arnold | Preview template | 3 | Y | Setup, search | Keep | Fits six days, preview precedes apply | None | observed in preview |
| Two muscles a day · 4 days | Preview template | 3 | Y | Setup, search | Keep | Other schedules already grouped below matches | None | observed in preview |
| Upper / Lower / Full body | Preview template | 3 | Y | Setup, search | Keep | Other schedules already grouped below matches | None | observed in preview |
| Opposing muscle groups | Preview template | 3 | Y | Setup, search | Keep | Other schedules already grouped below matches | None | observed in preview |
| One muscle group a day | Preview template | 3 | Y | Setup, search | Keep | Other schedules already grouped below matches | None | observed in preview |
| PPL + Upper / Lower | Preview template | 3 | Y | Setup, search | Keep | Other schedules already grouped below matches | None | observed in preview |
| Upper / Lower + PPL | Preview template | 3 | Y | Setup, search | Keep | Other schedules already grouped below matches | None | observed in preview |
| PPL + Full body | Preview template | 3 | Y | Setup, search | Keep | Other schedules already grouped below matches | None | observed in preview |
| Upper / Lower + Arms | Preview template | 3 | Y | Setup, search | Keep | Other schedules already grouped below matches | None | observed in preview |
| PHUL · Power & hypertrophy | Preview template | 3 | Y | Setup, search | Keep | Other schedules already grouped below matches | None | observed in preview |
| PHAT · Power & hypertrophy | Preview template | 3 | Y | Setup, search | Keep | Other schedules already grouped below matches | None | observed in preview |
| Big three · Lift focus | Preview template | 3 | Y | Setup, search | Keep | Other schedules already grouped below matches | None | observed in preview |
| Four main lifts | Preview template | 3 | Y | Setup, search | Keep | Other schedules already grouped below matches | None | observed in preview |
| Strength + cardio | Preview template | 3 | Y | Setup, search | Keep | Other schedules already grouped below matches | None | observed in preview |
| Library · Close × | Return to draft | 3 | N | Backdrop, Back | Keep | No draft replacement | None | observed in preview |
| Preview · weekday | Change assignment before applying | 4 | V | Plan weekday | Keep | Makes count restrictions actionable | None | observed in preview |
| Use this split | Replace draft slots | 4 | V | — | Keep | Disabled until day count fits | None | observed in preview |
| Back to library | Restore search results | 4 | V | — | Keep | Retains search text | None | observed in preview |
| Preview · Close × | Return to draft | 4 | V | Backdrop, Back | Keep | Skips list without applying | None | observed in preview |

### Settings rows and weekly goal · 02, 40, 54, 68, 72, 87, 96, 143

| Control or setting | Purpose | T | S | Alternate entry | Verdict | Reason | Loss | Evidence |
|---|---|---|---|---|---|---|---|---|
| Sign in or create account | Open guest upgrade choices | 2 | N | Sign-in gate | Keep | Allows optional sync after setup | None | inferred from code |
| Profile name / email | Open account actions | 2 | N | — | Keep | Exposes identity and sync state | None | inferred from code |
| Your gym · name | Edit pin and thresholds | 2 | N | Home chip, Check gym pin | Keep | Stable route independent of mode | None | observed in preview |
| Automatic detection · Set up gym | Open same first-pin form | 2 | N | Gym row, Home | Merge | One “Set up gym” row before pinning | Second label only, no pin exists | inferred from code |
| Automatic detection · switch | Pause or resume immediately | 2 | N | Gym checkbox, Manual, Resume | Keep | Preserves last automatic mode | None | inferred from code |
| Tracking status | Diagnose registration and signals | 2 | N | Home repair is partial | Rename | “Tracking status & help” fits a missed visit | Shorter title | inferred from code |
| Smart tracking | Edit monitoring schedule | 2 | N | View routine | Rename | “Tracking schedule” distinguishes it from status | Old wording | inferred from code |
| Weekly goal | Choose days for streak | 2 | N | Initial plan sets goal | Keep | Different from training dates | None | observed in preview |
| Weekly plan | Edit days and workouts | 2 | N | Home, Calendar, Progress | Rename | “Training days & plan” names the hidden task | Old term in this row | observed in preview |
| Smart reminders | Configure alerts | 2 | N | — | Rename | “Training notifications” covers prompts and summaries | Old term | observed in preview |
| Home screen widgets | Preview launcher tiles | 2 | N | — | Keep | Shows both choices together | None | observed in preview |
| Gym passport | See gym stamps | 2 | N | Progress → Lifetime | Remove | Historical report mixed with configuration | Settings shortcut only, stamps unchanged | observed in preview |
| Backup & restore | Open transfer controls | 2 | Y | Footer Backup | Move | Place first under Privacy & storage | Old location under Training | observed in preview |
| Check for updates | Open native version dialog | 2 | Y | Release alert when available | Move | Place below backup as “App updates” | Old location and wording | inferred from code |
| Android permissions | Open app details | 2 | Y | Tracking help | Keep | Independent access even when active | None | inferred from code |
| Footer Backup | Open transfer controls | 2 | Y | Backup & restore | Merge | Same sheet at same depth | Footer shortcut only | observed in preview |
| Weekly goal · 1 | Immediately set 1 day | 3 | N | Setup sets initial value | Keep | Valid distinct target, streak warning stays | None | observed in preview |
| Weekly goal · 2 | Immediately set 2 days | 3 | N | Setup sets initial value | Keep | Valid distinct target, streak warning stays | None | observed in preview |
| Weekly goal · 3 | Immediately set 3 days | 3 | N | Setup sets initial value | Keep | Valid distinct target, streak warning stays | None | observed in preview |
| Weekly goal · 4 | Immediately set 4 days | 3 | N | Setup sets initial value | Keep | Valid distinct target, streak warning stays | None | observed in preview |
| Weekly goal · 5 | Immediately set 5 days | 3 | N | Setup sets initial value | Keep | Valid distinct target, streak warning stays | None | observed in preview |
| Weekly goal · 6 | Immediately set 6 days | 3 | N | Setup sets initial value | Keep | Valid distinct target, streak warning stays | None | observed in preview |
| Weekly goal · 7 | Immediately set 7 days | 3 | N | Setup sets initial value | Keep | Valid distinct target, streak warning stays | None | observed in preview |

**inferred from code, layout cross-check.** The Settings row counts above use the plain preview for shared controls. The [pinned Android layout simulation](screens/ux-360/68-pinned.png) adds identity and tracking rows. Weekly goal straddles the bar at y=689–755. From Weekly plan down **every row needs a scroll**, including all reminder, widget, passport, backup and update paths. [After scrolling](screens/ux-360/68-pinned-2.png) shows reminders at document y=852, backup at 1098 and updates at 1180. In [unpinned Settings](screens/ux-360/87-unpinned.png) the switch, diagnostics and schedule are absent.

### Gym location · 59–62, 75, 88, 114–115, 131–139

| Control or setting | Purpose | T | S | Alternate entry | Verdict | Reason | Loss | Evidence |
|---|---|---|---|---|---|---|---|---|
| Gym name | Set default gym name | 2 | N | Visit name affects one entry | Keep | Labels future visits | None | observed in preview |
| City | Set optional default | 2 | N | Individual visit | Keep | Avoids repeated place entry | None | observed in preview |
| Country | Set optional default | 2 | N | Individual visit | Keep | Preserves stamp context | None | observed in preview |
| Map tap | Place or move draft pin | 2 | N | Location fix, coordinates | Keep | Works without a GPS fix | None | observed in preview |
| Map pan | Find area | 1 + drag | N | Location fix | Keep | Manual placement needs navigation | None | observed in preview |
| Map + | Zoom in | 2 | N | Pinch | Keep | Precise placement | None | observed in preview |
| Map − | Zoom out | 2 | N | Pinch | Keep | Recover geographic context | None | observed in preview |
| OpenStreetMap | Open attribution | 2 | N | — | Keep | Keeps map credit visible | None | observed in preview |
| Use my location | Request a setup fix | 2 | N | Map, coordinates | Keep | Fast placement at gym | None | observed in preview |
| Coordinates | Reveal numeric fields | 2 | N | — | Keep | Already collapsed for occasional use | None | observed in preview |
| Latitude | Enter north/south position | 3 | N | Map, fix | Keep | Fallback when tiles fail | None | observed in preview |
| Longitude | Enter east/west position | 3 | N | Map, fix | Keep | Required paired value | None | observed in preview |
| Radius | Select 50/75/100/150/200/300/500 m | 2 | N | — | Keep | Controls detection area | None | observed in preview |
| Minimum stay | Select 10/15/20/30/45/60 min | 2 | N | — | Keep | Important for short visits | None | observed in preview |
| Automatic detection · first pin | Opt out before saving | 2 | Y | Settings switch after save | Keep | Preserve explicit initial choice | None | inferred from code |
| Automatic detection · existing pin | Change enablement on Save | 2 | Y | Settings switch | Merge | Retain current enabled value on gym edits. Use switch only | Combined edit and toggle in one form | inferred from code |
| Save and continue | Commit first pin | 2 | Y | — | Move | Keep action visible with existing consent text | Some map viewport, no stored choice lost | inferred from code |
| Save gym | Commit pin or threshold edits | 2 | Y | — | Move | Keep in view and verify readback | Some sheet space | observed in preview |

### Tracking status, permission help and Smart tracking · 69–78, 84–86, 91, 119, 121

| Control or setting | Purpose | T | S | Alternate entry | Verdict | Reason | Loss | Evidence |
|---|---|---|---|---|---|---|---|---|
| Status · Reconnect tracking | Re-register when active | 3 | N | — | Keep | Repair without re-entering gym | None | inferred from code |
| Status · Resume tracking | Resume from pause | 3 | N | Header, switch | Keep | Direct response to diagnosis | None | inferred from code |
| Status · Between windows | Open schedule | 3 | N | Smart tracking, Home | Rename | “View tracking schedule” signals next step | State repeated on button, still in header | inferred from code |
| Status · current blocker button | Open permission or repair help | 3 | V | Home action, chip | Keep | Explains what blocks recording | None | inferred from code |
| Status · Check gym pin | Open saved gym | 3 | V | Home, Settings | Keep | Verify location before editing | None | inferred from code |
| Help · Allow precise location | Request foreground precise access | 2 | N | Use my location | Keep | Required before background | None | inferred from code |
| Help · Allow background access | Request on API 29 or open app settings on newer Android | 2 | N | App details | Keep | Separate background consent | None | inferred from code |
| Help · Turn on location | Open device location settings | 2 | N | Android settings | Keep | Distinct device-wide blocker | None | inferred from code |
| Help · Connecting… | Retry registration | 2 | N | Reconnect when active | Rename | “Retry connection” describes a button | Pending state stays in title | inferred from code |
| Help · Retry tracking | Request a new attempt | 2 | N | Automatic retry | Keep | Recover after correcting a blocker | None | inferred from code |
| Help · Open app settings | Open app details | 2 | N | Android permissions | Keep | Necessary after persistent denial | None | inferred from code |
| Help · Use manual tracking | Pause without granting | 2 | N | Settings switch | Keep | Immediate permission refusal, keeps mode | None | inferred from code |
| Tracking mode | Open mode list | 3 | N | — | Rename | “Automatic schedule” once off action is consolidated | Manual no longer appears here | inferred from code |
| All day | Choose continuous area monitoring | 4 | N | — | Keep | Includes irregular and rest days | None | inferred from code |
| Adaptive | Choose learned windows | 4 | N | — | Keep | Different existing coverage policy | None | inferred from code |
| Manual | Disable detection via mode | 4 | N | Settings switch | Merge | Use switch. Keep existing false enabled value and saved mode flags untouched | Cannot turn off from schedule. Existing Manual stays off until explicit resume | inferred from code |
| Track all day while learning | Set uncertain-day coverage | 3 | N | — | Keep | Changes which visits can be detected | None | inferred from code |
| Save tracking | Commit draft | 3 | N | — | Keep | Keep disabled users off when editing schedule | None | inferred from code |
| Track now · 3 hours | Request temporary window | 3 | N | Home between windows | Keep | Covers unplanned arrivals | None | inferred from code |
| End extra tracking | Stop override | 3 | N | — | Keep | Only way to end just the override | None | inferred from code |

**inferred from code.** Permission-help counts use the Home chip in the matching blocked state. The status screen is a different path. For schedule controls counts use the normal Settings route with the relevant mode already selected. Between windows the Home chip saves one tap. The seven-day forecast is read-only. Inspect it before changing the pin because `Store.save` clears last signal and registration details when active detection settings change.

### Smart reminders · 42–46, 81–83, 116–117, 123–124, 142

| Control or setting | Purpose | T | S | Alternate entry | Verdict | Reason | Loss | Evidence |
|---|---|---|---|---|---|---|---|---|
| Allow notifications | Request or repair OS access | 3 | Y | Save when blocked, test | Keep | Shows permission independently of preferences | None | inferred from code |
| Smart notifications | Master on/off | 3 | N | — | Rename | “All training notifications” distinguishes the master from prompts | Old wording | observed in preview |
| Learn my usual time | Use predicted weekday time | 3 | N | — | Keep | Allows fixed fallback or learned time | None | observed in preview |
| Fallback time / Reminder time | Edit the same stored time | 3 | N | — | Keep | Required even while learning | None | observed in preview |
| Remind me | Choose 30 min before or 45 min after if away | 3 | N | — | Keep | Different notification timing | None | observed in preview |
| Messages & workout updates | Expand five choices | 3 | N | — | Rename | “Message details & workout updates” after moving the prompt | Old wording | observed in preview |
| Training reminder | Enable scheduled prompt | 4 | N | No equivalent master | Move | Show next to master. Keep prompt=false for updates-only profiles | One more visible row | observed in preview |
| Weekly goal progress | Personalize reminder | 4 | N | — | Keep | Already behind disclosure | None | observed in preview |
| Comeback encouragement | Personalize return message | 4 | N | — | Keep | Already optional and grouped | None | observed in preview |
| Workout summary | Allow exit summary | 4 | N | — | Keep | Distinct from a pre-workout prompt | None | observed in preview |
| Routine changes | Allow shift update | 4 | N | — | Keep | Maintains independent consent | None | observed in preview |
| Quiet hours | Suppress alerts in range | 3 | N | — | Keep | Existing control already hides times | None | observed in preview |
| From | Set quiet start | 4 | N | — | Keep | Preserves overnight interval | None | observed in preview |
| Until | Set quiet end | 4 | N | — | Keep | Preserves overnight interval | None | observed in preview |
| Save reminders | Validate and store choices | 3 | V | — | Keep | Explicit commitment before permission request | None | observed in preview |
| Send test notification | Test training channel | 3 | Y | Allow notifications if blocked | Keep | Distinguishes delivery from schedule | None | inferred from code |
| Recent reminders | Expand sent times if present | 3 | Y | — | Keep | Low-cost delivery history | None | inferred from code |

### Widgets and notification surfaces · 41, 79–83

| Control or setting | Purpose | T | S | Alternate entry | Verdict | Reason | Loss | Evidence |
|---|---|---|---|---|---|---|---|---|
| Add weekly widget | Request weekly tile | 3 | Y | Launcher picker | Keep | Direct setup on supported launchers | None | inferred from code |
| Add today widget | Request daily tile | 3 | Y | Launcher picker | Keep | Distinct workout view | None | inferred from code |
| Refresh widgets | Request redraw | 3 | Y | Scheduled refresh | Keep | Existing repair for stale panels | None | inferred from code |
| Launcher · widget picker | Place either tile manually | Ext | V | Add buttons | Keep | Fallback for unsupported pinning | None | inferred from code |
| This week widget panel | Launch Tempo | Ext | N | Today widget | Keep | Weekly progress context | None | inferred from code |
| Today widget panel | Launch Tempo | Ext | N | Weekly widget | Keep | Today's session context | None | inferred from code |
| Training reminder notification | Launch Tempo | Ext | N | Launcher | Keep | Timely entry | None | inferred from code |
| Workout complete notification | Launch Tempo | Ext | N | Launcher | Keep | Separate post-exit message | None | inferred from code |
| Test reminder notification | Launch Tempo | Ext | N | Launcher | Keep | Confirms delivery route | None | inferred from code |

### Backup, restore and browser-only controls · 47–58, 101–102

| Control or setting | Purpose | T | S | Alternate entry | Verdict | Reason | Loss | Evidence |
|---|---|---|---|---|---|---|---|---|
| Export JSON backup | Download a private copy | 3 | Y | — | Keep | Only portable full backup | None | observed in preview |
| Import JSON backup | Pick file in personal mode | 3 | Y | — | Keep | Supports transfer and recovery | None | observed in preview |
| Restore data | Replace active history and config | 4 | Y | — | Keep | Needs explicit overwrite confirmation | None | observed in preview |
| Restore · Cancel | Return to Backup | 4 | Y | Close exits | Keep | Safe retreat | None | observed in preview |
| Clear local data | Open guest reset warning | 3 | Y | — | Keep | Guest-only local control | None | observed in preview |
| Erase everything | Confirm clearing guest data | 4 | Y | — | Rename | “Erase local data” states scope | Shorter generic wording | observed in preview |
| Clear · Cancel | Return to Backup | 4 | Y | Close exits | Keep | Avoids accidental reset | None | observed in preview |
| Setup · Explore demo history | Load synthetic data | Pre | N | Explore demo | Keep | Isolates preview history | None | observed in preview |
| Header · Demo | Open Demo history | 1 | N | Leave demo | Keep | Visible mode indicator | None | observed in preview |
| Browser preview · Leave demo | Open Demo history | 2 | Y | Demo | Keep | Contextual switch outside Android | None | observed in preview |
| Browser preview · Explore demo | Open Explore Tempo | 2 | Y | Setup | Keep | Only entry after browser setup | None | observed in preview |
| Demo backup · Switch to personal history | Open Demo history | 3 | Y | Demo, Leave demo | Keep | Explains import restrictions | None | observed in preview |
| Demo history · Use personal history | Switch browser storage | 2 | N | — | Keep | Existing history stays separate | None | observed in preview |
| Explore Tempo · Start demo | Confirm switch to demo | 3 | Y | Setup | Keep | Explains sample data | None | observed in preview |

**inferred from code.** On Android Export opens a share chooser and Import opens a document picker. Signed-in restore warns that changes also sync. Clear local data requires an unsigned profile with visits or a plan. Actual system file selection and destinations vary.

### Sign-in, account and profile · 92–107, 112

| Control or setting | Purpose | T | S | Alternate entry | Verdict | Reason | Loss | Evidence |
|---|---|---|---|---|---|---|---|---|
| Continue as guest | Open local profile | Pre | N | — | Keep | Offline entry without credentials | None | inferred from code |
| Copy my guest history | Opt into one-time import | 3 or Pre | N | Copy guest visits | Keep | Preserves informed choice before sign-in | None | inferred from code |
| Continue with Google | Open credential chooser | 3 or Pre | N | First-run gate | Keep | Existing account route | None | inferred from code |
| Sign in with email | Open Welcome back | 3 or Pre | N | First-run gate | Keep | Existing email route | None | inferred from code |
| Create an account | Open registration | 3 or Pre | N | First-run gate | Keep | Distinct from sign-in | None | inferred from code |
| Welcome back · Email | Identify account | 4 or Pre | N | — | Keep | Required credential | None | inferred from code |
| Welcome back · Password | Authenticate | 4 or Pre | N | — | Keep | Required credential | None | inferred from code |
| Sign in | Submit login | 4 or Pre | N | — | Keep | Intentional authentication | None | inferred from code |
| Forgot password? | Open reset form | 4 or Pre | N | — | Keep | Recovery path | None | inferred from code |
| Reset password · Email | Choose recovery address | 5 or Pre | N | Login prefill | Keep | Correct a mistyped address | None | inferred from code |
| Send reset link | Request email | 5 or Pre | N | — | Keep | Explicit outbound request | None | inferred from code |
| Create account · Email | Supply account address | 4 or Pre | N | — | Keep | Verification target | None | inferred from code |
| Create account · Password | Choose credential | 4 or Pre | N | — | Keep | Required for email registration | None | inferred from code |
| Create account · Create account | Submit registration | 4 or Pre | N | — | Keep | Separate action from sign-in | None | inferred from code |
| Check your inbox · I verified my email | Recheck and sync | Pre | N | Sync now after setup | Keep | Unblocks verification | None | inferred from code |
| Check your inbox · Resend verification | Request new message | Pre | N | Account dialog | Keep | Recovery from lost mail | None | inferred from code |
| Restore your plan · Retry sync | Retry first restore | Pre | N | Sync now after setup | Keep | Recovery from connection loss | None | inferred from code |
| Gate · Sign out | Leave verification or restore | Pre | N | Account dialog | Keep | Avoids trapping wrong account | None | inferred from code |
| Your account · Resend verification | Request verification again | 3 | N | Gate | Keep | Required for unverified profiles | None | inferred from code |
| Sync now | Refresh identity and reconcile | 3 | N | Retry sync, automatic sync | Keep | Manual recovery after offline use | None | inferred from code |
| Edit profile | Open personal details | 3 | N | — | Keep | Preserves identity controls | None | inferred from code |
| Display name | Edit name | 4 | N | — | Keep | Distinguishes accounts | None | inferred from code |
| Profile picture | Choose photo | 4 | N | — | Keep | Existing optional identity cue | None | inferred from code |
| Remove photo | Clear saved photo on submit | 4 | N | — | Keep | Reversible opt-out before save | None | inferred from code |
| Save profile | Commit name and image | 4 | N | — | Keep | Prevents accidental changes | None | inferred from code |
| Copy guest visits | Open one-time copy review | 3 | N | Pre-login choice | Rename | “Copy guest history” also covers eligible settings | Less emphasis on visit count | inferred from code |
| Copy visits | Confirm merge | 4 | N | Pre-login opt-in | Keep | Confirms destination and keeps originals | None | inferred from code |
| Sign out | Leave active account | 3 | N | Gate | Keep | Preserves local account cache | None | inferred from code |
| Delete account | Open permanent deletion warning | 3 | N | — | Keep | Separate from sign-out | None | inferred from code |
| Type DELETE to confirm | Confirm intent | 4 | N | — | Keep | Guards destructive action | None | inferred from code |
| Delete permanently | Request cloud and account deletion | 5 | N | — | Keep | Deliberate final action after typing | None | inferred from code |

### Native updater · UpdateUi.java and UpdateJob.java

| Control or setting | Purpose | T | S | Alternate entry | Verdict | Reason | Loss | Evidence |
|---|---|---|---|---|---|---|---|---|
| Download updates on Wi-Fi only | Persist download restriction immediately | 3 | Y | — | Keep | Independent data-use choice | None | inferred from code |
| Check now | Bypass daily cache | 3 | Y | Automatic checks | Keep | Explicit freshness check | None | inferred from code |
| Alerts | Open app notification settings | 3 | Y | Android settings | Rename | “Notification settings” describes app-wide destination | Short label | inferred from code |
| Close | Dismiss version dialog | 3 | Y | Android Back | Keep | Exit without checking | None | inferred from code |
| Update notification | Open release-check flow | Ext | N | In-app offer | Keep | Independent App updates channel | None | inferred from code |
| Update now | Start permission or download flow | 4 | Y | Automatic offer | Keep | User controls download | None | inferred from code |
| Remind me later | Defer this version for 24 hours | 4 | Y | Dismissal when eligible | Keep | Avoid repeated offers | None | inferred from code |
| Allow updates · Open settings | Request source authorization | 5 | Y | System settings | Keep | Separate Android consent | None | inferred from code |
| Allow updates · Cancel | Decline authorization | 5 | Y | — | Keep | Keep refusal available | None | inferred from code |
| Download · Cancel | Stop transfer | 5 | Y | — | Keep | Progress dialog otherwise blocks exit | None | inferred from code |
| Update verified · Install | Open Android installer | 5 | Y | — | Keep | Separate verified handoff | None | inferred from code |
| Update verified · Later | Dismiss without launching installer | 5 | Y | — | Keep | Retains control after download | None | inferred from code |

**inferred from code.** Updater counts follow the manual check when a newer release is found and Android already permits this source. Add one Tempo tap for Open settings when required and allow for variable system actions. An automatic offer skips the first three taps and their scroll. Android owns final installation. These dialogs do not render in the preview.

## Evidence index

The [local capture folder](screens/ux-360/) holds **290 PNGs** at 360 × 800. Prefixes match inventory headings. Extra images show lower scroll positions, hidden options and state changes. `31-*` covers all 23 named templates and Design my own. `19/20/21-replay-1…5` cover all five panels of each period. Repeated records use representative rows. Chrome's date/time and select menus are browser renderings. Android system surfaces and native updater dialogs were inspected in source only. The repo ignores `docs/screens/`, so these links work in this workspace and the measurements remain in the document for a fresh checkout.

| Capture range | What to compare |
|---|---|
| 01–17 | [Home](screens/ux-360/01-home.png) and [lower section](screens/ux-360/01-home-2.png), [visit menu](screens/ux-360/12-recent-menu.png), [edit warning](screens/ux-360/11-edit.png), [Calendar](screens/ux-360/15-calendar.png) and [visit list](screens/ux-360/15-calendar-2.png) |
| 18–27 | [Month chart](screens/ux-360/18-month.png), [Replay export](screens/ux-360/21-replay-5.png), [Passport](screens/ux-360/25-passport.png) |
| 28–46 | [Training days](screens/ux-360/28-days.png), [library](screens/ux-360/30-library.png), [day swap](screens/ux-360/35-swap.png), [reminders](screens/ux-360/42-reminders.png), [validation](screens/ux-360/45-warning.png) |
| 47–66 | [Demo backup](screens/ux-360/47-demo-backup.png), [personal backup](screens/ux-360/56-backup.png), [radius](screens/ux-360/62-radius-2.png), [November with December plan](screens/ux-360/64-november.png) |
| 67–91 · simulated | [Pinned Settings](screens/ux-360/68-pinned.png), [status](screens/ux-360/69-status.png), [forecast](screens/ux-360/77-adaptive-2.png), [widgets](screens/ux-360/79-widget-buttons.png), [blocked reminders](screens/ux-360/81-blocked.png), [retry](screens/ux-360/86-retry.png) |
| 92–112 · simulated | [Sign-in](screens/ux-360/106-welcome.png), [copy choice](screens/ux-360/92-guest-copy.png), [account](screens/ux-360/97-account.png), [verification](screens/ux-360/104-inbox.png), [first restore](screens/ux-360/105-sync.png) |
| 113–130 | [Streak destination](screens/ux-360/113-streak-target.png), [radius menu](screens/ux-360/114-radius-menu.png), [timing](screens/ux-360/116-timing-menu.png), [saved day off](screens/ux-360/118-saved-rest.png), [missed date after save](screens/ux-360/127-logged.png), [two visits](screens/ux-360/128-multiple.png). 119–124 are simulated. |
| 131–143 | [Setup report](#why-tempo-may-ask-for-the-gym-again) uses simulated snapshots 131–139. [Six-day library](screens/ux-360/140-six-day.png), [quiet hours](screens/ux-360/142-quiet.png), [goal choices](screens/ux-360/143-goal-six.png) use demo data. |

### Source checks at e9afe48

- [Web routes and forms](../web/app.js) — Home at 220, setup and Settings at 288–316, visit editor at 355, schedule at 401, diagnostics at 449, gym form at 483, action routing from 631. [CSS](../web/app.css) hides the Home month grid at 740 px and below. [Motion](../web/motion.js) controls menus.
- [Features](../web/features.js), [builder](../web/builder.js), [welcome](../web/welcome.js), [split library](../web/splits.js), [accounts](../web/accounts.js) and [core](../web/core.js) cover conditional rows, editors, demo data and backup validation.
- Under [Android sources](../src/main/java/app/tempo/gym/), `MainActivity.java` bridges save at 265, backup at 274, widget pinning at 310 and permissions at 324. `Store.java` lines 24–79 and `FenceReceiver.java` lines 32–41 establish pin status. `Adaptive.java` controls windows. `AccountData.java`, `Accounts.java` and `Cloud.java` distinguish on-device profiles from sync.
- `Companion.java` and `Training.java` govern eligibility, channels, test notices and panels. `UpdateUi.java` from line 54, `UpdateJob.java` and [the Wi-Fi label](../src/main/res/values/strings.xml) establish manual checks, prompts and installer handoff. No real account action, release check, build, push or deployment was performed.
