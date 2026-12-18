<div align="center">

# 朝夕班表 · ZhaoXiShift

**简体中文** · [English](README.en.md)

**排好一轮班，只让当天的闹钟响。**

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-157058) ![Version 0.21](https://img.shields.io/badge/version-0.21-296B89) ![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7256BA) ![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-206B54)

</div>

朝夕班表是一款离线 Android 轮班日历。按顺序排好一个周期，临时换班只改当天。每种班次可以设置多个闹钟，休息日自动静音。无需注册或定位。

**0.21 更新** · OPPO 默认开启「闹钟守护」，在「闹钟 → 闹钟运行状态」可关闭。工作闹钟、补响或自检待触发时会显示常驻通知，可能增加耗电。系统精确闹钟负责唤醒，守护服务在进程可运行时核对到期提醒，按当前班表跳过休息日、停用或已响过的闹钟。请允许后台活动，并在换机、重启或升级后测试。系统强停、厂商冻结或权限限制仍可能导致延迟或漏响。

**0.20 更新** · 新增离线闹钟诊断和 TXT 报告。OPPO 响铃期间会跟踪锁屏状态变化，切换后重新判断是否需要兼容提醒。

| 月历与班次进度 | 分组闹钟 | 三种桌面组件 |
| :---: | :---: | :---: |
| [![月历与班次进度](docs/screenshots/month.png)](docs/screenshots/month.png) | [![分组闹钟](docs/screenshots/alarms.png)](docs/screenshots/alarms.png) | [![三种桌面组件](docs/screenshots/widgets.png)](docs/screenshots/widgets.png) |

以下为小米真机截图，使用演示班表和示例时间。桌面组件在预览页中展示。点击图片可查看原图。

<details>
<summary><strong>展开其余 15 张截图</strong></summary>

### 日历与桌面组件

| 周历与下班倒计时 | 休息日与下一班 | 深色桌面组件 |
| :---: | :---: | :---: |
| [![周历与下班倒计时](docs/screenshots/week-dark.png)](docs/screenshots/week-dark.png) | [![休息日与下一班](docs/screenshots/rest.png)](docs/screenshots/rest.png) | [![深色桌面组件](docs/screenshots/widgets-dark.png)](docs/screenshots/widgets-dark.png) |

### 周期模板与调班

| 五天交替 | 自定义周期 | 临时调班 |
| :---: | :---: | :---: |
| [![五天交替](docs/screenshots/cycle.png)](docs/screenshots/cycle.png) | [![自定义周期](docs/screenshots/custom-dark.png)](docs/screenshots/custom-dark.png) | [![临时调班](docs/screenshots/swap.png)](docs/screenshots/swap.png) |

### 添加、修改与跳过闹钟

| 添加闹钟 | 快速修改时间 | 跳过一次或关闭 |
| :---: | :---: | :---: |
| [![添加闹钟](docs/screenshots/editor-dark.png)](docs/screenshots/editor-dark.png) | [![快速修改时间](docs/screenshots/quick.png)](docs/screenshots/quick.png) | [![跳过一次或关闭](docs/screenshots/skip-dark.png)](docs/screenshots/skip-dark.png) |

### 删除与响铃操作

| 左滑删除 | 响铃与稍后提醒 | 深色响铃页 |
| :---: | :---: | :---: |
| [![左滑删除](docs/screenshots/delete.png)](docs/screenshots/delete.png) | [![响铃与稍后提醒](docs/screenshots/ring.png)](docs/screenshots/ring.png) | [![深色响铃页](docs/screenshots/ring-dark.png)](docs/screenshots/ring-dark.png) |

### 备注、设置与自检

| 每日备注 | 工时与外观 | 权限与后台自检 |
| :---: | :---: | :---: |
| [![每日备注](docs/screenshots/note-dark.png)](docs/screenshots/note-dark.png) | [![工时与外观](docs/screenshots/settings.png)](docs/screenshots/settings.png) | [![权限与后台自检](docs/screenshots/guide-dark.png)](docs/screenshots/guide-dark.png) |

</details>

## 第一次使用

1. **选模板。** 在「周期排班」选择「五天交替」或「自定义周期」。已经有班表时，从「我的 → 周期排班」进入。
2. **对齐今天。** 点选今天在本轮里的位置，核对预览再生成。连续休三天时，要分清今天是第几个休息日。
3. **按班次设闹钟。** 在「闹钟」里给每个工作班次添加一个或多个固定时间。例如上午班设 06:20 和 06:40，下午班设 13:00。休息日三个分组都不响。
4. **做一次锁屏自检。** 打开「闹钟 → 闹钟运行状态」，检查通知、精确闹钟、全屏提醒等权限。点「开始自检」并确认后熄屏。系统将在约 60 秒后试响，最长 15 秒，不补响。

## 排班规则

### 五天交替

选定本轮第一天是上午班还是下午班。只有第一天在下一轮切换，其余四天相同。以下从下午班开始。

| 轮次 | 第 1 天 | 第 2 天 | 第 3 天 | 第 4 天 | 第 5 天 |
| --- | --- | --- | --- | --- | --- |
| 本轮 | 下午班 | 全天班 | 休息 | 休息 | 休息 |
| 下一轮 | 上午班 | 全天班 | 休息 | 休息 | 休息 |

默认工时为上午班 07:00–14:00、下午班 14:00–22:00、全天班 00:00–24:00，可在「我的 → 工作时间」修改。五天模板默认把全天班后的交接倒计时算到次日 09:00。当天仍显示「休息」，不触发工作闹钟。

### 自定义周期

按顺序点班次，一次添加一天。比如「上午班 → 下午班 → 休息 → 休息」，第 5 天会回到上午班。可以保存多套命名模板，每套分别记录起算日期。点选今天后，再点同一格可修改或删除这一天。

| 你做的操作 | 班表和闹钟如何变化 |
| --- | --- |
| 切到「全天班 → 休息 → 休息」 | 只显示全天班闹钟，上午班和下午班闹钟保留并暂停 |
| 切回包含上午班的模板 | 原来的上午班闹钟按各自开关恢复 |
| 只调某一天的班 | 仅覆盖该日，后面的循环不顺延。调到模板外的班次也不会唤醒隐藏分组 |
| 修改工作时间 | 更新班次时段和倒计时，固定闹钟时间保持不变 |
| 切换模板 | 重新计算周期和提醒，保留按日期记录的备注与临时调班 |

## 功能指南

### 日历与桌面

- 左右滑动翻月或翻周，点「收起为周历」切换视图。点日期可临时调班、恢复周期班次或写备注。
- 日历显示农历、节日和节气，可选周一或周日作为每周第一天。当日详情逐秒显示距上班或下班的时间。
- 长按桌面添加组件。月历建议 4×4，周历 4×2，双周历 4×3。双周历显示本周和下周。点右上角切换视图，各组件独立记忆。空间不足时先保留日期和班次，放大可查看更多信息。
- 默认按北京日出日落离线切换明暗主题，无需定位。关闭「我的 → 按北京日出日落切换」后跟随系统。闹钟按手机本地时间运行。

### 闹钟与补响

朝夕班表使用 Android 精确闹钟调度和系统默认闹钟音。闹钟由应用管理，不写入手机自带时钟的闹钟列表。

- **修改或删除**　点时间快速编辑，点「更多设置」可改分组和备注。左滑后点删除并确认。
- **临时关闭**　关掉单条闹钟时，可选仅跳过下一次或关闭整个重复闹钟。
- **停止**　在响铃页下半屏任意位置上滑，看到对勾后松手。也可以点通知里的「停止」。
- **稍后提醒**　点「10 分钟后提醒」可手动补响。正式闹钟 30 秒无人处理会停止，默认 10 分钟后自动补响一次。跨日、原闹钟失效或与其他闹钟时间冲突时会取消补响。

**闹钟诊断**　打开「我的 → 闹钟诊断」。首次安装也可在周期排班页底部直接进入，无需创建班表。先检查权限，分两次运行 60 秒自检，分别切到其他应用和熄屏。每次最多响 15 秒，不补响。完成后选择「导出诊断报告」保存 TXT。请在分享前核对内容，报告包含设备型号、系统版本、权限、音量与触发时间，不含班表和备注。最近 100 条事件在本机滚动保存，可随时清空。检测到播放器启动或窗口创建，仍需本人确认听到声音或看见横幅。

**OPPO 自检**　进入「闹钟 → 闹钟运行状态」，检查「上班闹钟」的横幅、锁屏通知及系统全屏提醒。分别在使用其他应用和熄屏时自检。仍只响不弹时，可手动授权「兼容悬浮窗」。授权后，若响铃页没有获得焦点，解锁时约 4.5 秒后会尝试显示操作卡，锁屏时有全屏权限才会重试唤起页面。系统横幅是否出现需要目视确认。可在系统设置中撤销悬浮窗权限。

> 锁屏显示和后台调度受系统权限及省电策略影响。小米、Redmi、vivo 和 iQOO 可在「闹钟运行状态」查看对应设置指引。强行停止应用后，请重新打开并核对下次响铃时间。换机或系统升级后建议重新自检。

### 数据与备份

无需注册，数据保存在手机本地。通过「我的 → 导出备份」保存 JSON，包含模板、工作时间、临时调班、备注和闹钟等数据。备份文件可直接阅读，请妥善保管。

**恢复备份会覆盖当前班表并重新安排闹钟。** 恢复前请先导出当前数据。0.17 支持读取旧版备份，包含自定义模板的新备份请用 0.17 或更高兼容版本恢复。系统授权需在新手机上重新检查。

## 从源码构建

准备 JDK 17、Android SDK Platform 35 和 Build Tools 35.0.0。设置 `ANDROID_HOME`，或在 `local.properties` 中配置 `sdk.dir`。项目自带 Gradle Wrapper 8.10.2。在仓库根目录执行以下命令。

**Windows · PowerShell**

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

**macOS / Linux**

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

- 应用 ID 为 `cn.banxu`，调试 APK 通常位于 `build/outputs/apk/debug/`。
- Windows 项目路径含中文等非 ASCII 字符时，输出位于 Gradle 用户目录的 `banxu-build/<路径哈希>/`。可追加 `-PbanxuOutput=C:/AndroidBuild/ZhaoXiShift` 指定固定输出目录。
- 用 `adb install -r <APK路径>` 安装。覆盖升级要求签名一致，仓库不包含签名密钥。更换签名前请先导出数据。

## 代码导航

| 功能 | 源码 |
| --- | --- |
| 周期、闹钟匹配和备份 | [Plan.kt](src/main/java/cn/banxu/Plan.kt) · [CustomCycle.kt](src/main/java/cn/banxu/CustomCycle.kt) |
| 日历、班次卡与主题 | [Calendar.kt](src/main/java/cn/banxu/Calendar.kt) · [ShiftSummary.kt](src/main/java/cn/banxu/ShiftSummary.kt) · [DayTheme.kt](src/main/java/cn/banxu/DayTheme.kt) · [Sun.kt](src/main/java/cn/banxu/Sun.kt) |
| 闹钟列表、调度和响铃 | [AlarmList.kt](src/main/java/cn/banxu/AlarmList.kt) · [AlarmEditor.kt](src/main/java/cn/banxu/AlarmEditor.kt) · [Clock.kt](src/main/java/cn/banxu/Clock.kt) · [RingFace.kt](src/main/java/cn/banxu/RingFace.kt) |
| 权限引导和自检 | [AlarmGuide.kt](src/main/java/cn/banxu/AlarmGuide.kt) · [AlarmHealth.kt](src/main/java/cn/banxu/AlarmHealth.kt) · [AlarmStatus.kt](src/main/java/cn/banxu/AlarmStatus.kt) |
| 桌面组件 | [Desk.kt](src/main/java/cn/banxu/Desk.kt) · [WidgetPeriod.kt](src/main/java/cn/banxu/WidgetPeriod.kt) · [WidgetGrid.kt](src/main/java/cn/banxu/WidgetGrid.kt) |
| 规则测试 | [RulesTest.kt](src/test/java/cn/banxu/RulesTest.kt) |

## 问题反馈

请提供机型、Android 与厂商系统版本、应用版本、复现步骤和预期结果。闹钟问题请注明班次及预计响铃时间，组件问题请注明桌面启动器和组件尺寸。截图请遮挡个人备注和设备标识，不要附上完整备份。

## 致谢与许可

农历计算使用 6tail 的 [lunar-java（MIT 许可）](src/main/assets/lunar-license.txt)。日出日落计算参考 [NOAA 近似公式](https://gml.noaa.gov/grad/solcalc/solareqns.PDF)。朝夕班表项目本身暂未指定开源许可证。
