# Fusion Music Player

从 [FMCL](https://github.com/Janson20/FMCL) 中把音乐播放器完整拆出来，
用 **PySide6 + FluentUI QML** 重新实现的独立桌面音乐播放器。
仓库内同时包含 **Kotlin + Jetpack Compose** 的 Android 客户端（[mobile/](mobile/README.md)），
两端共享同一套 JSON 数据格式、歌单格式与音源协议行为。

网易云登录凭据以 **AES-256-GCM 认证加密**保存在**程序所在目录**下，
整个应用是绿色便携的：拷贝目录即可带走全部数据。

> 本文只写功能概览。逐项实现细节、设计取舍与已知限制见 [FEATURES.md](FEATURES.md)。

---

## 界面

完全对照设计草图：标题栏（品牌 + 设置按钮 + 系统按钮）、左侧标签页导航、
主界面、底部播放栏（封面 / 传输控件 / 展开箭头），底部栏可向上展开为
「大封面 + 歌词 / 歌曲百科」的播放页。

窗口尺寸**按屏幕可用区域（已排除任务栏）算**，不是写死的：小屏（1366×768 被
任务栏吃掉一截、或者 125% 缩放）下自动缩到装得下，连最小尺寸也一起让位，
免得底部播放栏被顶到屏幕外面点不到。设置 / 登录窗口同理。

| 发现音乐 | 搜索 |
|---|---|
| ![发现音乐](docs/screenshots/discover.png) | ![搜索](docs/screenshots/search.png) |

| 展开播放页（歌词） | 展开播放页（歌曲百科） |
|---|---|
| ![播放页](docs/screenshots/now-playing.png) | ![歌曲百科](docs/screenshots/song-wiki.png) |

| 歌单详情 | 我的音乐 |
|---|---|
| ![歌单详情](docs/screenshots/playlist-detail.png) | ![我的音乐](docs/screenshots/library.png) |

| 播放队列 | 设置 |
|---|---|
| ![播放队列](docs/screenshots/queue.png) | ![设置](docs/screenshots/settings.png) |

| 网易云登录 | 浅色主题 |
|---|---|
| ![登录](docs/screenshots/login.png) | ![浅色主题](docs/screenshots/light-theme.png) |

| 折叠导航 | |
|---|---|
| ![折叠导航](docs/screenshots/compact-nav.png) | |

```
┌──────────────────────────────────────────────────────────────┐
│ ◈ Fusion Music Player                       ⚙   −   □   ✕    │  标题栏
├────────────┬─────────────────────────────────────────────────┤
│  标签页     │                  主界面                          │
│  发现音乐   │      （发现 / 漫游 / 搜索 / 我的音乐 / 本地）      │
│  漫游       │                                                 │
│  搜索       │                                                 │
│  我的音乐   │                                                 │
│  本地音乐   │                                                 │
│  播放队列   │                                                 │
│  下载       │                                                 │
├────────────┴─────────────────────────────────────────────────┤
│ (封面) 曲名/歌手  ⏮  ▶  ⏭   ─────●─────  🔊 ────  ≡    ⌃     │  播放栏
└──────────────────────────────────────────────────────────────┘
```

支持浅色 / 深色 / 跟随系统三种主题与 6 套预设主色（改 `config.json` 的
`appearance.accent` 可以自定义），
导航栏可折叠为图标模式；「外观 → 背景图」可以拿自己的图当窗口背景，
按区域调透明度、磨砂与蒙版。

---

## 功能概览

| 模块 | 简介 |
|---|---|
| [音源](FEATURES.md#音源) | 网易云 / QQ / 酷我 / 酷狗 / 咪咕并发搜索，B 站参与兜底；无版权时跨源自动换源，音质逐档降级；原唱识别与置顶（含百度百科兜底）；音源体检按成功率自动降级 |
| [发现音乐](FEATURES.md#发现音乐) | 每日推荐、推荐歌单、排行榜与最新音乐，登录后解锁个性化推荐 |
| [播放](FEATURES.md#播放) | QMediaPlayer 流式播放（不必整首下载）、4 种播放模式、倍速、睡眠定时、淡入淡出、启动恢复上次播放 |
| [音量均衡](FEATURES.md#音量均衡) | EBU R128 / BS.1770-4 实测响度，本地与在线曲目统一拉齐，按峰值防削波 |
| [歌词](FEATURES.md#歌词) | LRC、翻译 / 罗马音、逐字歌词（网易云 yrc + 伪动态）、跨源兜底、手动换源与时间轴校准 |
| [网易云账号](FEATURES.md#网易云账号) | 扫码 / 短信 / 网页 / Cookie / 密码登录，自动续期，便携模式，桌面 → 手机一次性扫码移交 |
| [音乐库](FEATURES.md#音乐库) | 自建歌单、我喜欢的音乐、最近播放、本地音乐扫描与在线匹配 |
| [歌单导入 / 导出](FEATURES.md#歌单导入--导出) | M3U8 / CSV / JSON 双向、纯文本导入，双端同一格式；匹配不到的曲目保留为占位 |
| [数据包](FEATURES.md#数据包备份--迁移) | 歌单、收藏、历史、歌词校准与音源统计打成 `.fmpbackup`，逐条 SHA-256 校验 |
| [本地音乐](FEATURES.md#本地音乐) | 系统文件夹选择器、标签 / 内嵌封面 / 同目录 `.lrc`、按歌名歌手匹配网易云 |
| [歌手 / 专辑 / 百科](FEATURES.md#歌手--专辑) | 任意歌手名 / 专辑名可点，互相跳转；歌曲百科按网易云数据展示 |
| [歌曲下载](FEATURES.md#歌曲下载) | 四档音质 + 自动、单曲另存为、批量下载、暂停续传、标签 / 封面 / 歌词、文件头与时长双校验 |
| [搜索联想](FEATURES.md#搜索联想) | 网易云「猜你想搜」+ 本地历史，键盘选择、防抖与过期响应丢弃 |
| [漫游](FEATURES.md#漫游) | 私人 FM 持续推荐流，显示推荐理由，队列见底自动续 |
| [窗口与托盘](FEATURES.md#窗口与托盘) | 关闭行为可配（询问 / 最小化到托盘 / 退出），托盘菜单控制播放 |
| [自动更新](FEATURES.md#自动更新) | 启动静默检查，下载必须通过 SHA-256，退出后替换并支持回滚 |
| [Android 客户端](mobile/README.md) | 原生 Kotlin + Compose：Media3 播放、媒体通知、SAF 本地音乐、下载、Material 3 界面 |

完整清单（含 6 个音源支持范围、逐字歌词来源、下载产物开关等）见
[FEATURES.md](FEATURES.md)。

---

## 快速开始

```bash
pip install -r requirements.txt
python main.py
```

网页登录用 Playwright 驱动系统 Edge / Chrome，不额外下载 Chromium；两者都没有时执行
`playwright install chromium`。

数据默认落在 `./data/`；也可以用参数或环境变量指定：

```bash
python main.py --data-dir D:\Music\FusionData
set FUSION_MUSIC_HOME=D:\Music\FusionData && python main.py
```

### 可选依赖

* `pypinyin` —— 中文歌单按拼音排序（缺失时退化为字符序）
* `qrcode` + `pillow` —— **扫码登录必需**，缺失时只能用手机号或 Cookie 登录
* `mutagen` —— 读取本地音乐标签与时长；缺失时无法读取标签与时长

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

组合键必须带至少一个修饰键；被别的程序占用时设置页会明确报出是哪一个没注册上。
Android 端没有「全局热键」这个概念，等价能力由 MediaSession 与系统媒体键承担。

---

## 开发与测试

```bash
python main.py                       # 运行
python tests/test_core.py            # 核心逻辑回归（离线，121 项）
python tests/test_startup.py         # 启动链回归（离线：启动画面资源 / 延迟导入 / 计时）
python tests/test_ui_smoke.py        # QML 界面冒烟（需要显示环境）
python tools/check_qml_signals.py    # QML 信号处理器静态检查
```

量启动耗时、复核实现细节用的探测脚本，以及测试覆盖说明、启动链优化取舍、
数据目录与凭据加密的实现细节，统一见 [FEATURES.md](FEATURES.md#开发与验证)。

代码风格（与 CI 一致）：

```bash
python -m pyflakes main.py app/*.py app/bridges app/core app/security \
  app/sources/__init__.py app/sources/netease.py scripts tests tools
```

> `app/sources/` 下取自 FMCL 的 8 个文件以上游代码为基线，只做了两类本地改动：
> 包内 import 改相对导入（`requests` 改延迟代理），以及解析时多填一个 `vip`
> 角标字段（不参与取地址与兜底）。上游原有的未使用导入与变量仍有意保留，
> 因此 `pyflakes` 会报出它们；CI 也只对本项目自有代码做门禁。
>
> 例外是 `base.py` / `utils.py` / `wy.py` 以及 `core/cache.py` / `core/downloader.py` /
> `core/updater.py` 里的 `import requests`：为把 0.4 秒的导入开销移出启动链，
> 它换成了 `from ..lazy import requests` 的延迟代理；前三个取自 FMCL 的文件还补上了
> `from __future__ import annotations`。逻辑与调用点均未改动，六处都已在文件头注明。

---

## 打包与发布

```bash
pip install -r requirements-dev.txt
python -m PyInstaller build.spec --noconfirm            # 目录模式，启动快
$env:FMP_ONEFILE="1"; python -m PyInstaller build.spec  # 单文件模式
python tools/audit_bundle.py dist/FusionMusicPlayer     # 校验依赖是否齐全
```

产物在 `dist/`。目录模式约 204 MB，单文件模式约 100 MB 出头。

一条命令完成发版：

```bash
python scripts/release.py patch          # 1.0.0 -> 1.0.1
python scripts/release.py minor          # 1.0.0 -> 1.1.0
python scripts/release.py major          # 1.0.0 -> 2.0.0
python scripts/release.py 1.2.3          # 指定版本号
python scripts/release.py patch --dry-run   # 只预览
python scripts/release.py patch -y          # 跳过确认
```

推送 `v*.*.*` tag 后 GitHub Actions 自动执行
`build-windows / build-android → release`，把 Windows 两种产物与签名 APK
（含同名 `.sha256`）发布到同一个 Release：

| 文件 | 说明 |
|---|---|
| `FusionMusicPlayer-<版本>-win-x64.zip` | 便携版，解压即用，启动更快 |
| `FusionMusicPlayer-<版本>-win-x64.exe` | 单文件版，首次启动需解压，稍慢 |
| `FusionMusicPlayer-<版本>-release.apk` | 已签名 Android APK（Android 8.0+） |

打包细节（`build.spec` 的三处坑、资源路径、CI 门禁范围、发版流程）见
[FEATURES.md](FEATURES.md#打包与发布细节)。macOS / Linux 未提供预编译包，
从源码运行即可。

---

## Android 客户端

原生 Android 客户端在 [`mobile/`](mobile/README.md)，Kotlin + Jetpack Compose + Media3，
数据落在应用私有目录，沿用桌面端同名 JSON schema。已实现六音源搜索、
Media3 流式播放、媒体通知、三态播放页（封面 / 歌词 / 百科）、登录、
本地音乐、下载、音量均衡、Material 3 界面与自动更新。

构建：

```bash
cd mobile
./gradlew :app:assembleDebug
```

功能清单、构建 / 签名 / 发版说明、权限与验证状态见
[mobile/README.md](mobile/README.md)，逐项细节见
[mobile/FEATURES.md](mobile/FEATURES.md)。

---

## 文档

| 文档 | 内容 |
|---|---|
| [FEATURES.md](FEATURES.md) | 桌面端逐项功能、实现细节、设计取舍、已知限制 |
| [mobile/README.md](mobile/README.md) | Android 端概览、构建与发版 |
| [mobile/FEATURES.md](mobile/FEATURES.md) | Android 端逐项功能、验证状态与边界 |
| [NOTICE.md](NOTICE.md) | 音源实现来源与第三方许可 |
| [mobile/THIRD_PARTY_NOTICES.md](mobile/THIRD_PARTY_NOTICES.md) | Android 依赖许可 |

---

## 许可

GPL-3.0-only。音源实现来自 FMCL，详见 [NOTICE.md](NOTICE.md)。
