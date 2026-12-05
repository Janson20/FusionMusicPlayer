# Fusion Music Player — Android（mobile/）

原生 Android 客户端，Kotlin + Jetpack Compose + Media3。两端共享同一套 JSON 数据 schema 与音源协议行为；桌面端提供手机扫码登录的一次性凭据移交。

## 当前状态

已完成：

- Material 3 界面：完整明暗色板与 6 套强调色、大标题顶栏、自适应底部导航 / 平板 NavigationRail、分组设置卡片、可拖动排序的队列底部弹层；本地音乐并入「我的」。
- 启动图标与启动画面图标均由桌面端 assets/icon.ico 生成，保持两端一致；启动画面不额外绘制单色音符。
- 封面统一走进程级 Coil ImageLoader：按实际显示尺寸解码、关闭淡入，20% 内存缓存 + 256 MB 磁盘缓存；网易云封面同时请求 CDN 对应尺寸的缩略图，列表数据到达后按同一像素尺寸预加载，滑到该行时直接命中缓存。
- 发现、漫游、歌单、专辑、歌手页使用进程级内存缓存（歌单/发现/漫游 20 分钟 TTL）；重新进入页面先同步渲染旧数据，不再闪一次加载态，过期后只在后台静默刷新。
- 迷你播放器独立订阅播放进度，主页面不再每 250 ms 重组整个 NavHost；滚动列表时不会跟着进度回调反复重组。
- 背景图磨砂改为 IO 线程预模糊成小图并缓存，滚动时不再对全屏图片做逐帧 RenderEffect。
- 六个在线音源：网易云、QQ、酷我、酷狗、咪咕、B 站（B 站仅参与跨源兜底）；音源优先级影响搜索排序与跨源兜底。
- 网易云 eapi/weapi 加密、搜索、播放地址、歌词 bundle、扫码/Cookie 登录、官方网页 WebView 登录、资料与远程歌单。
- 会员标签以网易云 vip/info 权益接口为准，account.vipType 优先于 profile.vipType 位掩码；黑胶SVIP、黑胶VIP、音乐包分开显示。
- 歌曲 VIP 标记：列表行、迷你播放器与播放页按各平台自己的权限字段显示金色「VIP」角标（网易云仅 fee=1 会员专享，QQ pay、酷狗 PayType、酷我 payInfo、咪咕 vipType），与桌面端同一套映射（根 README「歌曲 VIP 标记」）。标记只用于显示，不参与取播放地址。
- 官方网页 WebView 登录：在网易云官方登录页完成短信/扫码，自动读取 CookieManager 中的 MUSIC_U 并导入，避开协议登录风控。
- 从桌面扫码登录：CameraX + ZXing 扫描桌面生成的一次性二维码，AES-256-GCM 解密后导入登录态；二维码 180 秒有效、单次使用，需同一 Wi-Fi。
- 搜索建议（网易云联想）、搜索历史、音源筛选、批量下载；搜索/我的/歌单详情支持多选加入队列、下载或自建歌单。
- Media3 播放服务、媒体通知（上一首 / 播放暂停 / 下一首）、四模式队列、跨源兜底、实际音质上报、会话恢复、切歌淡入与快进/快退步长。
- 播放选项（播放页控制区右侧「调节」按钮）：**倍速** 0.75 / 1.0 / 1.25 / 1.5 / 2.0（Media3 保持音高，换曲与重启都保留）；**睡眠定时** 10–90 分钟或「播完当前曲目后暂停」，到点淡出 5 秒再暂停、只暂停不清队列，播放页会显示剩余时间。
- 播放队列为可拖动的底部弹层，长按拖动排序；队列行只保留歌名、歌手、时长与溢出菜单，移除操作放在菜单里。**多选**模式（标题栏清单图标）下可勾选 / 全选 / 收藏选中 / 批量移除，多选时拖动排序自动让位，退出后双击播放与拖动照旧。
- 播放页默认显示封面；轻点封面进入歌词；顶部「封面 / 歌词 / 百科」标签可直接切换；手机布局下轻点歌词/百科空白区域可回到封面；平板或宽屏下封面固定在左栏，歌词/百科在右栏。
- 媒体通知使用独立 fusion_playback 通知渠道，暂停/解析中仍保留播放控制；设置页会显示通知是否开启并可直接跳转系统通知设置。
- LRC/YRC 解析、翻译/罗马音、伪动态逐字、Compose 逐字着色、本地音频同目录 `.lrc` 边车优先。
- **跨源歌词兜底**：本曲音源没有歌词时按「歌名 + 歌手 + 时长」去其它音源找一份（可在设置里关）；歌词页顶部工具条显示来源，并提供「换歌词」（列出其它音源候选、首行预览）、「-0.1s / +0.1s」时间轴校准与「恢复自动」。手动挑中的歌词连文本一起存下来，偏移按曲目单独记，行与逐字一起平移。
- 我喜欢的音乐、最近播放、自建歌单；发现页推荐/排行榜/新歌；漫游；歌单详情。
- 歌手页、专辑页、歌曲百科：网易云曲目直用 id，其它音源按「歌名 + 歌手 + 时长」定位；原唱标记采用「被翻唱引用的锚点 > 干净锚点 > 有效发布日期最早」的启发式。
- SAF 本地音乐扫描、标签/内嵌封面、在线匹配、本地播放。
- 下载服务：音质降级、文件头/时长校验、标签/封面/歌词、MediaStore/SAF 落盘、任务页、下载后打开文件、可选加入本地曲库。
- **下载暂停 / 继续 / 断点续传**：任务行可暂停（半成品与续传信息留在 `data/cache/downloads/<id>.part` 与 `.part.json`），继续时带 `Range` 从断点接着下；服务端回 206 且 `Content-Range` 起点、总大小都与记录一致才拼接，回了 200 就从头写。程序被中断后重开，带续传信息的任务恢复成「已暂停」；只清理超过 7 天没动过或没有续传信息的半成品。
- Android Keystore / 便携密钥两种凭据保存方式。
- 音量均衡：EBU R128 / BS.1770-4 的 K 加权、400 ms 块 / 100 ms 步进、绝对/相对门限；MediaCodec 解码测量，在线地址最多取前 24 MB；结果缓存到 `data/loudness.json`，播放时经 Media3 `GainProcessor` 应用，并支持目标响度、预增益、是否允许抬升、分析范围、下一首预取、音源级兜底和统计。
- 设置：主题/强调色、自定义背景图/不透明度/磨砂/蒙版、顶栏/底栏透明度、音质、音量/静音、淡入、快退步长、音源开关与优先级、歌词开关/字号/对齐、下载音质/模板/标签/封面/歌词/并发/同名策略、缓存大小与清理、SAF 下载目录、通知权限入口、代理/超时、日志分享、恢复默认、自动更新；设置页改为 Material 3 分组卡片。
- 自动更新：GitHub Releases 检查、预发布开关、APK 下载进度、SHA-256（GitHub digest 或 `.sha256` 资产）校验、PackageInstaller 安装、未知来源授权引导；调试构建不会尝试覆盖安装。
- GitHub Actions 手动构建：debug/release、可选版本号、Release 上传、APK 重命名与 `.sha256` 生成。
- 歌单文件互通：M3U8（`#FUSION` 注释带音源身份）/ CSV（UTF-8 BOM、固定表头）/ JSON（`fusion-playlist`，schema_version 1）/ 纯文本（`歌手 - 歌名`）导入与导出，格式与桌面端逐字段一致；SAF 选文件，解析前按 UTF-8(BOM) → UTF-16 → GB18030 解码。
- 歌单导入匹配：TrackMatcher 按「歌名 + 歌手 + 时长」打分（与桌面端 `app/core/trackmatch.py` 同一套规则），最多 4 个启用音源按优先级 + 健康度搜索；匹配不到保留 `source=unmatched`、`missing=true` 的占位曲目，可在曲目菜单「重新匹配这首歌」。
- 数据包（备份 / 迁移）：`manifest.json` + playlists / favorites / history / lyrics_overrides / source_health（可选 config.json）的 zip；manifest 记录每个文件的 size 与 sha256，逐条校验、任何不符整包拒绝；导入前自动备份到 `data/backups/<时间戳>/`，支持合并与整体替换。
- 歌词覆盖：`data/lyrics_overrides.json` 按曲目 uid 保存手动换源歌词与 ±60 秒时间轴校准（与桌面端同一 schema），原子写、文本上限 512 KB；数据包导入后会通知正在播放的服务重载覆盖。
- 音源体检：搜索按「接口通没通」记一次（空结果算成功）；播放按「整首歌能不能放出来」记一次（任意一档取到地址就算成功，缺某个档位不算失败），兜底按每个源的一次尝试记一次。样本 ≥ 8 且成功率 < 50% 判「近期不可用」，跨源兜底自动排到最后（只降级不剔除，可在设置里关闭自动降级）；设置 → 音源可逐项或全部重置。

