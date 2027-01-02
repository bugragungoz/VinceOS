# Changelog

## 6.15.2

- System files: a line of the comparison that Vince does not understand is reported and no longer skipped.
- Sleep mode: where the clock is set back in autumn, a night that ended in the repeated hour could begin again.

## 6.15.1

- System files: with 400 differences or more, no file is counted as a Google app. The list of differences ends there, so a foreign file after it could have been missed.

## 6.15.0

- System files: Google apps that were flashed after the ROM are counted on their own and no longer reported as foreign. This needs an app with Google's signature and the exact places NikGapps Core writes to. Changed files, programs, start scripts and files with special rights are always reported.

## 6.14.1

- Sleep mode: a radio that the phone could not turn on again, for example right after a start, is tried again every five minutes. Before, it stayed off.

## 6.14.0

- Sleep mode: turns Wi-Fi, Bluetooth, location or mobile data off at a time you choose, and in the morning on again. Only what was on comes back, and it waits for the end of a call.
- Hotspot devices: shows who is connected, and blocks a device. Blocking was not tried with a real device yet.
- Several sounds at once: a video does not stop the music of another app.

## 6.13.1

- Phone check: the page is read only once when a scan begins or ends, not with every step of the scan.

## 6.13.0

- Phone check: warns when the engine that shows web pages inside apps lacks the security fixes of eight weeks or more, and says so if its version cannot be read.
- Phone check: one button checks the system files and then looks for malware. The state of the antivirus is on the page too.
- Check of the system files: also compares the vendor part of the ROM, as far as Android lets it read. Before, a change there was not noticed.

## 6.12.6

Found by reading all of the code once more:

- Antivirus: a list whose signature was cut off, for example by an empty battery, is fetched again. Before, every later download was refused and no scan could run.
- Antivirus: a file that was deleted after a scan was cut off is no longer reported again when the scan goes on.
- Problem report: passwords and network names with spaces, and whole cookies, are taken out.
- Fraud guard: when an app that may no longer be a default app loses that place, an allowed app gets it instead of nobody. Old errors are gone once the guard is off.
- Phone check: a warning counts as seen only if the page was really open.
- Battery protection: no app is stopped any more when the phone is used again in that moment.
- The camera and microphone switches are those of the phone, not of a private space.

## 6.12.5

- After a data wipe the phone no longer has two camera apps. Aperture is now one of the system parts that are off unless they are turned on. It stays on if there is no other camera.

## 6.12.4

- App lock: a locked app asks again after the screen was off. Soon after every start Android stopped telling Vince about the screen, so an app opened once stayed open until the next restart. The three-finger screenshot could stop working for the same reason.
- The text of the USB block was wrong. It stops devices that are plugged into the phone, not a cable to a computer.

## 6.12.3

- Widget: a shorter word for a scan without files, so that it fits.

## 6.12.2

- Antivirus: a scan that could not read the files says so for as long as it is the last one, on the page and in the widget. Before, it counted as clean after a while.
- A changed system file is also reported if the page was left during the check.
- Fraud guard: allowing two accesses of an app right after each other no longer takes the second one back, and a change that Android refuses no longer leaves the app on the list.
- Antivirus: a file that could not be deleted stays in the list, whatever its name.

## 6.12.1

- Old version checks and a needless layer in the clock widget removed. Nothing looks or works differently.

## 6.12

- New icon
- Included apps: VLC and LocalSend

## 6.11.1

- App permissions: if Android refuses a change, the fraud guard no longer keeps the app on its list.

## 6.11

- Before a restore Vince shows what the backup holds: protection that is on, apps with rules, apps without internet, locked apps and blocked numbers.

## 6.10.4

- Antivirus: a new app is checked at once, also while Shizuku is not running.

## 6.10.3

- Other apps cannot draw over the pages of Vince and the app lock.

## 6.10.2

- Phone check: an empty proxy or DNS server is not shown as "null".

## 6.10.1

- Phone check: a root certificate that cannot be read no longer hides the others.

## 6.10

- Phone check: shows a proxy for the whole phone and removes it on request, shows a proxy of the connected network, and names a private DNS server other than the one Vince offers. The daily check warns when a proxy for the whole phone or such a server is new.

## 6.9

- Phone check: root certificates are told apart by their SHA-256, so one that takes the place of another is noticed too. The warning and the page show their names.

## 6.8.3

