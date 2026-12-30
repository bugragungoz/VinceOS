# App and dialer review, 30 December 2026

Vince and the dialer patches, read line by line. The fixes are on branch `claude/stoic-knuth-98uvr1`, not merged. Unit tests, lint and both workflows pass. **Nothing here was tested on the phone.** The bugs were found by reading our code and the Android source. The version number is unchanged.

The APK from the workflow is unsigned: sign it on the owner's computer first.

## Fixed

| Bug | Fix | Check on the phone |
|---|---|---|
| A switch that was dragged instead of tapped moved, but did nothing | A drag now does the same as a tap | Drag a switch, leave the page and return: it stays |
| **Fraud guard:** after a failed first check an app that could already read SMS was ignored from then on | The next check looks at it again | Install an app that asks for SMS and allow it in Android: access is taken back and a notification comes |
| **Fraud guard:** SMS set to "empty data" was undone | An app that only gets empty data is left alone | Permission manager, SMS with empty data for an app: still so after a restart |
| **Fraud guard:** denying one of several SMS permissions took the app off the allowed list, and the guard then removed the rest | The app stays on the list while it can still read SMS | Deny one SMS permission of an allowed app: the others stay |
| **App lock:** after one app could not be covered three times, the next app was not locked either | Failures count per app. Turning the screen on or off starts again | Open several locked apps in a row, also after the screen was off: each one asks |
| **App lock:** the "lock again" choice stayed usable when its page was hidden | The dialog closes with the page | Open it, press home, return: PIN first |
| **Battery protection:** when Shizuqu stopped in the middle, the original state of the app was lost | It is kept until the change is confirmed, and the repair after a start finishes it | Restrict an app, stop Shizuqu, start it again, choose Normal: the original state is back |
| With Shizuqu stopped, a watcher that still ran did not get new settings | It gets them directly | Stop Shizuqu, add an app to the app lock, open the app |
| With Shizuqu stopped, charging info did not start | It starts with the permission of a system app | Turn it on, stop Shizuqu, plug in the charger, wait half a minute |
| The security job kept the phone awake for 5 seconds each time | It ends at once if the watcher is running | Nothing to see |
| Speeding up apps showed "compiling" forever if it could not start or was ended | Shows that it did not finish | Hard to cause. A normal run must still end with "Done." |
| A security warning came when a root certificate was **removed**, or when no SMS app was set | Warns only about more certificates or another SMS app | Remove a certificate you added: no warning |
| Scrolled text ran under the clock, and the keyboard could cover the field being edited | The page ends at the system bars and at the keyboard | Call filter: scroll, then tap the lowest text field |
| Turning the phone cleared a typed number and "show system apps" | Both are kept. The scroll position too, except on pages that load their list later. The API key is left out on purpose | Type a number in the call filter and turn the phone |
| Number lookup and "Apps that can install APKs" read files on the main thread | Read in the background | Both open without a pause |
| A screen reader read only "Details", "Remove" or "Open" in lists | The button also says the name of its row | TalkBack on the security page |
| The sliders in the charging dialog were too low to hit well | 48 dp high | Move both sliders |
| Two unclear Turkish texts: "kapat" could mean the call or the notification, and buttons "open" instead of "work" | Reworded | Read them: fraud guard notification, hidden features without Shizuqu |
| **Dialer:** an error while adding "Look up" could have stopped the notification of an incoming call, or closed the call log | The button is left out and the error goes to the log | Get a call from an unknown number: notification with "Look up". Call log: "Look up number" |

Most important to try: app lock with several apps, fraud guard with a new app, an incoming call.

## Read, nothing found

Exported components and their permissions, `PendingIntent` flags, predictive back, the foreground service type, receivers and cursors, the smali patches.

## Ideas, not built

- Hide locked apps in the recent apps view. Their last picture is visible there.
- Ask before the fraud guard takes SMS from an app the owner has just made the default SMS app.
- A button to the notification settings when the fraud guard is on but its notifications are off.
- A regular job that restarts the watcher when only the three-finger screenshot is on.
- Load the contact names in the dialer settings in the background.
- Leave more of Vince's settings out of the transfer to a new phone.

Known limits: stopping Shizuqu or clearing Vince's data ends the app lock. The idle Bluetooth switch cannot see wristbands that only use Bluetooth LE.