尚未验证或仍待打磨：

- **Material 3 改版只完成编译、打包与静态检查**，尚未在真机上做视觉验收；横屏、平板双栏、字体放大和相机取景仍需实机检查。
- **只完成过一轮真机冒烟**：Gradle 编译、debug APK、R8 release 打包、冷启动、发现页、播放、上一首/下一首和媒体通知控制已验证；网易扫码登录、桌面扫码登录、官方网页 WebView 登录与 Cookie 提取、相机解码、下载、SAF、MediaStore、jaudiotagger、Keystore 与音量均衡仍需要完整设备回归。
- 本轮封面预加载、页面内存缓存与播放进度隔离只完成编译和打包，滚动帧率、返回页面是否仍触发网络请求、以及低端机内存占用需要在真机上回归。
- 部分音源（QQ 签名兜底、B 站）边界；通知封面首次播放时仍可能先用远程 URI，下载完成后缓存供后续使用；没有设备回归。
- 自定义下载目录的 SAF 授权可能被系统或文件提供方回收；下载失败会在任务页显示错误，重新在「设置 → 存储与缓存 → 下载目录」选择目录即可。
- 下载歌词优先写 `MediaStore.Files` 的 `Music/FusionMusicPlayer`，系统不允许时退到 `Download/FusionMusicPlayer`；歌词写入失败只记日志，不会把已完成的音频任务标记为失败。
- 原唱标记没有移植桌面的策展表、百科兜底和全部特殊规则；当前是结果页内的启发式。
- VIP 标记按平台返回的权限字段判定，账号本身有会员时角标仍然显示（它说明的是歌曲档位，不代表当前账号不能放）；平台接口缺字段时可能漏标，不会凭空补标。
- 桌面歌词浮窗、系统托盘、Win32 启动画面与全局热键不适用于 Android；桌面端的全局热键已实现，Android 的等价能力由 MediaSession 与系统媒体键承担。
- **本轮新增功能只完成编译与打包**（`:app:compileDebugKotlin`、`:app:assembleDebug` 均通过，APK 约 28 MB）：播放倍速、睡眠定时、歌词换源与校准、下载暂停续传、队列多选、歌单导入导出、数据包导入导出、音源体检与「未匹配」占位曲目都还需要真机回归（SAF 选择器、导入耗时、后台下载暂停、睡眠定时淡出听感）。
- 两端数据包 / 歌单文件格式是按桌面代码逐字段对齐的（manifest、`#FUSION:`、CSV 表头、JSON schema、合并规则），但尚未做「桌面导出 → Android 导入」的实机互导验证。
- GitHub Actions 的 Android 手动构建已跑通；`release.yml` 的 tag 发版流程仍需首次实跑，按日志校验签名、APK 资产和桌面产物是否都进入同一个 Release。