- Backup: the date of the last backup is also kept when the page is closed while the file is written.

## 6.8.2

- Fraud guard: Shizuqu no longer restarts again and again when Android keeps the permission of an app, a VPN that could not be ended is named on the main page, and the page shows the right state after an app lost Shizuqu.
- The phone check reports a new root certificate also when the check before it could not read them.
- Antivirus: a slow server no longer holds up every scan, and Stop also works while the lists are fetched.
- Backup: works with well over a hundred apps, also when it is restored, and its result stays when the phone is turned. A restore keeps your own DNS server and animation speed when the backup has the switch off.
- A problem report also leaves out the names of files in an app's own folder.
- The dialogs for the charging info and the backup password scroll with the largest text, the clock widget shows the next alarm in the new time zone, a typed lookup address stays when the phone is turned, and a screen reader names the buttons of the scan plan.

## 6.8.1

- The fraud guard sees apps with unusual package names ("com.a.") and switches off notification listeners whose class name ends in a space. Both slipped past it before.
- It also covers the VPN that Android itself runs for an app. That one worked with the guard on and is now ended within a second.
- Antivirus: a file with a broken name no longer ends the scan, the size limit holds for a file that grows while it is read, and new apps are also checked after the clock was set back.
- Number lookup: a badly built page no longer keeps the processor busy, and a very long company name is cut.

## 6.8

- The fraud guard also covers Shizuqu: an app you did not choose loses the access as soon as it is allowed there, and you get a notification. The page shows every app that has it, parts of the ROM included.

## 6.7.2

- The weekly check of the system files tries again if it could not finish. Before, it waited another week.
- A restore names the website for number lookups when the backup brings another one.
- The buttons of the backup and the problem report fit with the largest text.

## 6.7.1

- A restore no longer gives an app a permission when the backup says "empty data" but the phone had refused it.
- A fraud guard that is on keeps its own lists during a restore. The result names the apps the backup would have allowed.
- The check of the system files also sees files that are closed to it, by name.
- A problem report also leaves out local numbers with spaces, card numbers, tokens and short IPv6 addresses.

## 6.7

- The phone check compares every system file with the signed list in the ROM: once a week, or when you tap "Check". It names the files that were changed, added or removed.

## 6.6

- Backup: the settings go into one file, encrypted with your password. A restore never gives an app a permission, never turns off the fraud guard, the app lock or the nightly scan, and skips apps signed by someone else than before.
- First steps: five things to do on a new phone, on the main page until they are done or hidden.
- Problem report: the crashes of the last 14 days, and a file to report them without numbers, addresses, e-mail and file names. Vince sends nothing by itself.

## 6.5

- The switch for Material Files covers folders too.
- The automatic lookup of callers skips the numbers you always allow and short service numbers.

## 6.4

- Unknown callers can be looked up while the phone rings. Off until you turn it on in the call filter. The call screen shows the answer when you tap "Who is it?"
- Two widgets: a clock with the date and the next alarm, and the power mode, antivirus and free space of the phone
- Green icon

## 6.3

- Number lookup asks the website whose address you enter in the call filter. No site is built in any more.
- Apps pick and save files with Material Files. A switch on the page of the bundled apps goes back to the picker of Android.

## 6.2

- A switch that cannot be changed right now looks like it, on or off.
- Large text stays inside the buttons, and text fields have an outline.

## 6.1

- Material 3 look like the system settings: lists of rounded segments, large titles, a back button, symbols in the colours of the wallpaper, switches with a check mark.
- New icon: the sun over a valley, which is also a V.
- The antivirus refuses a list that is older than the app, or one kind of list under the name of another.
- The second address of the malware lists works again.
- The service that runs as shell answers only Vince and the shell itself.
- Needs Android 14.

## 6.0

- The colours follow the wallpaper, like the rest of the system.
- Quick settings and Hidden features are one page, More settings, with only what is hard to reach otherwise.
- The security page lists an app only if it looks like malware. The list of apps with risky permissions is gone, because the fraud guard and the permission manager show the same.
- The fraud guard now also warns about new root certificates and apps signed with the system key. This was a separate switch.
- Removed: the list of apps that may install others (part of the fraud guard), the button that compiles apps (the ROM does it by itself) and Hail (Vince freezes apps itself).

## 5.3

- Light theme: the clock and icons in the status bar can be read again.
- Large text: the names of the power modes shrink instead of being cut off.
- Fraud guard: its switch shows the real state while the page is loading.

