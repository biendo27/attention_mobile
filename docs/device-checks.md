# Checks before a device release

Use a test phone and a disposable goal. Record the device model, OS, app versions, commit and observed result for each run. Do not publish screenshots containing personal activity. Passing simulator and host tests leaves these checks open.

## Both platforms

- [ ] Start without permissions or network access. Save a goal, complete it, edit it again, switch languages and restart the app. Check light, dark and system appearance with large text, a narrow phone, rotation, screen reader labels and the keyboard. Check the sun drag and the tap and stepper alternative. Confirm Start, Pause and Stop stay above the tabs.
- [ ] Add the home widget. Confirm private mode hides the goal. Disable it with a disposable goal, start once, reopen and pause. Resume after a reboot. Test both compact and expanded widget sizes. Check automatic break, stop confirmation, local midnight, time zone changes and editing an overnight schedule with the wheels and the keyboard.
- [ ] Open a selected app from the launcher, a notification and a link. Check prompt only, then add an overlapping active block. Verify one intervention. Check always allow, one 15-minute pass, expiry while in the app, manual revocation and the end of a session while a schedule still applies.
- [ ] Select budget apps, grant usage and notifications separately, then test 80% and 100% reminders. Check delayed delivery, no duplicate alerts, the day boundary and seven-day totals. Distinguish missing activity from a measured zero.
- [ ] With private mode on, open the system app switcher from Today and the goal editor. Check for exposed text. Revoke each permission, restore it and check status. Delete history during an active session. Verify the goal and recorded focus totals clear, and later focus time accumulates from the new boundary.
- [ ] In the filtered viewer, check current mobile layouts for YouTube, Facebook and Instagram. Test search, direct messages, regular videos, home feeds, short-video links, back navigation, offline errors and external redirects. Record unsupported routes instead of assuming coverage from browser tests.

## Android hardware

Use a device with a working Android System WebView. Start with Accessibility, Usage Access and notifications off. Enable each from Attention and read the system disclosure.

- [ ] Confirm the service stops when disabled, including on an open overlay. Verify the launcher, dialer, Settings and emergency calls remain usable without placing a call. Check split screen, lock, unlock, battery saver and the device vendor's background restrictions.
- [ ] Choose Continue this time. Move inside the same app, then quickly switch away and back. Check a new prompt, no duplicate overlays and no overlay above unrelated apps.
- [ ] Leave experimental filtering off, then enable it with consent. On each supported app verify recognizable short-video and feed screens, search, messaging, comments and an unrecognized layout. Record missed screens and false positives with the app version.
- [ ] Check the selected usage interval across screen lock and overlapping activities. Change selection and confirm the measurement window restarts. Verify widget updates after changing the time or rebooting.

## Signed iPhone

Follow the [signing setup](development.md#iphone). Test on hardware with the shared App Group and Family Controls capabilities. The simulator intentionally marks Screen Time unavailable.

- [ ] Confirm the app, widget, activity monitor, report, shield configuration and shield action are installed together. Check the widget reads the same local goal as the host and the focus link never grants temporary access.
- [ ] Request individual authorization. Test denial, approval, revocation and reauthorization. Save individual apps with the native picker. Confirm unsupported category and website selections leave existing rules unchanged.
- [ ] Test a whole-app shield with Attention closed. Check focus, pause, resume with under 15 minutes left, overnight windows, temporary passes, expiry callbacks and device restart. Confirm the shield explains how to return to Attention, including the manual route on older OS versions.
- [ ] Confirm the shield never displays a private or expired goal. Verify unavailable monitoring is visible after a schedule registration error and protection recovers after reducing schedules.
- [ ] Compare the day and week report extension against Screen Time for the selected apps. Check the threshold callbacks and notifications without opening Attention. OS-owned activity can still be visible after clearing Attention history.
