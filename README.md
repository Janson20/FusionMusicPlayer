<p align="center">
  <img src="assets/icon.png" width="104" alt="Fusion Music Player 应用图标：紫色圆角方块中的白色音符" />
</p>

<h1 align="center">Fusion Music Player</h1>

<p align="center">
  <b>Windows 桌面音乐播放器</b>：五家音源并发搜索、无版权自动跨源换源、EBU R128 音量均衡，<br />
  界面用 PySide6 + FluentUI QML 重写；同一仓库附带原生 Android 客户端。
</p>

<p align="center">
  <a href="#下载">下载</a> ·
  <a href="#界面">界面</a> ·
  <a href="#功能">功能</a> ·
  <a href="#快速开始">快速开始</a> ·
  <a href="#工作原理">工作原理</a> ·
  <a href="#数据与凭据">数据与凭据</a> ·
  <a href="#文档">文档</a> ·
  <a href="#faq">FAQ</a> ·
  <a href="#参与">参与</a>
</p>

<p align="center">
  <a href="https://github.com/Janson20/FusionMusicPlayer/releases/latest"><img src="https://img.shields.io/github/v/release/Janson20/FusionMusicPlayer?label=release" alt="最新版本" /></a>
  <a href="https://github.com/Janson20/FusionMusicPlayer/actions/workflows/ci.yml"><img src="https://github.com/Janson20/FusionMusicPlayer/actions/workflows/ci.yml/badge.svg" alt="CI 状态" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0--only-4d7cfe" alt="许可证 GPL-3.0-only" /></a>
  <a href="#下载"><img src="https://img.shields.io/badge/platform-Windows%20%7C%20Android-4d7cfe" alt="支持平台：Windows 与 Android" /></a>
  <a href="requirements.txt"><img src="https://img.shields.io/badge/python-3.12%2B-3776AB" alt="Python 3.12 或更高" /></a>
</p>

![展开播放页：大封面与逐字高亮的歌词，左侧是导航栏，底部是播放栏](docs/screenshots/now-playing.png)

**Fusion Music Player** 是一个以 Windows 为主的桌面音乐播放器：网易云、QQ 音乐、酷我、酷狗、咪咕五家音源并发搜索，当前音源没有版权时按「歌名 + 歌手 + 15 秒时长容差」自动换到能放的版本；每首歌的响度按 EBU R128 实测后拉齐到同一水平。

界面用 **PySide6 + FluentUI QML** 从零实现（不是给上游 UI 换肤），音频走 `QMediaPlayer` 流式播放，不必先整首下载。仓库里还有一份 **Kotlin + Jetpack Compose** 的 Android 客户端，两端共用同一套 JSON 数据格式、歌单格式与音源协议行为。登录凭据以 **AES-256-GCM** 加密后落在程序目录，整个应用保持绿色便携：拷走目录就带走了全部数据。

