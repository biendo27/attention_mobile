# Attention for Android and iPhone

Pick one thing to finish today. Start a focus session from the home screen or the app. Choose which apps deserve a pause before you open them.

[Development and Gitflow](development.md) · [Device checks](device-checks.md)

## Your first session

1. Open **Hôm nay** and tap **Đặt một mục tiêu**. Tap the gear on any tab to open **Cài đặt**. Choose **English** and pick a light, dark or system appearance.
2. Tap **Bắt đầu tập trung** to start immediately. To adjust an idle session, drag the sun around the arc in five-minute steps, or tap the clock or **25 / 5 phút** to choose a preset or enter exact focus and break lengths. Pause keeps the remaining time. Stop asks before ending a session. Finishing a session starts a break automatically.
3. Add the Attention widget from the system widget picker. Tap its focus control on Android or the widget on iPhone to start an idle timer. Starting twice preserves the running session. The Android widget adapts to its size on Android 12 and newer.
4. Tap the leaf in the header or choose **Insights** for today or the last seven local calendar days. Tap a day in the chart for its value. On narrow screens with large text the week uses one row per day. The timer strip on other tabs takes you back to Today. The daily goal resets at local midnight. Focus time excludes breaks and paused intervals.

The timer and goal work offline without signing in or granting activity access. Vietnamese is the default. Private previews are on by default. To see the goal on the widget or an opening prompt, change the privacy toggle in Settings.

## Choose how to intervene

Use **Protect** to choose apps and turn on protection. Grant the corresponding system permission when ready. The switch alone cannot enable monitoring. The first matching rule wins.

| Rule | Result |
| --- | --- |
| Always allow | No prompt or block for that app |
| Emergency access | Permit one app for 15 minutes. Revoke temporary passes from Protect. |
| Block during focus or a schedule | Shield during an active, unpaused focus session or a daily window. Windows use local time and may cross midnight. |
| Prompt before opening | Pause on opening, including outside a focus session. |

In **Daily schedule**, add a window using a preset. Tap a time and scroll the hours and minutes separately, or switch to the keyboard for 24-hour entry. Confirm the time, then save the window. The back arrow returns to the draft. The close button discards it. Tap an existing window to edit or remove it.

Android offers **Continue this time** for a prompt. During a block, go home or request emergency access. The optional experimental Android filter can also cover recognized feeds or short videos in selected YouTube, Facebook and Instagram apps. It requires separate consent and respects exceptions. Detection depends on each app's interface and can miss or misidentify a screen.

On iPhone, Screen Time shields an entire selected app. Choose individual apps in the system picker. To continue, open Attention and request temporary access under **Protect**. Where supported, a secondary shield button opens the request flow. Protected sessions and schedules use a 15-minute minimum.

Both apps offer an optional filtered web viewer in Protect. The viewer hides common feed, related-video and short-video elements while keeping search and messaging routes available where supported by the site. Sites change and may limit embedded browsing or sign-in. The filter only affects pages opened inside this viewer.

## Budget and privacy

- In **Insights**, enable usage tracking, grant activity access and select apps for one combined daily budget. The default is 60 minutes. Allow notifications for reminders at 80% and 100%. Delivery depends on OS scheduling. The budget is a reminder and does not itself block an app.
- Android uses Usage Access for system events. It calculates selected foreground intervals on the device, counting overlaps once. A new selection or tracking period starts a new measurement window. A dot on the baseline means no measurement was available. A short flat bar indicates a measured zero. The dashed line shows your daily budget.
- Android Accessibility displays prompts for selected apps. After one-time continuation it checks window changes across apps until you leave. It checks interface IDs for supported selected screens only when experimental filtering is enabled. Attention does not record screen contents.
- On iPhone, Screen Time stores opaque selections locally. A Device Activity report extension displays activity. The main app does not copy those usage samples into focus history.
- The app stores settings, the current goal, timer and recent focus totals on this device. There is no Attention account, analytics service or sync with Chrome. The optional viewer contacts the websites you open and their resource providers. Those sites have their own privacy practices.
- **Settings → Delete history** removes the current goal and recorded focus time. It preserves preferences, selections and an active timer. It restarts the Android usage window. OS records remain under system control and can still appear in iPhone reports. Revoke permissions through system settings at any time.
