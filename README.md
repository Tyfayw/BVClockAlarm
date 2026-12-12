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

## 功能特性

### 闹钟管理

- 新建 / 编辑 / 删除 / 启停闹钟：时间滚轮、重复规则（周一~周日或单次）、标签、铃声、贪睡分钟数
- 列表按时间排序，卡片内实时显示**下一次响铃倒计时**
- Room 持久化；监听 `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED` / 时区变更，开机与升级后自动恢复全部已启用闹钟

### BV 号铃声（核心）

- 支持直接输入 BV 号，也支持**粘贴完整分享链接或分享文案**，自动提取 BV 号
- 通过 B 站公开接口解析音频流：`x/web-interface/view`（视频信息）+ `x/player/playurl`（音频流地址）
- 响铃时用 **ExoPlayer 在线流式播放**，不整段下载
- 保存前校验 BV 号并**回显视频标题**，解析失败给出明确中文错误
- 解析结果带有效期缓存（默认 2 小时），过期后自动重新解析一次
- 失败自动降级为系统默认闹钟铃声，并在响铃界面提示原因

### 响铃体验

- 全屏响铃界面，锁屏可显示（`WAKE_LOCK` + `USE_FULL_SCREEN_INTENT` 全屏通知）
- 前台服务保活，音频循环播放，**音量渐强**（可开关）
- 主直链失败时自动切换到 `backupUrls` 里的备用 CDN 地址

### 首次启动权限门禁

- 首次启动显示全屏「权限说明页」，逐条列出通知 / 精确闹钟 / 忽略电池优化三项权限及用途
- 「同意并继续」进入主界面；「不同意」会 toast 提示并**保持阻断**，主界面不可进入
- 同意状态由 DataStore 持久化；若检测到权限在系统设置中被撤销，下次启动重新弹出说明页
- 权限**逐项按需申请**，说明页只做先行告知，不会一次性弹全部系统授权框

---

## 技术栈

| 分类 | 选型 |
| --- | --- |
| 语言 | Kotlin 1.9.24 |
| UI | Jetpack Compose（BOM 2024.06.00）+ Material 3 |
| 架构 | 单模块 MVVM，分层 `ui / data / alarm / bilibili / permission / core` |
| 持久化 | Room 2.6.1（KSP）、DataStore Preferences 1.1.1 |
| 播放 | Media3 / ExoPlayer 1.3.1 |
| 网络 | OkHttp 4.12.0 + kotlinx.serialization 1.6.3 |
| 协程 | kotlinx-coroutines 1.8.1 |
| 构建 | AGP 8.4.2、Gradle 8.7、KSP 1.9.24-1.0.20、JDK 17 |
| 兼容 | minSdk 26（Android 8.0），targetSdk / compileSdk 34（Android 14） |

---

## 构建与运行

### 环境要求

- **JDK 17**（AGP 8.5 强制要求，JDK 11 会直接失败）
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

### 安装与首次运行

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.tyfayw.bvclockalarm/.MainActivity
```

首次启动会进入权限说明页，按引导逐项授权后即可进入主界面。

> **必须授予「精确闹钟」权限**，否则 Android 12+ 上会降级为非精确闹钟（可能延迟数分钟）。
> **建议把 App 加入电池优化白名单**，否则国产 ROM 的省电策略可能直接杀掉响铃服务。

### 预构建产物与签名

随本版本提供的构建产物有两种：

| 文件 | 说明 |
| --- | --- |
| `BVClockAlarm-0.1.0.apk` | **已签名**，可直接安装 |
| `BVClockAlarm-0.1.0-unsigned.apk` | 未签名，需自行签名 |

已签名包使用自签名证书（`CN=BVClockAlarm`），仅供个人安装测试，
不能上架应用商店，也不能用于覆盖升级他人签名的安装包。

如需重新签名或更换密钥，在工作区根目录执行随附脚本：

```powershell
.\sign-apk.ps1
```

脚本会生成密钥（首次）→ zipalign 对齐 → apksigner 签名 → verify 校验。
默认密码是 `bvclockalarm`（本地自用够用，要发布请改脚本顶部的密码变量）。
生成的密钥库 `bvclockalarm.jks` 位于工作区根目录，**不在 Git 仓库内**，
请自行备份——丢失后无法对已安装的 App 覆盖升级。

**手动签名**（等价步骤，脚本不可用时使用）：

```bash
# 1. 生成密钥（只需一次，妥善保管，丢失将无法覆盖升级）
keytool -genkeypair -v -keystore bvclockalarm.jks \
  -alias bvclockalarm -keyalg RSA -keysize 2048 -validity 10000