## 5.2

- Battery protection has the same look as the other pages, and its levels are easier to tell apart.
- Hidden features: the buttons no longer touch the text above them. Descriptions are written in one style everywhere.

## 5.1

- An automatic scan that takes longer than Android allows goes on from the same file a little later. Before, the rest waited for the next night and was cut off again.
- App lock no longer covers a call that was running before its service started.
- The three-finger screenshot comes back by itself if its service ended.

## 5.0

- The nightly scan no longer ends when an app is installed or updated while it runs.
- The page of an incoming call over the lock screen can be allowed again after it was refused in Android's settings.
- Frozen apps keep their access when the fraud guard is switched on, and its page shows them.
- Without Shizuqu a refused change no longer leaves the app on the allowed list of the fraud guard.
- A tap on several notices of the fraud guard at once opens its page and keeps them. Before, it opened the first page and removed them all.
- The question behind a notice of the fraud guard stays when the phone is turned.
- The fraud guard asks Android about fewer apps when it looks for access to all files.
- Large text: the names of the power modes and long button texts are no longer cut off.

## 4.9

- New page for apps with calls: shows what voice and video calls miss and gives it in one step.
- A tap on a notice of the fraud guard asks about that app, instead of opening the long list. Screen reading and device administrators still need the list.

## 4.8

- The freeze page says when Hail freezes an app again by itself.

## 4.7

- Apps can be frozen and unfrozen in Vince. Hail shares the same state and adds groups and automatic freezing.

## 4.6

- The fraud guard was blind for minutes after a private space was set up or many apps were installed at once.

## 4.5

- The fraud guard takes back access to all files from apps you did not allow.
- If the background helper of Vince dies, it is back within seconds instead of up to 15 minutes. The guard, the app lock and the three-finger screenshot depend on it.
- The background helper uses about 14 MB less memory.
- The page of the fraud guard no longer loses an error when another check succeeds.

## 4.4

- The fraud guard stops VPN apps you did not allow.

## 4.3

- The fraud guard gives the phone, SMS and home role back to the app that had it, unless you allow the new one.

## 4.2

- The fraud guard also takes back drawing over other apps, foreign keyboards, seeing which app is open, installing apps and device administrator, unless you allow the app. Its page also leads to Android's private space, a separately encrypted area for a banking app.

## 4.1

- The helper process ends after a minute without work and frees about 40 MB.
- System parts: AT command forwarding, which does not work in this ROM, is turned off.

## 4.0

- Antivirus inside Vince, in place of the Hypatia app: checks new apps at once and everything at a time and interval you choose.
- It also knows spyware and banking trojans by name and signing certificate, not only by hash.
- Shizuqu, SD Maid and the other apps are part of the ROM. Vince opens them and no longer installs anything, so the APK shrank from 87 MB to 0.5 MB.

## 3.2

- App lock: a failed attempt on one app no longer leaves the next one open.
- Fraud guard: a failed first check is repeated, and the "empty data" choice for SMS stays.
- Dragging a switch works like tapping it.
- Battery protection keeps the original setting of an app if Shizuqu stops halfway.
- Text no longer runs under the status bar.
- Phone app: an error in the lookup button cannot stop the call notification.

## 3.1

- The fraud guard also covers notifications and the screen (accessibility), parts of the ROM included.
- Shizuqu 13.7.0 replaces Shizuku 13.6.0.
- After an update only one watcher keeps running.

## 3.0

- Fraud guard for SMS: only chosen apps can read it. Copying of SMS codes was removed.
- Internet access has its own page with one switch per app.
- Shorter home screen; quick settings and bundled apps moved to their own pages.
- "Who used the camera, microphone, location" opens again.
- The old Qualcomm network page is turned off, it crashed the phone service.

## 2.3

- System parts page: eSIM, mobile TV, equalizer and other parts can be turned off.
- Vince and the phone app are system apps and survive a data wipe.
- Fixes from a code review: app lock with several visible tasks, file access of apps, one lookup per number.

## 2.2

- Ad-blocking DNS goes back to the server the user had set.
- The recordings shortcut works without the Files app.

## 2.1

- Security page, permission manager with empty data, vibration strength.
- Warning when a new app gets risky permissions.

## 2.0

- English and Turkish, call filter and number lookup, app lock, battery protection.
