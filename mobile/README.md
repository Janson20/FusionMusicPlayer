<p align="center">
  <img src="../assets/icon.png" width="88" alt="Fusion Music Player 应用图标" />
</p>

<h1 align="center">Fusion Music Player — Android</h1>

<p align="center">
  <b>桌面播放器的原生 Android 客户端</b>：Kotlin + Jetpack Compose + Media3，<br />
  与桌面端共用同一套 JSON schema、歌单 / 数据包格式与音源协议行为。
</p>

<p align="center">
  <a href="#下载">下载</a> ·
  <a href="#功能">功能</a> ·
  <a href="#构建">构建</a> ·
  <a href="#持续集成与发布">发版</a> ·
  <a href="#数据目录">数据目录</a> ·
  <a href="#权限">权限</a> ·
  <a href="#验证状态">验证状态</a> ·
  <a href="#已知边界">已知边界</a>
</p>

<p align="center">
  <a href="https://github.com/Janson20/FusionMusicPlayer/releases/latest"><img src="https://img.shields.io/github/v/release/Janson20/FusionMusicPlayer?label=release" alt="最新版本" /></a>
  <a href="#构建"><img src="https://img.shields.io/badge/Android-8.0%2B-3ddc84" alt="Android 8.0 起（API 26）" /></a>
  <a href="https://kotlinlang.org"><img src="https://img.shields.io/badge/Kotlin-2.5.0-7f52ff" alt="Kotlin 2.5.0" /></a>
  <a href="../LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0--only-4d7cfe" alt="许可证 GPL-3.0-only" /></a>
</p>

客户端不是桌面端的壳：界面是 Compose 原生的 Material 3 Expressive（WebView 只用于网易云官方网页登录），使用 Material Symbols Rounded 图标；播放由 Media3 的 `PlaybackService` 承担（前台服务 + 媒体通知 + MediaSession），本地音乐走 SAF 目录授权，下载落 MediaStore 或 SAF 目录。数据落在应用私有目录，文件名与桌面端一一对应——桌面导出的歌单和 `.fmpbackup` 数据包可以直接吃进来。

桌面端还能把登录状态一次性移交给手机：电脑上点「手机扫码」生成一张 180 秒、单次有效的二维码，手机进「网易云账号 → 从电脑扫码」扫一下即可，凭据不经过第三方服务。