这份状态会随实现更新；没有验证过的项不会写成已完成。

## 构建

需要 JDK 17、Android SDK Platform 36、Build-Tools 36.0.0。

```bash
cd mobile
./gradlew :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

本地 `local.properties` 不要入库；用 `ANDROID_HOME` 或 `sdk.dir` 指定 SDK。

Release 构建需要签名环境变量，否则只产出 unsigned APK：

```bash
export ANDROID_KEYSTORE_PATH=/path/release.jks
export ANDROID_KEYSTORE_PASSWORD=...
export ANDROID_KEY_ALIAS=...
export ANDROID_KEY_PASSWORD=...
./gradlew :app:assembleRelease
```

## GitHub Actions（手动触发与发版）

`.github/workflows/android.yml` 只有 `workflow_dispatch`：

| 输入 | 说明 |
|---|---|
| `variant` | debug / release |
| `version` | 可选；不填读取 `app/_version.py` |
| `publish_release` | 是否把 APK 上传到 GitHub Release |
| `release_tag` | publish_release=true 时必填；Release 不存在时会创建 |

推送 `v*.*.*` tag 时，`.github/workflows/release.yml` 会同时构建 Windows 产物和签名 Android release，并把 APK、同名 `.sha256` 与桌面产物一起上传到同一个 GitHub Release。Android 任务同样使用下面四个 secrets；tag 版本号会同时传给 Windows 和 Android 构建。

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

把 base64 内容和三个密码填进仓库 Secrets；`*.jks`、`*.keystore` 已在 `.gitignore` 中。

发布资产命名为 `FusionMusicPlayer-<version>-<variant>.apk`，并生成同名 `.sha256`。自动更新只接受非 debug 的 APK；没有 SHA-256 时拒绝安装。

## 数据目录

App 私有目录下的 `data/` 与桌面端同名同结构：

```
files/data/config.json
files/data/credentials.enc
files/data/keys/master.key
files/data/playlists.json / favorites.json / history.json / local.json
files/data/lyrics_overrides.json / source_health.json
files/data/backups/<时间戳>/（导入数据包前的自动备份）
files/data/session.json
files/data/downloads.json
files/data/loudness.json
files/data/background.img
files/data/cache/{cover,lyric,media,downloads,loudness}
files/data/updates/
files/data/logs/fusion.log
```

列表封面的 Coil 磁盘缓存位于应用 `cache/cover_cache`（系统可回收），不放在 `data/`；设置页「清封面/歌词」会同时清理内存缓存和这个目录。

下载默认写系统媒体库 `Music/FusionMusicPlayer`（Android 10+ 无需存储权限）；`storage.download_dir` 以 `content://` 开头时写 SAF 目录。Android 9 及以下若授予写入权限，则写公共 `Music/FusionMusicPlayer` 并触发媒体扫描；拒绝时自动退到应用专属外部目录。系统媒体库写入失败时也会退到应用专属外部目录，并在下载任务页显示提示，不会直接把已下载音频丢掉。不申请全盘音频/存储权限，本地音乐通过 SAF 目录授权。

