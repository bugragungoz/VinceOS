# Night report: Vince, 31 December 2026

Branch `claude/night-app`, not merged. All Java files were read. Vince is now 5.0 (versionCode 27). Unit tests, lint and the release build pass. **Not tested on the phone.** The APK of the workflow is unsigned: sign it on the owner's computer.

## Fixed

| Failing case | Fix | Check on the phone |
|---|---|---|
| The nightly scan runs and an app is installed or updated. Android restarts the small "new app" job, and its stop signal ended the full scan too: "Stopped before the end", files not checked | Every scan has its own stop signal | Start a scan in the antivirus, install two small apps one after the other: the scan goes on to the end |
| A scan that takes longer than Android allows a job (about 10 minutes) was started again from the beginning, each time with the same end | It is not repeated after a timeout. The next one comes at the chosen time | Nothing to see |
| An app installed while the clock was ahead kept later apps from being checked right after installing | The time of the last look is never in the future | Nothing to see |
| The page of an incoming call was turned off in Android's settings. "Apps with calls" said it was allowed again, but nothing changed, because Android stores this for the app id | Written for the app id too, as Android's settings do ([source](https://github.com/LineageOS/android_packages_apps_Settings/blob/lineage-23.2/src/com/android/settings/spa/app/specialaccess/UseFullScreenIntent.kt)) | Settings, special access, full screen notifications: turn a chat app off. Vince, apps with calls: it is missing. Give it: on in Settings again |
| A frozen app with SMS, notification, keyboard or VPN access. Android does not list its services, so switching the guard on did not put it on the list and its access was taken | Whoever has the access is listed, frozen or not | Freeze an app that reads notifications, switch the guard off and on, unfreeze it: access is still there |
| Access allowed in Vince while Shizuqu was stopped: the change failed, but the app stayed on the list of the guard and could have got the access later without a notice | The list goes back when nothing was changed | Stop Shizuqu, try to allow "draw over other apps", start Shizuqu: the fraud guard does not show the app as allowed |
| After an update with a new kind of access, allowing one app before the guard had its first list would have made a list with only this app | Nothing is written before the first list exists | Nothing to see |
| The question behind a notice disappeared when the phone was turned, also while the page was still reading | It stays until it is answered | Tap a notice, turn the phone |
| Registration for package events failed half way: every new try listened once more | Each step is done once | Nothing to see |
| The check for access to all files started one command per installed app, at least every 15 minutes | Only apps that have the permission in their manifest are asked | The page of the fraud guard opens faster |
| The security job could not read the root certificates once: the next run reported old ones as new | An unreadable count is not compared | Nothing to see |
| Any app could send Vince the "phone has started" message and make it scan | Only the system can | After a restart: guard and scan plan work as before |
| The page for freezing apps loaded names on the main thread and could show an app in both lists for a moment | Loaded in the background, shown once | Page opens without a pause |

## Texts and accessibility

- Every text has a Turkish version with the same placeholders, none is unused. Two were reworded.
- The three power modes shrink to fit instead of being cut off, and buttons at the end of a row grow with the text. Check: largest font size, first page and the call filter.
- Card titles are headings for a screen reader, so TalkBack can jump between them. The page of battery protection has a name.

## Lint

29 warnings are left and none points at a bug: calls to hidden Android interfaces (needed), `commit` where the value must be on disk before the next step, English plurals for counts that are never one, newer build tools, and the lock screen that must not be resized. Alarms: Vince checks `canScheduleExactAlarms` first.

## New tests

Quick settings and the check for access to all files run in a real shell against a stand-in for Android's commands. Also new: power modes, hidden features, names of call screens, security commands. What needs Android classes (activities, jobs, the watcher itself) has no tests.

## Suspicions, not changed

- **App lock and a running call.** The lock learns about calls from events. If the watcher starts in the middle of a call, it may cover the call screen of a chat app once. Check: start a call, end the watcher with `pkill -f vince.hub:watcher` in a shell, wait a minute.
- **Names of call screens.** Any screen with "CallActivity" in its name is never locked, also one like `RecallActivity`. Harmless so far, but it is a way around the lock for such an app.
- **Dialogs** other than the question of the guard close when the phone is turned. Nothing is lost.
- The accessibility list is read and written in two steps. A service that is allowed exactly in between could be switched off again. It would have to happen within a few milliseconds.

## Ideas for the owner

Both were built in 5.1, and so was the first suspicion above.

- Restart the watcher regularly also when only the three-finger screenshot is on. Today only a failure right at the start is repeated.
- Continue a full scan that ran out of time instead of waiting for the next night.