> [!IMPORTANT]
> 当前状态：功能齐备，已通过编译打包与一轮真机冒烟，**完整的设备回归仍在进行**——待验证项列在 [验证状态](#验证状态)。
> 只从 GitHub Releases 侧载分发，不上架任何应用商店；自动更新只接受非 debug 包，且必须通过 SHA-256 校验。

---

## 下载

| 平台 | 文件 | 说明 |
|---|---|---|
| Android 8.0+（API 26） | `FusionMusicPlayer-<版本>-release.apk` | 已签名 release APK，附带同名 `.sha256` |

从 [Releases](https://github.com/Janson20/FusionMusicPlayer/releases/latest) 下载后侧载安装，首次安装需要允许「安装未知应用」。

---

## 功能

| 模块 | 简介 |
|---|---|
| [界面](FEATURES.md#界面与导航) | Material 3 Expressive：底部 ShortNavigationBar 4 个入口（发现 / 搜索 / 音乐库 / 下载），漫游收进发现页二级入口，设置从音乐库顶栏进入；宽屏自动切 WideNavigationRail；筛选与批量操作收进 ModalBottomSheet；设置首屏为 3 组分类入口、二级页面承载 13 类设置；有骨架屏、区分场景的空态、页面级错误重试与 48dp 最小触控区 |
| [播放](FEATURES.md#播放) | Media3 流式播放与前台播放服务、媒体通知、四模式队列、跨源兜底、实际音质上报、会话恢复、倍速与睡眠定时 |
| [音源与搜索](FEATURES.md#音源与搜索) | 六家音源（B 站默认只参与兜底）、搜索联想与历史、音源优先级与体检、批量下载 |
| [账号](FEATURES.md#账号与登录) | 网易云扫码 / Cookie / 官方网页 WebView 登录、桌面扫码导入、加密凭据与 Android Keystore |
| [歌词](FEATURES.md#歌词) | LRC / 翻译 / 罗马音 / yrc 逐字、Compose 逐字着色、本地 `.lrc` 侧车、跨源兜底、歌词选项弹层（搜索换源与时间轴校准） |
| [音乐库](FEATURES.md#音乐库与本地音乐) | 我喜欢的音乐、最近播放、自建歌单、网易云账号创建与收藏歌单只读同步（含「我喜欢的音乐」）；SAF 本地音乐扫描与在线匹配 |
| [歌手 / 专辑 / 百科](FEATURES.md#歌手--专辑--百科) | 网易云曲目直用 id，其它音源按「歌名 + 歌手 + 时长」定位；原唱标记 |
| [下载](FEATURES.md#下载) | 音质降级、文件头 / 时长校验、标签 / 封面 / 歌词、MediaStore 或 SAF 落盘、暂停续传 |
| [音量均衡](FEATURES.md#音量均衡) | EBU R128 / BS.1770-4 测量，Media3 `GainProcessor` 应用增益 |
| [互通](FEATURES.md#歌单互通与数据包) | M3U8 / CSV / JSON 歌单导入导出、`.fmpbackup` 数据包备份迁移，格式与桌面端一致 |
| [更新](FEATURES.md#自动更新) | GitHub Releases 检查、APK 下载进度、SHA-256 校验、PackageInstaller 安装 |
| [协议与隐私](../legal/terms_of_use.md) | 首次启动及协议版本更新时阻断确认《用户协议》《隐私声明》；同意前不发起业务网络请求；设置 → 关于可再次查看 |

逐项实现细节、边界与验证状态见 [FEATURES.md](FEATURES.md)。

---

## 构建

### 环境

需要 JDK 17、Android SDK Platform 37.1、Build-Tools 36.0.0；Gradle 由 wrapper 提供，不用另装。

依赖与插件版本以 [`gradle/libs.versions.toml`](gradle/libs.versions.toml) 为准：AGP 9.4.1（built-in Kotlin）、Gradle 9.6.0、Kotlin 2.5.0。SDK 档位：minSdk 26、targetSdk 36、compileSdk 37.1。

### Debug 构建

```bash
cd mobile
./gradlew :app:assembleDebug          # Windows PowerShell: .\gradlew.bat :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

版本号可用 `-PversionName=1.2.3` / `-PversionCode=10203` 覆盖；不传时读取仓库根目录的 `app/_version.py`，与桌面端同一个来源。本地 `local.properties` 不要入库，用 `ANDROID_HOME` 环境变量或其中的 `sdk.dir` 指定 SDK。

### Release 签名

没有签名环境变量时只产出 unsigned APK（装不上），配置这四个变量后才会签名：

```bash
export ANDROID_KEYSTORE_PATH=/path/release.jks
export ANDROID_KEYSTORE_PASSWORD=...
export ANDROID_KEY_ALIAS=...
export ANDROID_KEY_PASSWORD=...
./gradlew :app:assembleRelease
```

生成 keystore（只做一次，务必自己备份）：

```bash
keytool -genkeypair -v -keystore release.jks -alias fusion \
  -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 release.jks > release.jks.b64
```

`*.jks` / `*.keystore` 已在 `.gitignore` 中。

---

## 持续集成与发布

### android.yml（仅手动触发）

| 输入 | 说明 |
|---|---|
| `variant` | `debug` / `release` |
| `version` | 可选；不填读取 `app/_version.py` |
| `publish_release` | 是否把 APK 上传到 GitHub Release |
| `release_tag` | `publish_release=true` 时必填；Release 不存在时会创建 |

产物命名为 `FusionMusicPlayer-<version>-<variant>.apk`，并生成同名 `.sha256`；release 构建额外保留 `mapping.txt`（R8 混淆映射）。

### release.yml（tag 或手动触发）

推送 `v*.*.*` tag（或手动触发 `release.yml`）时，会同时构建 Windows 产物和签名 Android release，把 APK、同名 `.sha256` 与桌面产物一起上传到同一个 GitHub Release。Android 任务使用下面四个 secrets，**未配置时 release 构建会明确失败**，不会产出装不上的包：

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

---

## 数据目录

App 私有目录下的 `data/` 与桌面端同名同结构：

- `files/data/config.json`
- `files/data/credentials.enc`
- `files/data/keys/master.key` —— 密钥解不开时旧文件改名 `master.key.unreadable`
- `files/data/playlists.json` / `favorites.json` / `history.json` / `local.json`
- `files/data/lyrics_overrides.json` / `source_health.json`
- `files/data/backups/<时间戳>/` —— 导入数据包前的自动备份
- `files/data/session.json` / `downloads.json` / `loudness.json`
- `files/data/background.img`
- `files/data/cache/{cover,lyric,media,downloads,loudness}`
- `files/data/updates/`
- `files/data/logs/fusion.log` —— 滚动 `fusion.1~3.log`

协议同意记录不在上面的 `data/` 目录里，而是保存在应用私有 SharedPreferences（`legal`，记录已同意的版本与时间）；它不随数据包导出/导入或恢复默认设置而改变。协议版本变化后，下次启动会重新展示确认页。完整文本见根目录 [用户协议](../legal/terms_of_use.md) 和 [隐私声明](../legal/privacy_statement.md)。

列表封面的 Coil 磁盘缓存位于应用 `cache/cover_cache`（系统可回收），不放在 `data/`；设置页「清封面 / 歌词」会同时清理内存缓存和这个目录。

下载默认写系统媒体库 `Music/FusionMusicPlayer`（Android 10+ 无需存储权限）；`storage.download_dir` 以 `content://` 开头时写 SAF 目录。Android 9 及以下若授予写入权限，则写公共 `Music/FusionMusicPlayer` 并触发媒体扫描；拒绝或系统媒体库写入失败时退到应用专属外部目录（`Android/data/<包名>/files/Music/FusionMusicPlayer`），并在下载页提示。不申请全盘音频 / 存储权限，本地音乐通过 SAF 目录授权。

---

## 权限

- `INTERNET` / `ACCESS_NETWORK_STATE`
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` / `FOREGROUND_SERVICE_DATA_SYNC`
- `POST_NOTIFICATIONS`（Android 13+，用于播放、下载与更新通知；未授权时媒体通知不会出现，可在应用「设置 → 通知」查看状态并跳转系统设置）
- `WAKE_LOCK`
- `CAMERA`（仅「从电脑扫码」页使用，不保存相机画面；`uses-feature` 标为非必需）
- `REQUEST_INSTALL_PACKAGES`（应用内更新安装 APK）
- `WRITE_EXTERNAL_STORAGE`（仅 Android 9 及以下，`maxSdkVersion=28`；用于写公共音乐目录。Android 10+ 用 MediaStore，不申请）

不申请 `READ_MEDIA_AUDIO`。清单开启了 `usesCleartextTraffic`：部分媒体 CDN 与个别音源接口仍是 HTTP，登录 API 走 HTTPS（凭据本身不落明文，见 [已知边界](#已知边界)）。

---

## 验证状态

- 已完成编译与打包：`:app:compileDebugKotlin`、`:app:assembleDebug` 通过。
- 已完成移动端优先改版后的 `:app:compileDebugKotlin` 与 `:app:assembleDebug` 编译打包；按要求本轮未进行实机验证，首次同意页、设置二级页面、筛选弹层与播放器新布局的真机交互仍待设备回归。
- 网易云歌单同步（音乐库创建 / 收藏歌单分组、同步状态与重试、远程歌单详情）已通过 `:app:assembleDebug --offline` 编译打包且无编译警告；按要求未做实机验证，登录后自动同步、手动重新同步与远程曲目加载仍待设备回归。
- 已完成一轮真机冒烟：冷启动、发现页、播放、上一首 / 下一首与媒体通知。
- **仍待完整设备回归**：登录（扫码 / 网页 / 桌面扫码）、下载与 SAF、MediaStore 写入、Keystore、音量均衡、移动端优先改版（4 入口导航、音乐库分段、设置二级页面、搜索 / 下载筛选弹层、播放器控制重排）的横屏 / 平板 / 字体放大视觉验收，以及近期新增的倍速、睡眠定时、歌词换源与校准、下载续传、队列多选、网易云歌单同步、歌单与数据包互通。
- 两端数据包 / 歌单文件格式按桌面代码逐字段对齐，但尚未做「桌面导出 → Android 导入」的实机互导验证。

详表见 [FEATURES.md 的「验证状态」](FEATURES.md#验证状态)。

---

## 已知边界

- 第三方音乐接口不是稳定 API；客户端只做重试 / 降级，不保证永远可用。
- 官方网页登录使用系统 WebView，要求 JavaScript 与第三方 Cookie；系统 WebView 过旧或网易登录页改版时可能无法加载。WebView 的 Cookie 存储（`app_webview`）已从系统备份与设备迁移中排除。
- 凭据默认使用 Android Keystore；硬件密钥不可用时回退到便携密钥，设置页显示实际来源。
- 桌面扫码登录要求手机与电脑在同一局域网；桌面只接受私网 IPv4，不提供公网中继。
- 二维码只在 App 内扫描，没有注册自定义 scheme 深链。
- 手机与桌面共享 `MUSIC_U`；两端自动续期可能互相踢下线，需真机验证。
- 自动更新只支持侧载 APK，不上架 Google Play；需要用户允许「安装未知应用」。
- 桌面歌词、系统托盘、Win32 启动画面与全局热键不适用于 Android；对应能力由媒体通知 / MediaSession 承担。

逐项细节见 [FEATURES.md 的「已知边界」](FEATURES.md#已知边界)。

---

## 许可

整体为 [GPL-3.0-only](../LICENSE)。Kotlin 音源协议移植自本仓库桌面端（后者取自 [FMCL](https://github.com/Janson20/FMCL)，同为 GPL-3.0-only），对应关系见根目录 [NOTICE.md](../NOTICE.md)；Android 第三方依赖与 jaudiotagger 的 LGPL 许可见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