## 权限

- INTERNET / ACCESS_NETWORK_STATE
- FOREGROUND_SERVICE / FOREGROUND_SERVICE_MEDIA_PLAYBACK / FOREGROUND_SERVICE_DATA_SYNC
- POST_NOTIFICATIONS（Android 13+，用于播放、下载与更新通知）；未授权时媒体通知不会出现，可在应用「设置 → 通知」查看状态并跳转系统设置。
- WAKE_LOCK
- CAMERA（仅「从电脑扫码」页使用，不保存相机画面）
- REQUEST_INSTALL_PACKAGES（应用内更新安装 APK）
- WRITE_EXTERNAL_STORAGE（仅 Android 9 及以下，`maxSdkVersion=28`；用于写公共音乐目录。Android 10+ 使用 MediaStore，不申请）

不申请 READ_MEDIA_AUDIO / WRITE_EXTERNAL_STORAGE。

## 已知边界

- 第三方音乐接口不是稳定 API；客户端只做重试/降级，不保证永远可用。
- 官方网页登录使用系统 WebView，要求 JavaScript 与第三方 Cookie；系统 WebView 过旧或网易登录页改版时可能无法加载，需要更新 Android System WebView。WebView 的 Cookie 存储（app_webview）已从系统备份与设备迁移中排除。
- 凭据默认使用 Android Keystore；若硬件密钥不可用，会自动回退到便携密钥保存，设置页会显示实际密钥来源。两种方式都失败时登录页会显示具体原因。
- 桌面扫码登录要求手机与电脑在同一局域网；桌面只接受私网 IPv4，不提供公网中继。
- 二维码只在 App 内扫描；没有注册系统深链。自定义 scheme 可能被恶意 App 抢注，因此不把携带临时密钥的二维码交给系统相机/第三方扫码器。
- 手机与桌面共享 `MUSIC_U`；如果网易续期会立即作废旧 token，两端自动续期可能互相踢下线，需真机验证。
- 部分媒体 CDN 仍是 http；客户端 API/登录强制 HTTPS，媒体允许明文以保证兼容（凭据不走明文）。
- 标签写入使用 jaudiotagger 3.0.1（LGPL-3.0），只走二进制 Artwork，不调用 AWT 图像接口；写入失败不影响音频下载。
- 自动更新只支持侧载 APK，不上架 Google Play；需要用户允许「安装未知应用」。
- 音量均衡对在线曲目先下载最多 24 MB 再解码，长曲目标记为「前一段」并使用更保守的峰值上限；测量失败会缓存 24 小时再重试。
- 桌面歌词、系统托盘、Win32 启动画面不适用于 Android；对应能力由媒体通知/MediaSession 承担。

## 依赖许可

见 `THIRD_PARTY_NOTICES.md`。整体仍为 GPL-3.0-only；音源协议来自 FMCL，详见根 `NOTICE.md`。