# 2. 对齐并签名
zipalign -v -p 4 app-release-unsigned.apk app-release-aligned.apk
apksigner sign --ks bvclockalarm.jks --out app-release-signed.apk app-release-aligned.apk

# 3. 校验签名
apksigner verify --print-certs app-release-signed.apk
```

`zipalign` / `apksigner` 位于 `$ANDROID_HOME/build-tools/<version>/`。

若希望在 Gradle 构建时直接产出已签名 APK，设置四个环境变量即可，
构建脚本会自动启用 release 签名（未设置时保持产出未签名包）：

```bash
export BVCLOCKALARM_KEYSTORE=/path/to/bvclockalarm.jks
export BVCLOCKALARM_KEYSTORE_PASSWORD=***
export BVCLOCKALARM_KEY_ALIAS=bvclockalarm
export BVCLOCKALARM_KEY_PASSWORD=***
./gradlew assembleRelease
```

### 单元测试

```bash
./gradlew testDebugUnitTest
```

当前覆盖 23 个用例，全部针对**不含 Android 依赖的纯逻辑**，无需真机或模拟器即可运行：

| 测试类 | 覆盖内容 |
| --- | --- |
| `BvIdExtractorTest` | BV 号提取（纯 BV 号 / 完整链接 / 分享文案 / 大小写 / 位数不足 / 易混淆字符 / b23 短链识别） |
| `AlarmTimeCalculatorTest` | 下一次响铃时刻（单次跨天、重复跨周、工作日周五→周一、掩码为空、贪睡时长、已响过的单次不再触发） |

---

## 接口配置集中位置

所有 B 站接口地址、请求头、超时常量、错误码映射集中在：

```
app/src/main/java/com/tyfayw/bvclockalarm/bilibili/BilibiliConfig.kt
```

接口变动时**只需改这一个文件**，不需要动解析逻辑。核心配置项：

- `VIDEO_INFO_URL` —— `https://api.bilibili.com/x/web-interface/view`
- `PLAY_URL_API` —— `https://api.bilibili.com/x/player/playurl`
- `commonHeaders(bvId)` —— 统一的 `User-Agent` / `Referer` / `Origin`
- `MAX_RETRY_COUNT`、`RETRY_BACKOFF_MILLIS`、`FALLBACK_TTL_MILLIS`
- `messageForCode(code)` —— B 站业务码 → 中文错误文案

**注意**：`playurl` 请求必须带 `fnval` 参数（默认 `4048`）。不传 `fnval` 时接口会退回老的 `durl` 格式，`dash.audio` 直接缺失，表现为「音频不可用」。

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

---

## 开源

- 仓库地址：<https://github.com/Tyfayw/BVClockAlarm>
- 许可证：**MIT License**（完整文本见仓库根目录 [LICENSE](LICENSE) 文件）

本项目采用 MIT 许可证，允许自由使用、修改、分发与商用，唯一要求是保留原始版权声明与许可声明。完整条款请以 `LICENSE` 文件为准。

---

## 免责声明

本项目仅供学习与技术交流使用。所使用的 B 站接口均为公开可访问的 Web 接口，本项目不对其稳定性、合法性作任何承诺，也不对使用者因使用本项目产生的任何后果负责。请勿将本项目用于商业用途或任何违反 B 站用户协议的场景。

UI 风格参考 MIUI，但本项目与小米公司无任何关联，未使用其官方素材或商标。
