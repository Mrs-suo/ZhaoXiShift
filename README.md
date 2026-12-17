# 朝夕班表 · ZhaoXiShift

一款为轮班作息设计的 Android 日历。选好本轮首日和今天的位置，预览十天班表后即可生成。无需注册，排班、闹钟和备注保存在手机本地。

## 排班规则

每五天一轮，首日的上午班和下午班交替出现。下面的例子从下午班开始。

| 轮次 | 第一天 | 第二天 | 第三天 | 第四天 | 第五天 |
| --- | --- | --- | --- | --- | --- |
| 第一轮 | 下午班 | 全天班 | 休息 | 休息 | 休息 |
| 第二轮 | 上午班 | 全天班 | 休息 | 休息 | 休息 |

默认上午班 07:00–14:00，下午班 14:00–22:00，全天班 00:00–24:00。班次时间可调整，临时调班只影响当天。

- 在月历或周历中查看班次、倒计时和每日备注，桌面小组件显示近期安排。
- 上午班、下午班、全天班分别设置多个固定闹钟。只有当天对应组会响，休息日不响。
- 按北京日出日落离线切换明暗主题，也可跟随系统。支持手动导出和恢复本地备份。

## 闹钟使用

朝夕班表通过 Android AlarmManager 独立调度，使用系统默认闹钟音，闹钟列表由应用管理。请在「闹钟 → 闹钟运行状态」检查精确闹钟、通知和锁屏权限。小米、Redmi、vivo 和 iQOO 用户还可查看对应的后台设置指引。

- 在响铃页下半屏任意位置上滑，看到对勾后松手停止。请避开系统导航手势区域。
- 正式闹钟无人处理时，响铃 30 秒后停止，默认 10 分钟后补响一次。
- 首次使用建议点「开始自检」，确认后熄屏。60 秒后试响，最长 15 秒，不补响。厂商后台限制可能影响响铃，强行停止应用后请重新打开并核对下次响铃时间。

## 本地构建

当前版本 0.14，应用 ID 为 `cn.banxu`，支持 Android 8.0 及以上。准备 JDK 17、Android SDK Platform 35 和 Build Tools 35.0.0。设置 ANDROID_HOME 或在 local.properties 中指定 sdk.dir。项目包含 Gradle 8.10.2 Wrapper。

Windows PowerShell

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

macOS / Linux

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

默认 APK 位于 `build/outputs/apk/debug/`。Windows 项目路径含中文时，输出改到 Gradle 用户目录的 `banxu-build/<路径哈希>/` 下。可通过 `-PbanxuOutput=C:/AndroidBuild/ZhaoXiShift` 指定输出目录。

仓库不包含签名密钥。覆盖安装需要与旧版本相同的签名，换机器构建前请先备份数据。

## 代码导航

| 模块 | 入口 |
| --- | --- |
| 排班、倒计时与备份 | [Plan.kt](src/main/java/cn/banxu/Plan.kt) |
| 日历与桌面小组件 | [Calendar.kt](src/main/java/cn/banxu/Calendar.kt)、[Desk.kt](src/main/java/cn/banxu/Desk.kt) |
| 闹钟调度、响铃与自检 | [Clock.kt](src/main/java/cn/banxu/Clock.kt)、[RingFace.kt](src/main/java/cn/banxu/RingFace.kt)、[AlarmHealth.kt](src/main/java/cn/banxu/AlarmHealth.kt) |
| 排班和闹钟规则测试 | [RulesTest.kt](src/test/java/cn/banxu/RulesTest.kt) |

农历计算使用 lunar-java，许可文本见 [lunar-license.txt](src/main/assets/lunar-license.txt)。日出日落计算参考 [NOAA 太阳位置公式](https://gml.noaa.gov/grad/solcalc/solareqns.PDF)。
