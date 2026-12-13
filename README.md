# BVClockAlarm · 哔哩闹钟

[![](https://img.shields.io/badge/powered_by-dsh-4D6BFE?style=flat-square&logo=deepseek&logoColor=white)](https://github.com/deepseek-ai/deepseek-harness)

> **AI 生成声明**
>
> 本项目由 AI（大语言模型）辅助生成，使用模型 **deepseek-v4.1-flash**，生成日期 **2026-12-12**。
> **代码未经人工完整审查，使用前请自行审阅。**
> 本项目不隶属于哔哩哔哩（bilibili），也未获得其授权；所有接口均来自公开可访问的 Web 接口，请自行评估合规风险。

一个能「用 B 站视频的声音叫醒你」的闹钟 App。设定闹钟时填入 BV 号（或直接粘贴分享链接），到点就用 ExoPlayer 在线流式播放该视频的音频流。

UI 风格参考 MIUI 12/13 的设计语言（大圆角卡片、超大轻量时间字、胶囊开关、spring 动效），配色使用通用 Material 蓝 / Material You 动态取色，**不包含任何小米/MIUI 官方素材、图标或商标**。

---

## 目录

- [为什么做这个](#为什么做这个)
- [功能特性](#功能特性)
- [界面预览](#界面预览)
- [技术栈](#技术栈)
- [工程结构](#工程结构)
- [架构说明](#架构说明)
  - [分层与依赖方向](#分层与依赖方向)
  - [数据模型](#数据模型)
  - [闹钟调度链路](#闹钟调度链路)
  - [响铃链路](#响铃链路)
  - [权限门禁状态机](#权限门禁状态机)
  - [关键接口约定](#关键接口约定)
- [权限清单](#权限清单)
- [构建与运行](#构建与运行)
- [接口配置集中位置](#接口配置集中位置)
- [UI 设计规范](#ui-设计规范)
- [代码约定](#代码约定)
- [已知问题与风险](#已知问题与风险)
- [常见问题](#常见问题)
- [开源](#开源)
- [免责声明](#免责声明)

---

## 为什么做这个

系统闹钟的铃声只有那几种，听久了必然免疫。而 B 站上恰好有大量适合起床的内容——UP 主的整活音频、喜欢的歌、某段让你清醒的台词。

于是这个 App 只做一件事：**把「闹钟响铃」这件事的音频源，交给你自己填的一个 BV 号。**

设计上有三条硬约束：

1. **不整段下载**。响铃时用 ExoPlayer 直连 CDN 流式播放，不为了一分钟的铃声存几十 MB 文件，也不受版权下载争议牵连。
2. **到点必须响**。任何环节失败（无网络、解析超时、CDN 403、接口风控）都自动降级为系统默认铃声，绝不允许「到点静默」。
3. **不碰账号**。全程免登录请求公开接口，不要求、不存储任何 B 站凭据。

---

## 功能特性

### 闹钟管理

- 新建 / 编辑 / 删除 / 启停闹钟：时间滚轮、重复规则（周一~周日或单次）、标签、铃声、贪睡分钟数、振动、音量渐强
- 列表按时间排序（`hour ASC, minute ASC, created_at ASC`），卡片内显示**下一次响铃倒计时**（文案是分钟粒度，故按 30 秒节拍刷新，不做每秒重组）
- 重复规则用位掩码表达，支持「工作日」「周末」「每天」等快捷组合
- Room 持久化；监听 `BOOT_COMPLETED`、`MY_PACKAGE_REPLACED`、时区变更等七类系统广播，开机与升级后自动恢复全部已启用闹钟
- 单次闹钟响过一轮后标记为「已响过」，不会在下次开机时被误重新激活

### BV 号铃声（核心）

- 支持直接输入 BV 号，也支持**粘贴完整分享链接或分享文案**，自动提取 BV 号（大小写不敏感、容忍前后缀文字、识别 `b23.tv` 短链）
- 通过 B 站公开接口解析音频流：`x/web-interface/view`（视频信息）+ `x/player/playurl`（音频流地址）
- 响铃时用 **ExoPlayer 在线流式播放**，不整段下载
- 保存前校验 BV 号并**回显视频标题**（标题一并落库，列表与编辑页无需联网即可展示）
- 解析结果带有效期缓存（真实有效期取自直链的 `deadline=` 参数，约 2 小时；预留 2 分钟安全边界），过期后自动重新解析一次
- 主直链失败时自动切换到 `backupUrls` 里的备用 CDN 地址
- 失败自动降级为系统默认闹钟铃声，并在响铃界面提示原因

### 响铃体验

- 全屏响铃界面，锁屏可显示（`WAKE_LOCK` + `USE_FULL_SCREEN_INTENT` 全屏通知）
- 前台服务保活，音频循环播放，**音量渐强**（40 步 × 500ms，约 20 秒从静音推到满音量，可开关）
- 通知栏提供「贪睡」「关闭」两个快捷动作，无需解锁即可操作
- 响铃界面深色渐变背景 + 超大时间数字 + 底部两枚大圆角按钮

### 首次启动权限门禁

- 首次启动显示全屏「权限说明页」，逐条列出通知 / 精确闹钟 / 忽略电池优化三项权限及用途
- 「同意并继续」进入主界面；「不同意」会 toast 提示并**保持阻断**，主界面不可进入
- 门禁页**不在导航图内**，是根 Composable 的条件渲染，主界面根本没有「被导航到」的入口，杜绝后门绕过
- 同意状态由 DataStore 持久化；若检测到权限在系统设置中被撤销，下次启动重新弹出说明页
- 权限**逐项按需申请**，说明页只做先行告知，不会一次性弹全部系统授权框

### 关于页

- 独立路由，MIUI 风格分组卡片
- App 图标与名称、版本号（`BuildConfig.VERSION_NAME`）、功能简介、开源地址、LICENSE 说明
- 显著展示 AI 生成声明
- 「已知问题与风险」折叠区，说明 B 站接口变动 / 风控可能导致铃声解析失败

---

## 界面预览

工程未附带截图（开发环境无真机/模拟器）。四个核心界面按代码实现描述如下：

| 界面 | 布局要点 |
| --- | --- |
| 闹钟列表 | 顶部标题栏 + 右上角设置入口；主体 `LazyColumn`，每项一张 20dp 圆角卡片：左侧 56sp 轻量时间字、右侧 52×32dp 胶囊开关，卡片底部一行小字显示重复规则 / 标签 / 倒计时；点击卡片进编辑页，长按弹删除确认框；右下角悬浮加号新建。缺权限时列表上方会出现对应横幅 |
| 添加/编辑 | 顶部 5 行可见的时间滚轮（每行 44dp，上下渐隐遮罩），下方三张卡片：① 详情卡（标签、重复、贪睡、振动、音量渐强，每行一个设置项）；② 铃声卡（BV 号输入框 + 校验按钮 + 视频标题回显，支持粘贴整段分享文案）；③ 底部操作区（保存 / 删除闹钟） |
| 响铃 | 全屏三段深色竖向渐变（`#1B2430` @0f → `#12161C` @0.55f → `#07090C` @1f），84sp 超大时间数字带极缓脉冲呼吸（`rememberInfiniteTransition` + `RepeatMode.Reverse`，不用 spring 因为无限循环曲线无法收敛），下方显示标签与 BV 标题；底部两枚 64dp 高的大圆角按钮（贪睡为半透明白 `#1FFFFFFF`、关闭为响铃专用蓝 `#2E7CF6`）。贪睡分钟数为 0 时只显示「关闭」一个按钮 |
| 权限说明 | 可滚动单列：顶部图标 + 标题 + 副标题，下接三张权限卡片（通知 / 精确闹钟 / 忽略电池优化），每张带图标、名称、通俗说明，并显示已授予状态，点击直达对应系统设置页；再往下是小字脚注、可选的「不同意」强化提示条（图标 + 红字，紧贴在按钮上方形成视觉阻断），最后是「同意并继续」主按钮与「不同意」次按钮 |

所有动效统一走 spring 曲线：卡片按压缩放到 0.98、开关滑块位移、滚轮吸附、按钮按压缩放，均无生硬跳变。

---

## 技术栈

| 分类 | 选型 |
| --- | --- |
| 语言 | Kotlin 1.9.24 |
| UI | Jetpack Compose（BOM 2024.06.00 → UI 1.6.8）+ Material 3 |
| 架构 | 单模块 MVVM，分层 `ui / data / alarm / bilibili / permission / core` |
| 持久化 | Room 2.6.1（KSP）、DataStore Preferences 1.1.1 |
| 播放 | Media3 / ExoPlayer 1.3.1 |
| 网络 | OkHttp 4.12.0 + kotlinx.serialization 1.6.3 |
| 协程 | kotlinx-coroutines 1.8.1 |
| Lifecycle | 2.7.0（**必须与 Compose 1.6.x 配对**，见下方说明） |
| 构建 | AGP 8.4.2、Gradle 8.7、KSP 1.9.24-1.0.20、JDK 17 |
| 兼容 | minSdk 26（Android 8.0），targetSdk / compileSdk 34（Android 14） |

### 为什么选这些

完整的依赖声明以 `app/build.gradle.kts` 为准，这里只记录选型理由：

| 依赖 | 选择理由 |
| --- | --- |
| Media3 / ExoPlayer | 闹钟场景需要自己掌控播放器生命周期、换源与音量渐变；ExoPlayer 能直接播 DASH 音频流并暴露音量接口，比 `MediaPlayer` 可控 |
| Room + KSP | 闹钟数据要按时间排序查询并对外发 `Flow`，Room 的响应式查询省掉手写观察者。KSP 比 kapt 编译快 |
| DataStore | 权限同意标记、BV 音频缓存都是小体量键值，不值得为它开第二张 Room 表 |
| OkHttp + kotlinx.serialization | 接口调用需要自定义 `User-Agent` / `Referer` / 超时 / 重定向控制，裸 OkHttp 最直接；序列化用 kotlinx 避免引入反射 |
| Navigation Compose | 只有四个页面，用不上更重的方案 |

**Lifecycle 必须锁在 2.7.0，不能升到 2.8.x。** 2.8.0 起 `LocalLifecycleOwner` 从 `androidx.compose.ui.platform` 迁到了 `androidx.lifecycle.compose`，并且由 lifecycle 自己 provide；但那个 provide 依赖 Compose UI 1.7+ 的组合机制。本项目用 BOM 2024.06.00（UI 1.6.8），两者混用时这个 CompositionLocal 没有任何人提供，`collectAsStateWithLifecycle()` 在首次组合读取它时直接抛 `IllegalStateException: CompositionLocal LocalLifecycleOwner not present`，表现为一启动就闪退。要么把 Compose 整体升到 1.7.x（会连带 material3 升级与 API 变化），要么把 lifecycle 保持在 2.7.0——本项目选后者，并在三处源码里用 Compose 自带的 `androidx.compose.ui.platform.LocalLifecycleOwner`。

`coreLibraryDesugaring` 严格来说不是必需的：`java.time` 整个包在 API 26（Android 8.0）已原生提供，本项目用到的 `LocalTime.of` / `LocalDate.plusDays` / `Instant.ofEpochMilli` / `atZone` / `DateTimeFormatter` 都在其中。之所以仍然开启，是作为一层低成本保险——将来若为了兼容更低版本而调低 `minSdk`，或在时间计算里用上 `java.time` 的新增方法（如 `LocalDate.now(Clock)`），不需要再回来改构建脚本。去掉它不会导致当前代码编译失败。

**没有引入任何第三方 B 站 SDK**，所有接口调用都是裸 OkHttp + 手写 DTO。

---

## 工程结构

```
BVClockAlarm/
├── app/
│   ├── build.gradle.kts                 # 模块配置、依赖、签名（环境变量驱动）
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml      # 权限、四大组件、前台服务类型
│       │   ├── java/com/tyfayw/bvclockalarm/
│       │   │   ├── BvClockApplication.kt    # 进程入口，装配 AppContainer
│       │   │   ├── MainActivity.kt          # 单 Activity，计算门禁状态
│       │   │   ├── core/                    # 纯逻辑（时间计算 / BV 提取）+ 依赖容器
│       │   │   ├── data/                    # Room + Repository
│       │   │   ├── alarm/                   # 调度、接收器、响铃服务、播放器
│       │   │   ├── bilibili/                # 接口配置、网络、解析、缓存
│       │   │   ├── permission/              # 权限检测与跳转
│       │   │   └── ui/                      # Compose 全部界面
│       │   └── res/
│       │       ├── values/              # strings / colors / themes
│       │       ├── drawable/            # 自适应图标前景
│       │       ├── mipmap-anydpi-v26/   # 自适应图标
│       │       └── xml/                 # 备份与数据提取规则
│       └── test/java/com/tyfayw/bvclockalarm/core/   # 纯逻辑单元测试
├── gradle/wrapper/                      # Gradle 8.7 wrapper
├── build.gradle.kts                     # 根插件声明
├── settings.gradle.kts                  # 仓库配置、模块声明
├── gradle.properties                    # JVM 参数、AndroidX 开关
├── LICENSE                              # MIT（人类撰写，AI 未改动）
└── README.md
```

### 各包职责

主源码共 91 个 Kotlin 文件，**全部在 300 行以内**（当前最大 294 行）。之前超限的三个文件已按职责拆分：

- `alarm/AlarmAudioPlayer.kt` 曾达 416 行 → 系统铃声的播放与降级拆到 `alarm/FallbackRingtonePlayer.kt`
- `alarm/RingingService.kt` 曾达 407 行 → 通知构造拆到 `alarm/RingingNotificationBuilder.kt`，BV 音频解析拆到 `alarm/BvRingtoneLoader.kt`
- `bilibili/BilibiliApiClient.kt` 曾达 333 行 → 短链跟随拆到 `bilibili/BilibiliRedirectFollower.kt`，`JsonObject` 安全取值拆到 `bilibili/JsonExt.kt`

| 包 | 职责 |
| --- | --- |
| `com.tyfayw.bvclockalarm`（根） | `Application` 装配依赖、`Activity` 计算门禁状态 |
| `core/` | `AlarmTimeCalculator`（下次触发 / 贪睡）、`BvIdExtractor`（BV 号与短链提取）、`TimeFormatter`（倒计时 / 重复规则文案）、`ApiResult`、`GateState`、`AppContainer` 与 ViewModel 工厂 |
| `data/db/` | `AlarmEntity`、`RepeatDaysMask`、`AlarmDao`、`AlarmDatabase` |
| `data/repository/` | `AlarmRepositoryImpl`、`SettingsRepositoryImpl` |
| `data/`（接口） | `AlarmRepository`、`SettingsRepository` 契约 |
| `alarm/` | 调度器、`AlarmReceiver`、`BootReceiver`、`RingingService`、`AlarmAudioPlayer`、通知渠道、唤醒锁、振动、响铃会话与命令 |
| `bilibili/` | `BilibiliConfig`、`BilibiliApiClient`、`BilibiliRedirectFollower`、`JsonExt`、DTO、响应映射、`BvResolver`、音频缓存 |
| `permission/` | `PermissionChecker` 接口与实现 |
| `ui/`（根） | `AppRoot`（门禁分流）、`MainNavigationHost` |
| `ui/theme/` | 颜色、尺寸、排版、主题 |
| `ui/components/` | 卡片、按钮、开关、设置行、滚轮选择器 |
| `ui/list/` | 列表页、卡片、ViewModel、删除对话框 |
| `ui/edit/` | 编辑页、滚轮卡片、重复/贪睡面板、铃声卡片、ViewModel |
| `ui/ring/` | 响铃页、按钮组、ViewModel |
| `ui/gate/` | 权限说明页与卡片 |
| `ui/settings/` | 设置页、权限分组、顶栏 |
| `ui/about/` | 关于页、头部卡片、信息分组、风险折叠区 |
| `ui/navigation/` | 路由常量与构造器 |

---

## 架构说明

### 分层与依赖方向

单模块 MVVM，依赖严格单向，下层不知道上层的存在：

```
        ui/  ──────────────►  alarm/  ──────►  data/  ──────►  Room / DataStore
         │                      │
         │                      ▼
         └──────────────►  bilibili/  ─────────►  OkHttp
                                │
                                ▼
                             core/  （纯 Kotlin，无 Android 依赖）
```

- `core/` 里真正无 Android 依赖的是三个纯逻辑文件：`AlarmTimeCalculator`、`BvIdExtractor`、`ApiResult`（外加 `GateState`）。`TimeFormatter` 取字符串资源、`DefaultAppContainer` 取 `Context`、`ViewModelFactory` 依赖 `androidx.lifecycle`，这三个属于装配层与格式化层，放在 `core/` 是为了就近。纯逻辑那部分能被 JVM 单元测试直接覆盖，测试目录 `src/test/java/.../core/` 也正是这么做的
- `ui/` 只依赖 `data/` 的接口与 `core/` 的工具，不直接碰 Room 与 OkHttp
- `alarm/` 与 `bilibili/` 互不依赖，由 `ui/` 与 `Application` 层的容器装配
- 所有跨层对象通过 `AppContainer` 注入，ViewModel 用 `ViewModelFactory` 拿依赖；业务类自身不持有全局可变状态。仅有两处进程内单例：`AppContainer.instance`（Application 装配）与 `AlarmDatabase.create()`（复用同一连接池），均为 `@Volatile` + 双重检查锁

`AppContainer` 是唯一装配点：

```kotlin
interface AppContainer {
    val alarmRepository: AlarmRepository
    val settingsRepository: SettingsRepository
    val bvResolver: BvResolver
    val bvAudioCache: BvAudioCache
    val alarmScheduler: AlarmScheduler
    val permissionChecker: PermissionChecker
    val systemCapabilityReader: SystemCapabilityReader
}
```

### 数据模型

`alarms` 表（`AlarmEntity`，`@PrimaryKey(autoGenerate = true)`）：

| 字段 | 列名 | 类型 | 说明 |
| --- | --- | --- | --- |
| `id` | `id` | Long | 自增主键，未入库时为 `0L`（`ID_UNSET`） |
| `hour` | `hour` | Int | 目标小时 0..23 |
| `minute` | `minute` | Int | 目标分钟 0..59 |
| `label` | `label` | String | 标签，可为空串 |
| `repeatDays` | `repeat_days` | Int | 重复位掩码，`0` 表示单次 |
| `enabled` | `enabled` | Boolean | 是否启用 |
| `bvId` | `bv_id` | String? | BV 号；`null` 表示用系统默认铃声 |
| `videoTitle` | `video_title` | String? | 保存时回显的标题，免联网展示 |
| `snoozeMinutes` | `snooze_minutes` | Int | 贪睡分钟数，`0` 关闭；默认 10 |
| `vibrate` | `vibrate` | Boolean | 响铃振动，默认 `true` |
| `volumeRamp` | `volume_ramp` | Boolean | 音量渐强，默认 `true` |
| `createdAt` | `created_at` | Long | 创建时间戳，用于同分钟内的稳定排序 |
| `firedOnce` | `fired_once` | Boolean | 单次闹钟响过后置 `true` |

重复掩码（`RepeatDaysMask`）：

```kotlin
NONE = 0
MONDAY = 1 shl 0   // … 依次到 SUNDAY = 1 shl 6
WORKDAY = MONDAY or TUESDAY or WEDNESDAY or THURSDAY or FRIDAY
WEEKEND = SATURDAY or SUNDAY
EVERY_DAY = WORKDAY or WEEKEND
```

用位掩码而不是七个布尔列，好处是排序、遍历、判空都只需一次整数运算，`contains` / `toggle` / `selectedDays` 全部集中在同一个 object 里。

缓存表（DataStore Preferences，文件 `bv_audio_cache`）：

- 每条缓存一个键 `bv_audio_cache_<bvId>`，值是一段 JSON（`BvCacheJson`）
- 键级读写互不影响，多个闹钟同时解析不会互相覆盖
- 不用 Room 是因为条目数量等于闹钟数（个位数到几十），无需索引与查询

### 闹钟调度链路

```
AlarmEntity ──► AlarmScheduler.schedule()
                     │
                     ├─ 计算 nextTrigger（AlarmTimeCalculator / RepeatDaysMask.nextTrigger）
                     ├─ PendingIntent.getBroadcast → AlarmReceiver
                     └─ AlarmManager.setExactAndAllowWhileIdle(RTC_WAKEUP, ...)
                              │
                        （到点）▼
                     AlarmReceiver.onReceive()
                              │
                              ├─ 1. goAsync() + IO 协程读闹钟（广播只有 ~10 秒寿命，不在这里做网络）
                              ├─ 2. startForegroundService(RingingService)   ← 先拉服务
                              └─ 3. advanceSchedule()                        ← 再排下一轮
                                     ├─ 重复闹钟：立刻 schedule() 下一次
                                     └─ 单次闹钟：markFiredOnce + cancel 残留
```

**「先拉服务，再排下一轮」的顺序是刻意的**：若反过来，服务启动失败就等于「闹钟被吃掉」，用户第二天不会被叫醒；反之最坏只是重复响一次。

**贪睡路径必须无视 `enabled`**：单次闹钟响过一轮后已被 `disable`，若在 `AlarmReceiver` 里用 `enabled` 拦截贪睡，用户点「贪睡」后就再也不会响——这是最典型的线上事故。代码里用 `if (!alarm.enabled && !isSnooze) return` 显式放行贪睡。

- `schedule()` 返回 `Boolean`：精确闹钟权限缺失时走非精确降级，并把结果告知调用方
- `cancel(alarmId)` 用与设置时完全相同的 `PendingIntent` 参数构造，否则 `cancel` 会静默失效
- `rescheduleAll()` 供开机、升级、时区变更后统一重建：遍历所有已启用闹钟逐个重排，**不先批量取消**——因为 `PendingIntent` 用 `FLAG_UPDATE_CURRENT` + 按 `alarmId` 派生的 `requestCode`，同一闹钟重排会原地覆盖旧注册，无需先删；而已经关闭或已响过的闹钟会在 `scheduleInternal` 里走 `cancelInternal` 清理残留
- 单个闹钟重排失败只记日志，不影响其余闹钟；`getEnabled()` 读取失败则整体放弃本次重排（开机广播里崩溃会连累系统重启循环）
- 所有 `AlarmManager` 操作在 `Dispatchers.IO` 上执行

`BootReceiver` 监听七类动作，覆盖开机、升级、时区变更与权限变化：

```xml
<action android:name="android.intent.action.BOOT_COMPLETED" />
<action android:name="android.intent.action.LOCKED_BOOT_COMPLETED" />
<action android:name="android.intent.action.QUICKBOOT_POWERON" />   <!-- 部分厂商私有 -->
<action android:name="android.intent.action.MY_PACKAGE_REPLACED" />
<action android:name="android.intent.action.TIME_SET" />
<action android:name="android.intent.action.TIMEZONE_CHANGED" />
<action android:name="android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" />
```

该接收器必须 `android:exported="true"`：这些广播由系统进程（uid=system）发出，`exported="false"` 只允许同 UID 投递，系统广播会被直接丢弃，后果是重启后所有闹钟静默失联。安全性由 `onReceive` 里的 action 白名单兜底，且 `rescheduleAll()` 本身幂等，被外部重复触发无副作用。

### 响铃链路

```
RingingService.onStartCommand()
  │
  ├─ 1. 同步段：第一件事就是 startForeground（避免 ANR / ForegroundServiceDidNotStartInTime）
  ├─ 2. WakeLock.renew()（10 分钟超时；用 renew 而非 acquire，重复 onStartCommand 不会重复计数，超时也不会正好落在第二只闹钟响到一半时）
  ├─ 3. 从 Room 读闹钟；读不到则按「仅时间」的最小信息继续响，绝不静默
  ├─ 4. publishSession(preparing = true) → 响铃页立即显示，先有界面再等网络
  ├─ 5. 解析音频（整体 `withTimeoutOrNull(10_000)` 硬预算）：
  │       BvAudioCache.getOrResolve(bvId) { BvResolver.resolvePlayable(bvId) }
  │         ├─ 命中缓存且未过期 → 直接用
  │         ├─ 过期 → 重新解析一次
  │         ├─ 超时 → 降级系统铃声（不能让用户盯着「正在准备」等到天亮）
  │         └─ 失败 → 降级系统铃声 + 界面提示原因（无网单独一句文案）
  ├─ 6. AlarmAudioPlayer.playBvAudio(urls, ramp, referer)
  │       urls = listOf(主直链) + backupUrls
  │       ├─ 主直链失败 → 播放器自行换源
  │       └─ 全部失败 → playFallbackRingtone()
  └─ 7. publishReady() / onAudioFailed() → 摘掉 preparing，界面切换为可操作状态
```

> 第 7 步容易漏：若播放成功却不把 `preparing` 置回 `false`，响铃页会永久停在「正在准备 B 站音频…」，因为 `RingingScreen` 里 `preparing` 的优先级高于其它提示，会一直把真实内容挡住。

响铃期间的状态通过 `RingingSession` 单例（`StateFlow`）共享给 `ui/ring`，避免用 Intent 反复传大对象：

```kotlin
data class RingingSession(
    val alarmId: Long,
    val hour: Int,
    val minute: Int,
    val label: String,
    val bvTitle: String? = null,
    val fallbackNotice: String? = null,   // 降级提示（如「已切换为系统铃声」）
    val errorNotice: String? = null,      // 解析失败原因
    val snoozeMinutes: Int = 0,
    val volumeRamp: Boolean = true,
    val preparing: Boolean = false,
)
```

通知栏与界面共用同一套动作：`RingingCommands.dismiss(context, alarmId)` / `snooze(context, alarmId)`，由 `RingingActionReceiver` 接住 `PendingIntent`。

音频降级的三层保险：

1. ExoPlayer 播放网络流
2. 失败后换 `backupUrls`（B 站通常给 2~3 个不同 CDN 的备用直链）
3. 全部失败则 `RingtoneManager` 取系统默认闹钟铃声，并循环播放

### 权限门禁状态机

```kotlin
sealed interface GateState {
    data object Loading : GateState   // 读取持久化状态，短暂过渡态，避免闪屏
    data object Pending : GateState   // 尚未同意或权限不齐，停在说明页
    data object Blocked : GateState   // 用户点了「不同意」，保持阻断并展示强化提示
    data object Granted : GateState   // 已同意且未检测到撤销，放行到主界面（权限缺失由列表页顶部横幅提示）
}
```

判定逻辑在 `MainActivity`，渲染分流在 `ui/AppRoot`：

```
Loading ──(DataStore 读取完成)──► Granted    （已同意 且 未检测到权限被撤销）
                              └─► Pending    （未同意 或 权限被撤销）

Pending ──(点「同意并继续」)──► Granted   （不因权限未批而拦，缺失项交给列表页顶部横幅）
        └─(点「不同意」)─────► Blocked ──(再次点同意)──► Pending → Granted
```

关键点：

- 门禁页**不在 `NavHost` 内**。`AppRoot` 用 `AnimatedContent` 按 `GateState` 分流：`Granted` 时渲染 `MainNavigationHost`，`Pending` / `Blocked` 时渲染 `PermissionGateScreen`，`Loading` 时留空。主界面在未放行时压根不存在于组合树中
- `permissionAccepted` 默认 `false`，且 `.distinctUntilChanged()`；读到任何异常都当未同意
- **「权限被撤销」的判定要区分两种情况**，这是本工程踩过的一个坑：

  | 场景 | `accepted` | `lastKnownAllGranted` | 当前权限 | 判定 |
  | --- | --- | --- | --- | --- |
  | 首次点同意、系统框还没批 | `true` | `false` | 不齐 | **放行**（否则刚写的同意会被自己清掉） |
  | 上次齐全、这次缺失 | `true` | `true` | 不齐 | **重新弹说明页**，并回写 `accepted = false` |

  旧实现在「已同意但权限不齐」时无条件回写 `accepted = false`，结果 Android 13+ 用户只要拒绝一次通知权限，就永远进不了 App。现在只有「上次齐、这次不齐」才算撤销。
- 每次 `onResume` 都会重新 `refreshGateState()`，从系统设置改完权限返回时立即生效
- `refreshGateState()` 用 try/catch 兜底，出错回落 `Pending`（最坏是多看一次说明页），好过白屏
- **响铃页以覆盖层形式压在门禁之上**：`AppRoot` 的 `Box` 里，`AnimatedContent` 负责门禁分流，响铃页是独立的 `if (ringingId != null) RingingScreen(...)`。这样即使门禁变回 `Pending`（用户设好闹钟后又撤销了权限），闹钟该响还得响——否则就是「权限一撤，闹钟全废」

### 关键接口约定

```kotlin
// bilibili/BvResolver.kt
interface BvResolver {
    suspend fun fetchVideoInfo(bvId: String): ApiResult<BvVideoInfo>
    suspend fun resolveAudio(bvId: String, cid: Long): ApiResult<BvAudioSource>
    suspend fun resolvePlayable(bvId: String): ApiResult<PlayableAudio>   // 一次拿齐 cid + 音频
    suspend fun expandShortLink(rawInput: String): ApiResult<String>       // b23.tv → BV 号
}

// alarm/AlarmScheduler.kt
interface AlarmScheduler {
    suspend fun schedule(alarm: AlarmEntity): Boolean
    suspend fun cancel(alarmId: Long)
    suspend fun rescheduleAll()
    suspend fun scheduleSnooze(alarmId: Long, triggerAtMillis: Long): Boolean
    fun canScheduleExactAlarms(): Boolean
    fun openExactAlarmSettings()
    fun isIgnoringBatteryOptimizations(): Boolean
    fun requestIgnoreBatteryOptimizations()
}

// bilibili/BvAudioCache.kt
interface BvAudioCache {
    suspend fun get(bvId: String): CachedBvAudio?
    suspend fun put(entry: CachedBvAudio)
    suspend fun remove(bvId: String)
    suspend fun getOrResolve(
        bvId: String,
        resolve: suspend (String) -> ApiResult<PlayableAudio>,
    ): ApiResult<PlayableAudio>
}
```

网络层统一返回密封类，UI 层只消费两种分支，**不允许空 catch**：

```kotlin
sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Error(
        val code: Int,          // B 站业务码或本地错误码
        val message: String,    // 已本地化的中文文案
        val cause: Throwable? = null,
    ) : ApiResult<Nothing>
}
```

---

## 权限清单

`AndroidManifest.xml` 声明 12 项权限，其中 4 项需要用户介入（运行时授权或跳系统设置确认），其余由系统自动授予。

| 权限 | 类型 | 用途 | 申请时机 | 未授予后果 |
| --- | --- | --- | --- | --- |
| `POST_NOTIFICATIONS` | 运行时（13+） | 响铃提醒、前台服务通知 | 门禁页点「同意」后逐项申请 | 无通知栏提醒；全屏响铃页仍可能弹出 |
| `SCHEDULE_EXACT_ALARM` | 特殊（12+） | 准点响铃 | 门禁页「去授权」跳系统设置 | 降级为非精确闹钟，可能延迟数分钟 |
| `USE_EXACT_ALARM` | 普通声明（13+） | 闹钟类应用的精确闹钟能力 | 无需申请 | — |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | 特殊（`maxSdkVersion=33`） | 引导加入电池优化白名单 | 门禁页 / 设置页「去设置」 | Doze 下服务可能被杀，响铃不响 |
| `USE_FULL_SCREEN_INTENT` | 普通（14+ 需确认） | 锁屏直接弹出响铃页 | 设置页检测到不可用时引导 | 只能收到普通通知，需手动点开 |
| `WAKE_LOCK` | 普通 | 响铃期间保持 CPU 唤醒 | 自动 | 息屏后音频可能中断 |
| `FOREGROUND_SERVICE` | 普通 | 响铃服务保活 | 自动 | 服务无法启动 |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | 普通（14+） | 声明前台服务类型为媒体播放 | 自动 | 14+ 上启动前台服务抛异常 |
| `RECEIVE_BOOT_COMPLETED` | 普通 | 开机恢复闹钟 | 自动 | 重启后闹钟全部丢失 |
| `VIBRATE` | 普通 | 响铃振动 | 自动 | 无振动 |
| `INTERNET` | 普通 | 请求 B 站接口、拉取音频流 | 自动 | BV 铃声完全不可用 |
| `ACCESS_NETWORK_STATE` | 普通 | 判断是否有网络，决定是否直接降级 | 自动 | 无法提前判断网络状态 |

**门禁页只做告知，不会一次性弹全部系统框。** 点「同意并继续」时只会弹出一个运行时授权框（Android 13+ 的 `POST_NOTIFICATIONS`）；精确闹钟与电池优化属于特殊权限，无法用系统弹窗申请，必须在门禁页或设置页点「去授权」跳转到对应系统页面手动开启。任一项被拒绝都可以继续进入主界面，缺失的精确闹钟 / 通知权限会在**闹钟列表页顶部以横幅形式**持续提示（`ExactAlarmBanner` / `NotificationBanner`，点击直达系统设置）。

---

## 构建与运行

### 环境要求

- **JDK 17**（AGP 8.4 强制要求，JDK 11 会直接失败）
- Android SDK Platform 34 + Build-Tools 34.x
- Gradle 8.7（已随仓库提供 wrapper，`./gradlew` 即可）

### 命令行构建

```bash
git clone https://github.com/Tyfayw/BVClockAlarm.git
cd BVClockAlarm

# Linux / macOS
./gradlew assembleDebug

# Windows
gradlew.bat assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

> Debug 包带 `applicationIdSuffix = ".debug"`，包名为 `com.tyfayw.bvclockalarm.debug`，可与正式包共存。

### 安装与首次运行

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.tyfayw.bvclockalarm.debug/com.tyfayw.bvclockalarm.MainActivity
```

首次启动会进入权限说明页，按引导逐项授权后即可进入主界面。

> **必须授予「精确闹钟」权限**，否则 Android 12+ 上会降级为非精确闹钟（可能延迟数分钟）。
> **建议把 App 加入电池优化白名单**，否则国产 ROM 的省电策略可能直接杀掉响铃服务。

### 签名与发布

仓库**不包含任何预构建 APK 或密钥库**（`.gitignore` 已排除 `*.apk` 与 `*.jks`）。需要安装包请自行构建：

```bash
./gradlew assembleRelease
```

产物为未签名包，需自行签名后才能安装：

```bash
# 1. 生成密钥（只需一次，务必妥善备份；丢失后无法对已安装的 App 覆盖升级）
keytool -genkeypair -v -keystore bvclockalarm.jks \
  -alias bvclockalarm -keyalg RSA -keysize 2048 -validity 10000

# 2. 对齐并签名（zipalign / apksigner 位于 $ANDROID_HOME/build-tools/<version>/）
zipalign -v -p 4 app-release-unsigned.apk app-release-aligned.apk
apksigner sign --ks bvclockalarm.jks --out app-release-signed.apk app-release-aligned.apk

# 3. 校验
apksigner verify --print-certs app-release-signed.apk
```

> `zipalign` 与 `apksigner` 都**拒绝覆盖已存在的输出文件**，重复运行前先删除旧产物。

若希望在 Gradle 构建时直接产出已签名 APK，设置四个环境变量即可，构建脚本会自动启用 release 签名（未设置时保持产出未签名包）：

```bash
export BVCLOCKALARM_KEYSTORE=/path/to/bvclockalarm.jks
export BVCLOCKALARM_KEYSTORE_PASSWORD=***
export BVCLOCKALARM_KEY_ALIAS=bvclockalarm
export BVCLOCKALARM_KEY_PASSWORD=***
./gradlew assembleRelease
```

### Release 构建

```bash
./gradlew assembleRelease
```

release 开启 `isMinifyEnabled = true` + `isShrinkResources = true`，R8 混淆与资源压缩均已验证通过。
`lint { checkReleaseBuilds = false }` 是为了在离线环境（缺少 `lint-gradle` 依赖）下仍能完成打包，
**发布前建议在联网环境临时打开**。

### 单元测试

```bash
./gradlew testDebugUnitTest
```

当前覆盖 23 个用例，全部针对**不含 Android 依赖的纯逻辑**，无需真机或模拟器即可运行：

- `BvIdExtractorTest`（12 个）：BV 号提取——纯 BV 号、完整链接、分享文案、大小写、位数不足、易混淆字符、`b23.tv` 短链识别
- `AlarmTimeCalculatorTest`（11 个）：下一次响铃时刻——单次跨天、重复跨周、工作日周五→周一、掩码为空、贪睡时长、已响过的单次不再触发

---

## 接口配置集中位置

所有 B 站接口地址、请求头、超时常量与错误码映射集中在：

```
app/src/main/java/com/tyfayw/bvclockalarm/bilibili/BilibiliConfig.kt
```

接口变动时**只需改这一个文件**，不需要动解析逻辑。核心配置项：

| 配置项 | 值 | 说明 |
| --- | --- | --- |
| `VIDEO_INFO_URL` | `https://api.bilibili.com/x/web-interface/view` | 视频信息，拿 `title` 与 `cid` |
| `PLAY_URL_API` | `https://api.bilibili.com/x/player/playurl` | 播放地址，拿 `dash.audio` |
| `SHORT_LINK_HOST` | `https://b23.tv/` | 短链展开前缀 |
| `commonHeaders(bvId)` | — | 统一 `User-Agent` / `Referer` / `Origin` |
| `CONNECT_TIMEOUT_MILLIS` | 8 000 | 连接超时 |
| `READ_TIMEOUT_MILLIS` | 10 000 | 读取超时 |
| `CALL_TIMEOUT_MILLIS` | 12 000 | 整次调用超时 |
| `MAX_RETRY_COUNT` | 2 | 最大重试次数（仅对 IO / 超时） |
| `RETRY_BACKOFF_MILLIS` | 400 | 重试退避基数 |
| `RETRY_DEADLINE_MILLIS` | 15 000 | 重试总时限 |
| `messageForCode(code)` | — | B 站业务码 → 中文错误文案 |

另有四个常量按领域就近放置，不在 `BilibiliConfig` 里：`EXPIRE_SAFETY_MILLIS`（2 分钟）与 `FALLBACK_TTL_MILLIS`（2 小时）在 `bilibili/BilibiliModels.kt` 的 `BvAudioSource` 伴生对象，`MAX_REDIRECT_HOPS`（5 跳）在 `bilibili/BilibiliRedirectFollower.kt`，`RING_RESOLVE_BUDGET_MILLIS`（10 秒）在 `alarm/RingingService.kt`。

**注意**：`playurl` 请求必须带 `fnval` 参数（默认 `4048`）。不传 `fnval` 时接口会退回老的 `durl` 格式，`dash.audio` 直接缺失，表现为「音频不可用」。

**重试策略**：只对 IO 异常、超时与 5xx 重试；4xx 与业务错误码不重试——对风控类错误（`-412` / `-352`）反复重试只会加重拦截。单次调用受 `callTimeout` 12 秒约束，整条重试链受 `RETRY_DEADLINE_MILLIS` 15 秒截止，因此最坏情况是「首次调用耗尽 12 秒后，剩余时间不足以再发起一次完整请求」而提前收手，不会累加到几十秒。响铃路径另有 10 秒预算兜底。

---

## UI 设计规范

主要视觉常量集中在 `ui/theme/Color.kt` 与 `ui/theme/Dimens.kt`。界面代码优先引用这些令牌，仅在需要做 1~6dp 的局部微调时才在调用处写裸值（如 `MiuiDimens.CardPadding + 4.dp`）；响铃页有 3 个专属于该页的半透明文字色（`RingingScreen.kt` 内的私有 val），因为只在这一处使用，未提升为全局令牌。

### 颜色

| 令牌 | 浅色 | 深色 | 用途 |
| --- | --- | --- | --- |
| `BrandBlue` | `#2196F3` | `#64B5F6` | 主色（Material 蓝，非品牌专属色） |
| `BrandBlueContainer` | `#D6EAF8` | `#1A3A52` | 主色容器（选中态背景） |
| `PageBackground` | `#F2F2F7` | `#0D0D10` | 页面底色 |
| `CardBackground` | `#FFFFFF` | `#1C1C22` | 卡片底色 |
| `Divider` | `#E5E5EA` | `#2C2C33` | 分隔线 |
| `TextPrimary` | `#1A1A1A` | `#F2F2F7` | 主文本 |
| `TextSecondary` | `#8A8A8E` | `#98989F` | 次要文本 |
| `DangerRed` | `#E53935` | 同 | 删除等危险操作 |
| `RingGradientTop/Middle/Bottom` | `#1B2430` / `#12161C` / `#07090C` | — | 响铃页深色渐变 |

深色模式跟随系统（`isSystemInDarkTheme()`），Android 12+ 可选 Material You 动态取色。

### 尺寸

| 令牌 | 值 | 用途 |
| --- | --- | --- |
| `CardCorner` | 20 dp | 大卡片圆角 |
| `SmallCardCorner` | 14 dp | 小卡片 / 内嵌分组圆角 |
| `ButtonCorner` | 26 dp | 按钮圆角 |
| `PageHorizontalPadding` | 16 dp | 页面左右留白 |
| `CardPadding` | 18 dp | 卡片内边距 |
| `CardSpacing` | 12 dp | 卡片间距 |
| `SectionSpacing` | 22 dp | 分组间距 |
| `SettingRowHeight` | 56 dp | 设置行高度 |
| `ButtonHeight` | 52 dp | 普通按钮高度 |
| `RingButtonHeight` | 64 dp | 响铃页按钮高度 |
| `AlarmTimeFontSize` | 56 dp | 列表页时间字号 |
| `WheelItemHeight` | 44 dp | 滚轮每行高度 |
| `WheelVisibleItemCount` | 5 | 滚轮可见行数 |
| `PRESS_SCALE` | 0.98 | 卡片按压缩放 |
| `SwitchWidth/Height/Thumb` | 52 / 32 / 28 dp | 胶囊开关 |

### 动效

统一使用 spring 规格，不做生硬的线性跳变：

- 卡片按压：`scale` 到 `PRESS_SCALE`（0.98），松手 spring 回弹
- 开关切换：滑块位移与尺寸用带阻尼的 `spring(dampingRatio = 0.7f, stiffness = 520f)`，轨道背景色用 `animateColorAsState`
- 滚轮：`LazyColumn` + `rememberSnapFlingBehavior` 实现「甩动后对齐到整项」，选中行通过 `graphicsLayer` 做缩放与透明度渐变，并用 `snapshotFlow` 监听中心项变化回传选中值
- 页面切换：`AnimatedContent` + 淡入淡出
- 倒计时刷新：`LaunchedEffect` 每 1 秒 tick，只更新文本节点

---

## 代码约定

给后续维护者（包括接手的 AI）的几条约定：

- **文案全部在 `strings.xml`**（175 条），代码里不硬编码用户可见文字。唯一的例外是 `BiliStrings.kt` 里一个兜底常量——它只在 Context 未被注入时使用，正常链路走不到
- **颜色与尺寸优先走 `ui/theme/` 的令牌**，局部微调允许写裸值
- **网络层只返回 `ApiResult.Success` / `ApiResult.Error`**，UI 层消费这两种分支；不允许空 catch，捕获后必须处理或重新抛出
- **数据库与网络调用放在 `Dispatchers.IO`**，主线程只做 UI
- **重复逻辑只有一份**：BV 号提取在 `BvIdExtractor`、时间格式化在 `TimeFormatter`、重复掩码运算在 `RepeatDaysMask`，不要在别处再写一遍
- **文件头统一标注** `// 本文件由 AI 生成，未经人工完整审查`

单文件行数目标 300 行以内，目前有 3 个文件超出，属于已知取舍而非遗漏（见上文「各包职责」）。

---

## 已知问题与风险

### 1. 接口随时可能变动（最高风险）

B 站未公开这些接口的稳定性承诺，字段名、结构、错误码都可能在无预告的情况下调整。实测中已经发现：

- **同一字段同时存在 snake_case 与 camelCase 两种键名**（`baseUrl` / `base_url`、`backupUrl` / `backup_url`、`mimeType` / `mime_type`），值完全相同。代码两者都做了兼容，但若将来两种键名一起移除，会静默失败。
- **`expire` 字段并不存在**。音频流的有效期只藏在直链 URL 的 `deadline=` 查询参数里（实测约 7200 秒）。若拿视频时长 `dash.duration` 当 TTL，会导致铃声播到一半被 403 拒绝。
- **无效 BV 号的业务码不一致**：`view` 接口返回 `62002`（稿件不可见），`playurl` 返回 `-404`（啥都木有）。代码里维护了一张归一表（`62002 / 62004 / 62012`），新码出现时需要补。

### 2. 风控与限流

- 高频请求会触发 `-412`（请求被拦截）或 `-352`（风控校验失败）。
- 代码已内置重试（仅对 IO / 超时重试，业务错误不重试，避免加重风控）与结果缓存。
- 若长期大量使用，B 站可能封禁出口 IP 或要求登录。

### 3. 登录态与音质

- **当前默认走免登录路径**，实测可拿到 3 档 `dash.audio`（bandwidth 约 43k / 103k / 204k），功能可用。
- 部分高码率或杜比/无损音轨需要登录（携带 `SESSDATA`）。本项目**不要求、不存储任何账号凭据**。
- 若接口某天开始对未登录请求返回 `-101`（账号未登录），会被映射成友好提示，并降级为系统铃声。

### 4. `Referer` 的真实作用

实测结论与直觉不同：**不带 `Referer` 也能拿到 playurl 的元数据（`code=0`，`dash.audio` 完整）**，但**下载 CDN 直链音频时会返回 `403`**。所以 `Referer` 是「能听到声音」的必要条件，不是「能解析出地址」的必要条件。请求头必须一直带着。

### 5. 网络与降级

- 无网络、解析超时、CDN 403 等任意失败，都会自动降级为系统默认闹钟铃声，**不会出现「到点不响」**。
- 降级原因会显示在响铃界面上。

### 6. 国产 ROM 后台策略

- 小米 MIUI/HyperOS、华为 EMUI、OPPO ColorOS、vivo OriginOS 等对后台服务有额外限制。
- 已申请忽略电池优化引导，并声明了 `QUICKBOOT_POWERON`（部分厂商的私有开机广播）。
- **仍建议用户手动在系统设置里为 App 打开「自启动」「后台弹出界面」「锁屏显示」三项开关**，否则可能收不到全屏响铃界面。

### 7. 其他功能限制

- **多 P 视频固定播放第 1 P**，暂不支持选择分 P。
- 短链 `b23.tv` 通过跟随 `Location` 头展开（最多 5 跳），若 B 站改为返回跳转 HTML 页，该功能会失效。
- 单次闹钟响过后置为「已响过」，不会自动重新启用。
- **真机验证情况**：启动与主界面渲染已在真机（Android 14）确认可用——期间修复过一次 `LocalLifecycleOwner not present` 闪退（lifecycle 2.8.x 与 Compose 1.6.8 版本错配，详见「为什么选这些」）。响铃、BV 解析、锁屏全屏通知、开机恢复四条主链路仍只有代码审查级别的保证，未逐项实测。

---

## 常见问题

**Q：填了 BV 号但保存时提示解析失败？**
A：先确认视频本身可播放（未删除、未设为私密、非付费专属）。错误码 `62002` 表示稿件不可见，`-404` 表示不存在。若视频正常但仍失败，多半是触发了风控（`-412` / `-352`），等几分钟再试。

**Q：到点了没响？**
A：按顺序检查四项：① 通知权限是否授予；② 精确闹钟权限是否授予（Android 12+ 必须）；③ 是否加入了电池优化白名单；④ 是否被系统「自启动」管理拦截。设置页的权限分组会显示每项当前状态。

**Q：响铃界面没在锁屏上弹出？**
A：Android 14 收紧了 `USE_FULL_SCREEN_INTENT`，设置页会检测并在不可用时给出引导。部分 ROM 还需要单独打开「锁屏显示」开关。

**Q：播放到一半没声音了？**
A：直链过期。缓存有效期取自 URL 的 `deadline=` 参数并预留 2 分钟边界，正常不会中途断流；若发生，说明该 CDN 提前失效，下次响铃会自动重新解析。

**Q：能不能换音质？**
A：当前固定挑选 `dash.audio` 中 bandwidth 最高的一条免登录音轨。高码率/无损需要登录态，本项目不处理账号。

**Q：为什么不用 ExoPlayer 的 MediaSessionService？**
A：闹钟响铃是「必须响到底」的场景，需要自己控制前台服务生命周期、唤醒锁与降级路径。MediaSession 适合可控的媒体播放场景，与闹钟的语义不同。

---

## 开源

- 仓库地址：<https://github.com/Tyfayw/BVClockAlarm>
- 许可证：**MIT License**（完整文本见仓库根目录 [LICENSE](LICENSE) 文件）

本项目采用 MIT 许可证，允许自由使用、修改、分发与商用，唯一要求是保留原始版权声明与许可声明。完整条款请以 `LICENSE` 文件为准。

---

## 免责声明

本项目仅供学习与技术交流使用。所使用的 B 站接口均为公开可访问的 Web 接口，本项目不对其稳定性、合法性作任何承诺，也不对使用者因使用本项目产生的任何后果负责。请勿将本项目用于商业用途或任何违反 B 站用户协议的场景。

UI 风格参考 MIUI，但本项目与小米公司无任何关联，未使用其官方素材或商标。

本项目由 AI 辅助生成，代码未经人工完整审查。
