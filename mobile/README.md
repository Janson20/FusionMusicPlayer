# Fusion Music Player — Android（mobile/）

原生 Android 客户端，Kotlin + Jetpack Compose + Media3。
与桌面端共享同一套 JSON 数据 schema、歌单 / 数据包格式与音源协议行为；
桌面端提供「桌面 → 手机」的一次性扫码凭据移交。

> 本文是概览。逐项功能、验证状态与边界见 [FEATURES.md](FEATURES.md)。

## 功能概览

| 模块 | 简介 |
|---|---|
| [界面](FEATURES.md#界面与导航) | Material 3：底部导航 5 个入口（发现 / 漫游 / 搜索 / 我的 / 下载），宽屏自动切 NavigationRail；三态播放页、可拖动队列弹层、分组设置卡片 |
| [播放](FEATURES.md#播放) | Media3 流式播放与前台播放服务、媒体通知、四模式队列、跨源兜底、实际音质上报、会话恢复、倍速与睡眠定时 |
| [音源与搜索](FEATURES.md#音源与搜索) | 六家音源（B 站默认只参与兜底）、搜索联想与历史、音源优先级与体检、批量下载 |
| [账号](FEATURES.md#账号与登录) | 网易云扫码 / Cookie / 官方网页 WebView 登录、桌面扫码导入、加密凭据与 Android Keystore |
| [歌词](FEATURES.md#歌词) | LRC / 翻译 / 罗马音 / yrc 逐字、Compose 逐字着色、本地 `.lrc` 侧车、跨源兜底、手动换源与时间轴校准 |
| [音乐库](FEATURES.md#音乐库与本地音乐) | 我喜欢的音乐、最近播放、自建歌单；SAF 本地音乐扫描与在线匹配 |
| [歌手 / 专辑 / 百科](FEATURES.md#歌手--专辑--百科) | 网易云曲目直用 id，其它音源按「歌名 + 歌手 + 时长」定位；原唱标记 |
| [下载](FEATURES.md#下载) | 音质降级、文件头 / 时长校验、标签 / 封面 / 歌词、MediaStore 或 SAF 落盘、暂停续传 |
| [音量均衡](FEATURES.md#音量均衡) | EBU R128 / BS.1770-4 测量，Media3 `GainProcessor` 应用增益 |
| [互通](FEATURES.md#歌单互通与数据包) | M3U8 / CSV / JSON 歌单导入导出、`.fmpbackup` 数据包备份迁移，格式与桌面端一致 |
| [更新](FEATURES.md#自动更新) | GitHub Releases 检查、APK 下载进度、SHA-256 校验、PackageInstaller 安装 |

## 构建

需要 JDK 17、Android SDK Platform 36、Build-Tools 36.0.0。Gradle 8.13 由 wrapper 提供；
工程使用 AGP 8.13.2、Kotlin 2.2.21、Compose BOM 2025.10.01、Media3 1.11.1，
minSdk 26（Android 8.0）、targetSdk / compileSdk 36。

```bash
cd mobile
./gradlew :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

可用 `-PversionName=1.2.3` / `-PversionCode=10203` 覆盖版本；不传时读取仓库根目录的
`app/_version.py`。本地 `local.properties` 不要入库；用 `ANDROID_HOME` 或 `sdk.dir`
指定 SDK。

Release 构建需要签名环境变量，否则只产出 unsigned APK：

```bash
export ANDROID_KEYSTORE_PATH=/path/release.jks
export ANDROID_KEYSTORE_PASSWORD=...
export ANDROID_KEY_ALIAS=...
export ANDROID_KEY_PASSWORD=...
./gradlew :app:assembleRelease
```

## 持续集成与发布

`.github/workflows/android.yml` 只有 `workflow_dispatch`：

| 输入 | 说明 |
|---|---|
| `variant` | debug / release |
| `version` | 可选；不填读取 `app/_version.py` |
| `publish_release` | 是否把 APK 上传到 GitHub Release |
| `release_tag` | `publish_release=true` 时必填；Release 不存在时会创建 |

产物命名为 `FusionMusicPlayer-<version>-<variant>.apk`，并生成同名 `.sha256`；
release 构建还会保留 `mapping.txt`（R8 混淆映射）。

推送 `v*.*.*` tag（或手动触发 `release.yml`）时，`.github/workflows/release.yml`
会同时构建 Windows 产物和签名 Android release，并把 APK、同名 `.sha256` 与桌面产物
一起上传到同一个 GitHub Release。Android 任务同样使用下面四个 secrets；
未配置时 release 构建会明确失败，不会产出不可安装的包。

签名 secrets：

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

生成 keystore（只做一次，务必自己备份）：

```bash
keytool -genkeypair -v -keystore release.jks -alias fusion \
  -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 release.jks > release.jks.b64
```

把 base64 内容和其余三项填进仓库 Secrets；`*.jks`、`*.keystore` 已在 `.gitignore` 中。
自动更新只接受非 debug 的 APK；没有 SHA-256 时拒绝安装。

## 数据目录

App 私有目录下的 `data/` 与桌面端同名同结构：

```
files/data/config.json
files/data/credentials.enc
files/data/keys/master.key            （密钥解不开时旧文件改名 master.key.unreadable）
files/data/playlists.json / favorites.json / history.json / local.json
files/data/lyrics_overrides.json / source_health.json
files/data/backups/<时间戳>/          （导入数据包前的自动备份）
files/data/session.json / downloads.json / loudness.json
files/data/background.img
files/data/cache/{cover,lyric,media,downloads,loudness}
files/data/updates/
files/data/logs/fusion.log            （滚动 fusion.1~3.log）
```

列表封面的 Coil 磁盘缓存位于应用 `cache/cover_cache`（系统可回收），不放在 `data/`；
设置页「清封面 / 歌词」会同时清理内存缓存和这个目录。

下载默认写系统媒体库 `Music/FusionMusicPlayer`（Android 10+ 无需存储权限）；
`storage.download_dir` 以 `content://` 开头时写 SAF 目录。Android 9 及以下若授予写入权限，
则写公共 `Music/FusionMusicPlayer` 并触发媒体扫描；拒绝或系统媒体库写入失败时退到
应用专属外部目录（`Android/data/<包名>/files/Music/FusionMusicPlayer`），并在下载页提示。
不申请全盘音频 / 存储权限，本地音乐通过 SAF 目录授权。

## 权限

- `INTERNET` / `ACCESS_NETWORK_STATE`
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` / `FOREGROUND_SERVICE_DATA_SYNC`
- `POST_NOTIFICATIONS`（Android 13+，用于播放、下载与更新通知；未授权时媒体通知不会出现，可在应用「设置 → 通知」查看状态并跳转系统设置）
- `WAKE_LOCK`
- `CAMERA`（仅「从电脑扫码」页使用，不保存相机画面；`uses-feature` 标为非必需）
- `REQUEST_INSTALL_PACKAGES`（应用内更新安装 APK）
- `WRITE_EXTERNAL_STORAGE`（仅 Android 9 及以下，`maxSdkVersion=28`；用于写公共音乐目录。Android 10+ 使用 MediaStore，不申请）

不申请 `READ_MEDIA_AUDIO`。清单开启了 `usesCleartextTraffic`：部分媒体 CDN 与个别音源
接口仍是 HTTP，登录 API 走 HTTPS（凭据本身不落明文，见 [FEATURES.md](FEATURES.md#已知边界)）。

## 验证状态

当前状态记录（详表见 [FEATURES.md](FEATURES.md#验证状态)）：

- 已完成编译与打包：`:app:compileDebugKotlin`、`:app:assembleDebug` 通过，debug APK 约 27 MB。
- 已完成一轮真机冒烟：冷启动、发现页、播放、上一首 / 下一首与媒体通知。
- **仍待完整设备回归**：登录（扫码 / 网页 / 桌面扫码）、下载与 SAF、MediaStore 写入、
  Keystore、音量均衡、Material 3 改版的横屏 / 平板 / 字体放大视觉验收，
  以及近期新增的倍速、睡眠定时、歌词换源与校准、下载续传、队列多选、歌单与数据包互通。
- 两端数据包 / 歌单文件格式按桌面代码逐字段对齐，但尚未做「桌面导出 → Android 导入」的
  实机互导验证。

## 已知边界

- 第三方音乐接口不是稳定 API；客户端只做重试 / 降级，不保证永远可用。
- 官方网页登录使用系统 WebView，要求 JavaScript 与第三方 Cookie；系统 WebView 过旧或
  网易登录页改版时可能无法加载。WebView 的 Cookie 存储（`app_webview`）已从系统备份与
  设备迁移中排除。
- 凭据默认使用 Android Keystore；硬件密钥不可用时回退到便携密钥，设置页显示实际来源。
- 桌面扫码登录要求手机与电脑在同一局域网；桌面只接受私网 IPv4，不提供公网中继。
- 二维码只在 App 内扫描，没有注册自定义 scheme 深链。
- 手机与桌面共享 `MUSIC_U`；两端自动续期可能互相踢下线，需真机验证。
- 自动更新只支持侧载 APK，不上架 Google Play；需要用户允许「安装未知应用」。
- 桌面歌词、系统托盘、Win32 启动画面与全局热键不适用于 Android；
  对应能力由媒体通知 / MediaSession 承担。

## 依赖许可

见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。整体仍为 GPL-3.0-only；
音源协议来自 FMCL，详见根 [NOTICE.md](../NOTICE.md)。