> [!IMPORTANT]
> Windows 端为稳定版；Android 端功能齐备，已通过编译与一轮真机冒烟，完整的设备回归仍在进行，见 [mobile/README.md](mobile/README.md#验证状态)。
> 版本号与产物体积以 [Releases](https://github.com/Janson20/FusionMusicPlayer/releases/latest) 与 `app/_version.py` 为准，本文不写死。
> 官方只发布 Windows x64 与 Android 8.0+ 两种产物，**macOS / Linux 请从源码运行**——启动画面与全局热键是 Windows 专属实现，其它平台会自动跳过。

---

## 下载

到 [Releases](https://github.com/Janson20/FusionMusicPlayer/releases/latest) 取最新版本，无需安装：

| 平台 | 文件 | 说明 |
|---|---|---|
| Windows x64 | `FusionMusicPlayer-<版本>-win-x64.zip` | **推荐**：便携版，解压即用，启动更快 |
| Windows x64 | `FusionMusicPlayer-<版本>-win-x64.exe` | 单文件版，一个文件即可运行，首次启动要解压到临时目录 |
| Android 8.0+ | `FusionMusicPlayer-<版本>-release.apk` | 已签名 APK，附带同名 `.sha256` |

- 解压后双击 `FusionMusicPlayer.exe` 即可，数据写在 exe 旁边的 `data/`；解压到 `Program Files` 这类只读位置时自动回退到 `%LOCALAPPDATA%\FusionMusicPlayer`。
- APK 不上架应用商店，需要允许「安装未知应用」。
- 自动更新只接受非 debug 包，下载必须通过 SHA-256 校验，替换在程序退出后执行（细节见 [自动更新](FEATURES.md#自动更新)）。

---

## 界面

窗口结构：标题栏（品牌 / 设置 / 系统按钮）→ 左侧标签页导航 → 主界面 → 底部播放栏（封面 / 传输控件 / 展开箭头）。底部栏可向上展开成「大封面 + 歌词 / 歌曲百科」的播放页。

窗口尺寸**按屏幕可用区域（已排除任务栏）计算**，不是写死的：小屏（1366×768 被任务栏吃掉一截、或者 125% 缩放）下自动缩到装得下，连最小尺寸也一起让位，免得底部播放栏被顶到屏幕外点不到。设置 / 登录窗口同理。

| 发现音乐 | 搜索 |
|---|---|
| ![发现音乐：每日推荐、推荐歌单、排行榜与最新音乐](docs/screenshots/discover.png) | ![搜索结果：按音源分页，输入框下方是搜索联想词](docs/screenshots/search.png) |

| 我的音乐 | 歌单详情 |
|---|---|
| ![我的音乐：自建歌单、我喜欢的音乐与最近播放](docs/screenshots/library.png) | ![歌单详情：封面、创建者与整张曲目列表](docs/screenshots/playlist-detail.png) |

| 展开播放页（歌词） | 展开播放页（歌曲百科） |
|---|---|
| ![展开播放页：大封面与逐字高亮的歌词](docs/screenshots/now-playing.png) | ![歌曲百科：曲风、语种、BPM、发行信息与乐评](docs/screenshots/song-wiki.png) |

| 播放队列 | 设置 |
|---|---|
| ![播放队列：当前在播曲目与后续曲目，支持多选整理](docs/screenshots/queue.png) | ![设置窗口：外观、播放、音源、账号等分区](docs/screenshots/settings.png) |

| 网易云登录 | 浅色主题 |
|---|---|
| ![网易云登录窗口：扫码、短信、网页与 Cookie 四种方式](docs/screenshots/login.png) | ![浅色主题下的发现音乐页](docs/screenshots/light-theme.png) |

| 折叠导航 | |
|---|---|
| ![导航栏折叠为图标模式后的主界面](docs/screenshots/compact-nav.png) | |

```mermaid
flowchart TB
    TITLE["标题栏：品牌 · 设置 · 系统按钮"]
    subgraph MAIN["主窗口"]
        direction LR
        NAV["左侧导航<br/>发现音乐 · 漫游 · 搜索 · 我的音乐<br/>本地音乐 · 播放队列 · 下载"]
        PAGE["内容区<br/>当前页面"]
    end
    PLAYER["底部播放栏<br/>封面 · 曲名与歌手 · 上一首 / 播放 / 下一首 · 进度 · 音量 · 更多 · 展开"]
    TITLE --> NAV
    TITLE --> PAGE
    NAV --> PLAYER
    PAGE --> PLAYER
```

主题支持跟随系统 / 浅色 / 深色三档，配 6 套预设主色（星云紫、冰川蓝、青竹、朱砂、琥珀、绯樱），也能直接改 `config.json` 的 `appearance.accent` 自定义。导航栏可折叠为图标模式；「外观 → 背景图」可以拿自己的图当窗口背景，按区域调透明度、磨砂与蒙版。

---

## 功能

| 模块 | 简介 |
|---|---|
| [音源](FEATURES.md#音源) | 网易云 / QQ / 酷我 / 酷狗 / 咪咕并发搜索，B 站参与兜底；无版权时跨源自动换源、音质逐档降级；原唱识别与置顶；音源体检按成功率自动降级 |
| [发现音乐](FEATURES.md#发现音乐) | 每日推荐、推荐歌单、排行榜与最新音乐，登录后解锁个性化推荐 |
| [播放](FEATURES.md#播放) | `QMediaPlayer` 流式播放（不必整首下载）、4 种播放模式、倍速、睡眠定时、淡入淡出、启动恢复上次播放 |
| [音量均衡](FEATURES.md#音量均衡) | EBU R128 / BS.1770-4 实测响度，本地与在线曲目统一拉齐，按峰值防削波 |
| [歌词](FEATURES.md#歌词) | LRC、翻译 / 罗马音、逐字歌词（网易云 yrc + 伪动态）、跨源兜底、手动换源与时间轴校准 |
| [网易云账号](FEATURES.md#网易云账号) | 扫码 / 短信 / 网页 / Cookie / 密码登录，自动续期，便携模式，桌面 → 手机一次性扫码移交；创建与收藏歌单同步 |
| [音乐库](FEATURES.md#音乐库) | 自建歌单、我喜欢的音乐、最近播放、本地音乐扫描与在线匹配；登录后同步网易云账号创建与收藏的歌单 |
| [歌单导入 / 导出](FEATURES.md#歌单导入--导出) | M3U8 / CSV / JSON 双向、纯文本导入，双端同一格式；匹配不到的曲目保留为占位 |
| [数据包](FEATURES.md#数据包备份--迁移) | 歌单、收藏、历史、歌词校准与音源统计打成 `.fmpbackup`，逐条 SHA-256 校验 |
| [本地音乐](FEATURES.md#本地音乐) | 系统文件夹选择器、标签 / 内嵌封面 / 同目录 `.lrc`、按歌名歌手匹配网易云 |
| [歌手 / 专辑 / 百科](FEATURES.md#歌手--专辑) | 任意歌手名 / 专辑名可点、互相跳转；歌曲百科按网易云数据展示 |
| [歌曲下载](FEATURES.md#歌曲下载) | 四档音质 + 自动、单曲另存为、批量下载、暂停续传、标签 / 封面 / 歌词、文件头与时长双校验 |
| [搜索联想](FEATURES.md#搜索联想) | 网易云「猜你想搜」+ 本地历史，键盘选择、防抖与过期响应丢弃 |
| [漫游](FEATURES.md#漫游) | 私人 FM 持续推荐流，显示推荐理由，队列见底自动续 |
| [窗口与托盘](FEATURES.md#窗口与托盘) | 关闭行为可配（询问 / 最小化到托盘 / 退出），托盘菜单控制播放 |
| [自动更新](FEATURES.md#自动更新) | 启动静默检查，下载必须通过 SHA-256，退出后替换并支持回滚 |
| [协议与隐私](legal/terms_of_use.md) | 双端首次使用及协议版本更新时需阅读并同意《用户协议》《隐私声明》，未同意前不加载主界面、不发起业务网络请求；可在设置 → 关于中再次查看 |
| [Android 客户端](mobile/README.md) | 原生 Kotlin + Compose：Media3 播放、媒体通知、SAF 本地音乐、下载、Material 3 Expressive 界面 |

完整清单（六家音源的支持范围、逐字歌词来源、下载产物开关、已知限制等）见 [FEATURES.md](FEATURES.md)。

---

## 快速开始

### 从源码运行

需要 **Python 3.12 或更高**。

Windows PowerShell：

```powershell
git clone https://github.com/Janson20/FusionMusicPlayer.git
cd FusionMusicPlayer
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
python main.py
```

macOS / Linux：

```bash
git clone https://github.com/Janson20/FusionMusicPlayer.git
cd FusionMusicPlayer
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
python main.py
```

跑起来的样子：Windows 上进程起来约 150 ms 后出现启动画面，约 1.4 秒后主窗口可交互；macOS / Linux 没有启动画面（那是纯 Win32 实现），直接进主窗口。看到左侧导航与底部播放栏、能搜索并出声，就算装好了。

`main.py` 启动前会自检依赖，缺哪个模块会直接告诉你，而不是抛一堆 ImportError。

### 数据目录

默认 `./data/`（程序所在目录），可用参数或环境变量改：

```powershell
python main.py --data-dir D:\Music\FusionData
$env:FUSION_MUSIC_HOME = "D:\Music\FusionData"; python main.py   # PowerShell
```

```bash
python main.py --data-dir /mnt/music/FusionData
FUSION_MUSIC_HOME=/mnt/music/FusionData python main.py
```

目录里每个文件的作用见 [数据目录](FEATURES.md#数据目录)。

### 依赖说明

`requirements.txt` 已装齐运行所需。其中有几项属于「装了就有，缺了降级」：

| 包 | 缺失时的表现 |
|---|---|
| `qrcode` + `pillow` | 扫码登录不可用，只能走手机号 / Cookie / 网页登录 |
| `mutagen` | 读不到本地音乐的标签与时长 |
| `playwright` | 网页登录不可用；它驱动**系统** Edge / Chrome，不额外下载 Chromium。两者都没装时执行 `playwright install chromium` |
| `pypinyin` | 中文歌单退化为字符序（默认不装，需要时 `pip install pypinyin`） |

---

## 键盘快捷键

| 快捷键 | 功能 |
|---|---|
| `Space` | 播放 / 暂停（输入框聚焦时不触发） |
| `Ctrl + ← / →` | 上一首 / 下一首 |
| `Ctrl + ↑ / ↓` | 音量 ±5 |
| `Ctrl + F` | 跳到搜索页 |
| `Esc` | 收起展开播放页 / 关掉最上面的覆盖层（歌手页 / 专辑页 / 歌单详情） |
| `Delete` / `Backspace` | 退出曲目列表的多选模式 |

**全局热键**（窗口不在前台也生效，仅 Windows；设置 → 播放 → 全局热键 里可改）：

| 默认组合 | 功能 |
|---|---|
| `Ctrl + Alt + Space` | 播放 / 暂停 |
| `Ctrl + Alt + ← / →` | 上一首 / 下一首 |
| `Ctrl + Alt + ↑ / ↓` | 音量 ±5 |
| `Ctrl + Alt + F` | 收藏当前歌曲 |
| `Ctrl + Alt + M` | 显示主窗口 |

组合键必须带至少一个修饰键；被别的程序占用时设置页会明确报出是哪一个没注册上。Android 端没有「全局热键」这个概念，等价能力由 MediaSession 与系统媒体键承担。

---

## 工作原理

```mermaid
flowchart TD
    MAIN["main.py"]
    APP["app/application.py<br/>装配 QGuiApplication 与 QML 引擎，注册 bridges"]
    UI["app/ui/*.qml<br/>Main.qml · pages/ · panels/ · components/"]
    BR["app/bridges/*.py<br/>QML ↔ Python 控制器"]
    CORE["app/core/*.py<br/>播放 / 队列 / 歌词 / 响度 / 下载 / 缓存 / 账号"]
    SRC["app/sources/*.py<br/>六家音源协议（8 个文件取自 FMCL）"]
    SEC["app/security/*.py<br/>AES-256-GCM 凭据仓库"]
    SPLASH["app/splash*.py<br/>纯 Win32 启动画面（Qt 起来之前先出画面）"]

    MAIN --> APP
    APP --> UI
    UI --> BR
    BR --> CORE
    BR --> SRC
    BR --> SEC
    MAIN -.-> SPLASH
```

- **音源层**：`sources/__init__.py` 是惰性注册表 + 跨源兜底。五家音源并发搜索，播放时先在同源按档位回退，再按兜底顺序换源重试；B 站只排在兜底链里（`FALLBACK_ONLY_SOURCES`），且它的构造需要联网抓 buvid，所以是惰性实例化的。
- **播放层**：单一队列模型 + `QMediaPlayer` 流式播放。交给 `QAudioOutput` 的音量是三个因子相乘：用户音量 × 淡入淡出 × 音量均衡增益，滑块不会被后台算出的增益顶得自己跳。
- **歌词层**：一次请求取齐逐行 + 翻译 + 罗马音 + 逐字（`yv/ytv/yrv=-1`），逐字按「时间最接近且文本一致」贴到逐行歌词上；界面用富文本逐字着色，不依赖 `TextEdit` 的 `positionToRectangle()`。
- **音量均衡**：解码出 PCM → K 加权 → 门限积分响度（LUFS）→ 按峰值防削波算增益。分析在主线程分片跑（每轮最多 8 ms），界面不卡；结果进缓存，同一首歌只算一次。
- **凭据层**：独立加密文件 + 版本化信封 + AES-256-GCM，密钥由 DPAPI 按当前用户包裹（便携模式改为裸密钥），详见 [凭据加密](FEATURES.md#凭据加密)。

启动链做了三处优化，首帧（真能用）从两秒多压到一秒半以内：`requests` 移出启动链（延迟导入代理 + 在 QML 编译期间后台预热）、页面与子窗口惰性实例化（`LazyPage.qml` / `Qt.createComponent`）、以及不依赖 Qt 的 Win32 启动画面。逐阶段实测数字与取样方法见 [启动画面与启动速度](FEATURES.md#启动画面与启动速度)。

---

## 数据与凭据

- **数据只在本机**。本项目没有自己的服务端：所有请求直接发往各音源与 GitHub Releases，歌单、历史、缓存、凭据都写在数据目录里。
- **首次使用需确认协议**。两端首次启动（以及协议版本更新后）会先展示《[用户协议](legal/terms_of_use.md)》与《[隐私声明](legal/privacy_statement.md)》全文，勾选同意后才能进入主界面；不同意将直接退出。同意记录保存在本地（桌面端为 `data/legal_acceptance.json`，Android 端为应用私有的 SharedPreferences），不随数据包迁移，也不在同意前发起业务网络请求、自动登录、更新检查或后台下载。
- **凭据加密**：AES-256-GCM 认证加密，密钥文件由 DPAPI 按当前用户包裹；开启「便携模式」后改为裸密钥，换来跨机器可移植。安全边界写在 [凭据加密](FEATURES.md#凭据加密) 里——它挡的是明文暴露，不是能读取该目录的本地攻击者。
- **日志不打印 Cookie**；服务端确认凭据失效时才清登录态，网络不通只记日志。
- **更新必须过 SHA-256**：摘要缺失、对不上、或下载地址不在 GitHub 域名内（且非 https）一律拒绝自动安装，降级为「打开发布页」。替换前整份备份程序文件，失败自动回滚，**用户数据一个字节都不动**。

---

## Android 客户端

原生 Android 客户端在 [`mobile/`](mobile/README.md)：Kotlin + Jetpack Compose + Media3，数据落在应用私有目录，沿用桌面端同名 JSON schema。已实现六音源搜索、Media3 流式播放、媒体通知、三态播放页（封面 / 歌词 / 百科）、登录与网易云账号创建 / 收藏歌单只读同步、本地音乐、下载、音量均衡、Material 3 Expressive 界面与自动更新。

```bash
cd mobile
./gradlew :app:assembleDebug      # Windows：.\gradlew.bat :app:assembleDebug
```

构建 / 签名 / 发版说明、权限与验证状态见 [mobile/README.md](mobile/README.md)，逐项细节见 [mobile/FEATURES.md](mobile/FEATURES.md)。

---

## 文档

| 入口 | 你会找到什么 |
|---|---|
| [FEATURES.md](FEATURES.md) | 桌面端逐项功能、实现取舍、数据格式、相对 FMCL 的改动与已知限制 |
| [mobile/README.md](mobile/README.md) | Android 端概览、构建与发版、权限、验证状态 |
| [mobile/FEATURES.md](mobile/FEATURES.md) | Android 端逐项功能、验证状态与边界 |
| [NOTICE.md](NOTICE.md) | 音源实现来源、相对上游的改动、为什么整体必须是 GPL |
| [mobile/THIRD_PARTY_NOTICES.md](mobile/THIRD_PARTY_NOTICES.md) | Android 依赖许可 |
| [legal/terms_of_use.md](legal/terms_of_use.md) | 用户协议：使用风险、免责、责任限制、用户赔偿及双端通用规则 |
| [legal/privacy_statement.md](legal/privacy_statement.md) | 隐私声明：本地数据、账号凭据、第三方服务、Android 权限与系统备份说明 |

---

## FAQ

**未登录能用吗？**

能。搜索、播放（最高 128K）、歌单管理、本地音乐、歌单导入导出都不需要登录。无损 / Hi-Res、翻译歌词、每日推荐与账号歌单需要对应账号或会员。扫码、短信、网页、Cookie、密码几种登录方式见 [网易云账号](FEATURES.md#网易云账号)。

**会先把整首歌下载下来再播吗？**

不会。播放走 `QMediaPlayer` 流式解码；只有音源要求自定义请求头时才先把音频落到 `data/cache/media/`，且按曲目身份命名、同一首歌只存一份。下载功能是独立的，只在你点「下载」时触发。

**为什么某首歌显示 VIP 角标，或者干脆放不了？**

音源侧的版权与会员限制照旧存在，本项目只做降级：跨源兜底会去其它平台找可用版本，按「歌名 + 歌手 + 15 秒时长容差」认定同一首歌，找不到就跳过。VIP 角标只影响显示，能不能放仍然由实际解析结果决定。

**放进 `Program Files` 后设置存哪？**

程序目录不可写时自动回退到 `%LOCALAPPDATA%\FusionMusicPlayer`（macOS 为 `~/Library/Application Support`，Linux 为 `$XDG_DATA_HOME`）。想固定位置就用 `--data-dir` 或 `FUSION_MUSIC_HOME`。

**能带走歌单和登录态吗？**

歌单 / 收藏 / 历史 / 歌词校准 / 音源统计可以打成一个 `.fmpbackup`（逐条 SHA-256，导入前自动备份）；桌面导出的 M3U8 / CSV / JSON 能直接被 Android 端导入。登录态不进数据包，换设备用「桌面 → 手机」一次性扫码移交。

**自动更新会不会偷偷装？**

不会。只提示、由你点「下载更新」与「立即安装并重启」；下载必须通过 SHA-256，替换在程序退出后执行，失败自动回滚并重新拉起旧版本。

**支持 macOS / Linux 吗？**

源码可以跑，但官方没有预编译包。启动画面与全局热键是 Windows 专属实现，其它平台没有启动画面；系统没有通知区域时（部分 Linux 桌面、离屏环境）托盘开关会自动灰掉并禁止「最小化到托盘」。打包细节见 [打包与发布细节](FEATURES.md#打包与发布细节)。

**为什么不做 QQ / 酷狗的逐字歌词？**

它们的 QRC / KRC 是加密格式，接进去就得硬编码逆向出来的密钥。本项目不引入来源不明的密钥与二进制片段，所以有意不接——逐字歌词目前只来自网易云的 yrc，其余走按行时间摊出的伪动态。

更多边界（音效、桌面歌词浮窗与系统媒体控制尚未移植，下载不分片，并发上限等）见 [已知限制](FEATURES.md#已知限制) 与 [尚未移植](FEATURES.md#尚未移植)。

---

## 参与

发现问题请开 [Issue](https://github.com/Janson20/FusionMusicPlayer/issues)，附版本（设置 → 关于）、复现步骤与 `data/logs/fusion.log` 的相关片段；日志里不会打印 Cookie，但贴之前也请自己看一眼。

**`app/sources/` 有上游基线。** 那 8 个文件取自 FMCL，只做了相对导入、延迟导入代理与 `vip` 字段三处本地改动，逐文件差异见 [NOTICE.md](NOTICE.md)；其余目录是本项目自有实现。不要提交来源不明的二进制、反编译片段或密钥。

**提交前跑 CI 同款门禁。**

```bash
python -m pyflakes main.py app/*.py app/bridges app/core app/security \
  app/sources/__init__.py app/sources/netease.py scripts tests tools
python tools/check_qml_signals.py     # QML 信号处理器静态检查，不需要 Qt 运行时
```

那 8 个上游文件有意保留了未使用导入，所以 pyflakes 门禁只覆盖本项目自有代码。

**测试在本地跑。**

```bash
python tests/test_core.py         # 核心逻辑回归，离线
python tests/test_startup.py      # 启动链回归，离线
python tests/test_ui_smoke.py     # QML 界面冒烟，需要显示环境（Linux 上用 xvfb-run）
```

提交信息用中文约定式提交：`feat: 添加新功能`、`fix(ui): 修复版本选择器显示错误`、`docs: 更新安装文档`。PR 请说明改了什么、怎么验证的；涉及界面的改动附上改动前后的截图。打包、签名与发版流程（含 `build.spec` 的三处坑）见 [打包与发布细节](FEATURES.md#打包与发布细节)。

---

## 许可

[GPL-3.0-only](LICENSE)。`app/sources/` 与 Android 端的音源协议实现移植自 [FMCL](https://github.com/Janson20/FMCL)（同为 GPL-3.0-only），因此整体必须沿用 GPL——来源与逐文件改动见 [NOTICE.md](NOTICE.md)，第三方依赖许可也写在同一份文件里，Android 依赖见 [mobile/THIRD_PARTY_NOTICES.md](mobile/THIRD_PARTY_NOTICES.md)。

本项目与网易云音乐等各音源平台无隶属关系，只调用其公开接口；使用者需自行确认行为符合当地法律与各平台条款。
