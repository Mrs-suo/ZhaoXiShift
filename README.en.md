<div align="center">

# ZhaoXiShift · 朝夕班表

[简体中文](README.md) · **English**

**Set your rotation once. Wake up to the right alarm for each shift.**

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-157058) ![Version 0.21](https://img.shields.io/badge/version-0.21-296B89) ![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7256BA) ![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-206B54)

</div>

ZhaoXiShift is an offline Android calendar for rotating shifts. Save a repeating pattern, adjust individual dates and set multiple alarms per shift. No account or location access is required.

**New in 0.21** · On OPPO, Alarm Guard is enabled by default. Turn it off in Alarms → Alarm status. A foreground notification stays active while a shift alarm, snooze or self-test is pending and may increase battery use. Android exact alarms handle wake-up. When the process can run, the guard checks overdue reminders against the current schedule and avoids duplicates. Allow background activity and retest after upgrades and reboots. Force-stop, vendor freezing and permission limits can still delay or prevent alerts.

**New in 0.20** · Export offline alarm diagnostics as text. OPPO devices now recheck whether to show fallback controls when the lock state changes during an alarm.

| Month and shift progress | Shift alarms | Home screen widgets |
| :---: | :---: | :---: |
| [![Month and shift progress](docs/screenshots/month.png)](docs/screenshots/month.png) | [![Shift alarms](docs/screenshots/alarms.png)](docs/screenshots/alarms.png) | [![Home screen widgets](docs/screenshots/widgets.png)](docs/screenshots/widgets.png) |

Captured on a Xiaomi phone with sample schedules and simulated times. The widgets are shown in the preview screen. Tap any screenshot to open the full image.

<details>
<summary><strong>View 15 more screenshots</strong></summary>

### Calendar and widgets

| Week and time left | Day off and next shift | Widgets in dark mode |
| :---: | :---: | :---: |
| [![Week and time left](docs/screenshots/week-dark.png)](docs/screenshots/week-dark.png) | [![Day off and next shift](docs/screenshots/rest.png)](docs/screenshots/rest.png) | [![Widgets in dark mode](docs/screenshots/widgets-dark.png)](docs/screenshots/widgets-dark.png) |

### Templates and shift changes

| Five-day blocks | Custom rotation | Single-day override |
| :---: | :---: | :---: |
| [![Five-day blocks](docs/screenshots/cycle.png)](docs/screenshots/cycle.png) | [![Custom rotation](docs/screenshots/custom-dark.png)](docs/screenshots/custom-dark.png) | [![Single-day override](docs/screenshots/swap.png)](docs/screenshots/swap.png) |

### Alarm controls

| New alarm | Quick time editor | Skip or disable |
| :---: | :---: | :---: |
| [![New alarm](docs/screenshots/editor-dark.png)](docs/screenshots/editor-dark.png) | [![Quick time editor](docs/screenshots/quick.png)](docs/screenshots/quick.png) | [![Skip or disable](docs/screenshots/skip-dark.png)](docs/screenshots/skip-dark.png) |

### Dismiss and snooze

| Swipe to delete | Ring and snooze | Ringing in dark mode |
| :---: | :---: | :---: |
| [![Swipe to delete](docs/screenshots/delete.png)](docs/screenshots/delete.png) | [![Ring and snooze](docs/screenshots/ring.png)](docs/screenshots/ring.png) | [![Ringing in dark mode](docs/screenshots/ring-dark.png)](docs/screenshots/ring-dark.png) |

### Notes, settings and diagnostics

| Daily notes | Hours and appearance | Alarm diagnostics |
| :---: | :---: | :---: |
| [![Daily notes](docs/screenshots/note-dark.png)](docs/screenshots/note-dark.png) | [![Hours and appearance](docs/screenshots/settings.png)](docs/screenshots/settings.png) | [![Alarm diagnostics](docs/screenshots/guide-dark.png)](docs/screenshots/guide-dark.png) |

</details>

## Quick start

The app interface is in Simplified Chinese. The menu labels below match the screenshots.

1. **Pick a template.** Choose 五天交替 (alternating five-day blocks) or 自定义周期 (custom rotation). To change an existing schedule, open 我的 → 周期排班.
2. **Place today in the rotation.** Tap the corresponding day and check the preview before applying. If you have three consecutive days off, select the correct one.
3. **Set fixed alarms for each shift.** Open 闹钟. For example, set 06:20 and 06:40 for morning shifts and 13:00 for afternoon shifts. Only the matching group rings. Days off stay quiet.
4. **Test with the screen locked.** Under 闹钟 → 闹钟运行状态, review notifications, exact alarms and full-screen access. Tap 开始自检, confirm and lock the screen. The test is scheduled for about 60 seconds later, lasts up to 15 seconds and never snoozes.

## Rotation rules

### Alternating five-day blocks

Choose whether the first day of the current block is a morning or afternoon shift. Only that first day alternates. Here is an example starting with an afternoon shift.

| Block | Day 1 | Day 2 | Day 3 | Day 4 | Day 5 |
| --- | --- | --- | --- | --- | --- |
| Current | Afternoon | Full day | Off | Off | Off |
| Next | Morning | Full day | Off | Off | Off |

Default hours are 07:00–14:00 for mornings, 14:00–22:00 for afternoons and 00:00–24:00 for full days. Edit them in 我的 → 工作时间. The built-in template counts down to a 09:00 handover on the morning after a default full-day shift. The calendar still marks that day as off and no work alarms ring.

### Custom rotations

Tap a shift for each successive day. For example, **Morning → Afternoon → Off → Off** repeats from Morning on day five. Save multiple named templates, each with its own start date. Tap today's selected cell again to edit or remove that day.

| Action | Result |
| --- | --- |
| Select Full day → Off → Off | Only full-day alarms appear. Morning and afternoon alarms are saved and paused. |
| Switch back to a template with mornings | Morning alarms return with their previous on/off settings. |
| Override one date | Later dates keep their positions. An override cannot trigger a group hidden by the current template. |
| Change working hours | Shift times and countdowns change. Fixed alarms keep their times. |
| Switch templates | The schedule and alarms update. Dated overrides and notes stay in place. |

## Feature guide

### Calendar and widgets

- Swipe between months or weeks. Tap 收起为周历 to collapse the month. Select a date to change a shift, restore its original assignment or write a note.
- See Chinese lunar dates, holidays and solar terms. Start weeks on Monday or Sunday. Today's detail panel counts down to the start or end of work in seconds.
- Long-press the home screen to add a month (4×4), week (4×2) or two-week (4×3) widget. The two-week view covers this week and next. Use the top-right control to switch views independently. Resize for more detail. Actual dimensions depend on the launcher.
- The app calculates sunrise and sunset for Beijing offline, without location access. Turn off 按北京日出日落切换 under 我的 to follow the system theme. Alarms use the phone's local time.

### Alarms and snoozing

ZhaoXiShift schedules its own alarms through Android and plays the system's default alarm sound. It does not add entries to the phone's Clock app.

- **Edit or delete.** Tap a time for quick edits. Use 更多设置 to change the group or note. Swipe left and confirm to delete.
- **Skip or disable.** Toggle an alarm off to skip just its next occurrence or disable the repeating alarm.
- **Dismiss.** Swipe up anywhere on the lower half of the ringing screen and release at the check mark. The notification also has a Stop action.
- **Snooze.** Tap 10 分钟后提醒 for a ten-minute snooze. If unanswered, an alarm stops after 30 seconds and schedules one automatic retry ten minutes later. Retries are dropped if they cross midnight, the original alarm is no longer valid or another alarm conflicts.

**Alarm diagnostics** · Open 我的 → 闹钟诊断 or use the link below initial schedule setup. No schedule is required. Run the 60-second test twice, once in another app and once with the screen off. Each test rings for up to 15 seconds without a retry. Export a TXT report after both tests. Review it before sharing. It includes the device model, system build, permissions, alarm volume and trigger times, excluding schedules and notes. The latest 100 events stay on the device until cleared or replaced. Verify sound and banner visibility yourself.

**OPPO** · Check banners, lock-screen notifications and full-screen access. Test once in another app and once with the screen off. If audio plays alone, optionally allow display over other apps. Without alarm screen focus, the app can show a control card after 4.5 seconds while unlocked or retry opening the alarm screen while locked with full-screen access. Check banners visually. Revoke overlay access in system settings at any time.

> Lock-screen display and background delivery depend on permissions and battery settings. The status page includes guidance for Xiaomi, Redmi, vivo and iQOO. After a force stop, reopen the app and check the next alarm. Repeat the lock-screen test after a device or system change.

### Data and backups

No account is required. Data stays on the device. Use 我的 → 导出备份 to export a readable JSON file containing templates, shift times, overrides, notes and alarm settings. Keep this file private.

**Restoring a backup replaces the current plan and reschedules alarms.** Export your current data first, then use 我的 → 恢复备份. Version 0.17 reads older backups. Use 0.17 or a later compatible version for backups with custom templates. Check permissions again on a new device.

## Build from source

Use JDK 17, Android SDK Platform 35 and Build Tools 35.0.0. Set `ANDROID_HOME` or define `sdk.dir` in `local.properties`. This repository includes Gradle Wrapper 8.10.2. Run the following from the repository root.

**Windows · PowerShell**

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

**macOS / Linux**

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

- The app ID is `cn.banxu`. The debug APK is normally under `build/outputs/apk/debug/`.
- On Windows, project paths containing non-ASCII characters redirect output to `banxu-build/<path-hash>/` under the Gradle user home. Pass `-PbanxuOutput=C:/AndroidBuild/ZhaoXiShift` to choose a fixed output directory.
- Install with `adb install -r <path-to-apk>`. Updates require the same signing key as the installed build. Signing keys are excluded from the repository. Export your data before changing signing keys.

## Code map

| Area | Source |
| --- | --- |
| Rotations, alarm matching and backups | [Plan.kt](src/main/java/cn/banxu/Plan.kt) · [CustomCycle.kt](src/main/java/cn/banxu/CustomCycle.kt) |
| Calendar, shift card and theme | [Calendar.kt](src/main/java/cn/banxu/Calendar.kt) · [ShiftSummary.kt](src/main/java/cn/banxu/ShiftSummary.kt) · [DayTheme.kt](src/main/java/cn/banxu/DayTheme.kt) · [Sun.kt](src/main/java/cn/banxu/Sun.kt) |
| Alarm UI, scheduling and ringing | [AlarmList.kt](src/main/java/cn/banxu/AlarmList.kt) · [AlarmEditor.kt](src/main/java/cn/banxu/AlarmEditor.kt) · [Clock.kt](src/main/java/cn/banxu/Clock.kt) · [RingFace.kt](src/main/java/cn/banxu/RingFace.kt) |
| Permissions and diagnostics | [AlarmGuide.kt](src/main/java/cn/banxu/AlarmGuide.kt) · [AlarmHealth.kt](src/main/java/cn/banxu/AlarmHealth.kt) · [AlarmStatus.kt](src/main/java/cn/banxu/AlarmStatus.kt) |
| Home screen widgets | [Desk.kt](src/main/java/cn/banxu/Desk.kt) · [WidgetPeriod.kt](src/main/java/cn/banxu/WidgetPeriod.kt) · [WidgetGrid.kt](src/main/java/cn/banxu/WidgetGrid.kt) |
| Unit tests | [RulesTest.kt](src/test/java/cn/banxu/RulesTest.kt) |

## Reporting issues

Include the device model, Android and vendor OS versions, app version, steps to reproduce and expected behavior. For alarm issues, include the shift and scheduled time. For widget issues, include the launcher and widget size. Remove personal notes and identifiers from screenshots. Do not attach a full backup.

## Credits and licensing

Lunar dates use [lunar-java](src/main/assets/lunar-license.txt) by 6tail under the MIT license. Sunrise and sunset calculations follow the [NOAA approximation](https://gml.noaa.gov/grad/solcalc/solareqns.PDF). The repository does not currently specify a license for ZhaoXiShift itself.
