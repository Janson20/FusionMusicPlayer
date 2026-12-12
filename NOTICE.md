# 来源与许可声明

## 本项目

Fusion Music Player 采用 **GPL-3.0-only** 许可（见 `LICENSE`）。

## 来自 FMCL 的部分

`app/sources/` 目录下的以下文件取自
[FMCL（Fusion Minecraft Launcher）](https://github.com/Janson20/FMCL) 的
`ui/music_source/` 包，作者 Janson20，同样以 GPL-3.0-only 发布：

| 本仓库文件 | 上游文件 | 改动 |
|---|---|---|
| `app/sources/base.py` | `ui/music_source/base.py` | 包内 import 改相对导入；`import requests` 改延迟导入代理并补 `from __future__ import annotations`（见 `app/lazy.py`） |
| `app/sources/utils.py` | `ui/music_source/utils.py` | 同上（`requests` 一处） |
| `app/sources/wy.py` | `ui/music_source/wy.py` | 同上（`requests` 一处）；解析时多填 `vip` 标记（`vip_from_fee`） |
| `app/sources/kw.py` | `ui/music_source/kw.py` | 包内 import 改相对导入；解析时多填 `vip` 标记（`vip_from_pay`） |
| `app/sources/kg.py` | `ui/music_source/kg.py` | 同上 |
| `app/sources/mg.py` | `ui/music_source/mg.py` | 包内 import 改相对导入；解析时多填 `vip` 标记（`vip_from_flags`） |
| `app/sources/tx.py` | `ui/music_source/tx.py` | 包内 import 改相对导入；解析时多填 `vip` 标记（`vip_from_pay`） |
| `app/sources/bili.py` | `ui/music_source/bili.py` | 仅把包内 import 改为相对导入 |

> 上述 `requests` 的改动只动 import 形式与注解求值时机，调用点、协议与解析逻辑
> 一字未改（`requests.get(...)`、`except requests.RequestException` 等写法照旧）。
> 目的是把 `import requests` 那 0.4 秒移出启动链，理由与实测见 [FEATURES.md 的
> 「启动画面与启动速度」](FEATURES.md#启动画面与启动速度)（[README.md](README.md#工作原理) 的
> 「工作原理」小节有摘录）。
>
> `vip` 标记是本项目新增的展示字段：只在各源解析时多算一个布尔（平台自己的
> 会员 / 付费字段），**不改变**音质判定、取播放地址与跨源兜底顺序。六家平台的
> 口径对照见 [FEATURES.md 的「音源」](FEATURES.md#音源)。

`app/sources/__init__.py` 中的跨源兜底算法（`resolve_track` /
`_quality_attempt_order` / `duration_matches` 的调用约定）同样移植自 FMCL，
但**音源注册表改为惰性实例化**——FMCL 在 import 时构造全部音源，其中
`BiliBiliMusicSource` 的构造函数会同步请求 `https://www.bilibili.com`（超时 12 秒），
导致启动阻塞。

`app/core/resolver.py` 中的音频文件头校验与时长校验判据
（`ID3` / `fLaC` / `OggS` / `MAC` / `wvpk` / `WMA` / `RIFF+WAVE` / `MP3` 裸帧 /
`ftyp`，以及 `max(10s, 期望时长 × 0.2)` 的容差）同样取自 FMCL。

> 魔术字节表在 `app/core/naming.py` 里只有一份（`sniff_audio_suffix`）：下载落盘
> 时靠它纠正扩展名，播放前 `resolver.validate_audio_file_header` 靠它拦截 HTML
> 错误页，两处必须同一套判据。

`app/core/lyrics.py` 的三个 LRC 正则与时间计算规则（毫秒右侧补零、
一行多标签展开、全局 `offset` 叠加、负值钳零）取自 FMCL 的 `ui/music_lyrics.py`。

**其余代码**（QML 界面、播放引擎、队列、歌单与历史存储、凭据加密仓库、
账号管理、缓存、桥接层、设置系统）均为本项目重新实现，未复制 FMCL 的
`customtkinter` UI 或 `pygame` 播放后端。

## Android 客户端（`mobile/`）

`mobile/` 的 Kotlin 音源协议移植自本仓库的 `app/sources/`（后者本身取自 FMCL，
GPL-3.0-only）。对应关系：

| Android 文件 | 上游实现 |
|---|---|
| `mobile/.../data/source/NeteaseSource.kt` | `app/sources/wy.py` + `app/sources/netease.py` |
| `mobile/.../data/source/QQMusicSource.kt` | `app/sources/tx.py` |
| `mobile/.../data/source/KuwoMusicSource.kt` | `app/sources/kw.py` |
| `mobile/.../data/source/KugouMusicSource.kt` | `app/sources/kg.py` |
| `mobile/.../data/source/MiguMusicSource.kt` | `app/sources/mg.py` |
| `mobile/.../data/source/BilibiliMusicSource.kt` | `app/sources/bili.py` |
| `mobile/.../data/net/Crypto.kt` | `app/sources/utils.py` |
| `mobile/.../data/lyrics/Lyrics.kt` | `app/core/lyrics.py` |
| `mobile/.../core/loudness/Loudness.kt` + `LoudnessStore.kt` | `app/core/loudness.py` + `loudness_store.py` |
| `mobile/.../playback/LoudnessService.kt` + `LoudnessAnalyzer.kt` | `app/core/loudness_service.py` + `loudness_decode.py` |
| `mobile/.../data/update/Updater.kt` + `UpdateRepository.kt` | `app/core/updater.py` + `app/bridges/update.py` |
| `mobile/.../data/source/NeteaseCatalog.kt` | `app/sources/netease.py` + `app/bridges/{artist,album,wiki}.py` |

协议常量与解析逻辑按行为对齐移植；没有加入任何来源不明的二进制或破解密钥。
Android 端第三方依赖与 jaudiotagger 的 LGPL 许可见
[`mobile/THIRD_PARTY_NOTICES.md`](mobile/THIRD_PARTY_NOTICES.md)。

---

## 为什么上游是 GPL 而本项目也是 GPL

GPL-3.0 具有传染性：分发包含 GPL 代码的衍生作品时，整体必须以 GPL-3.0 授权
并提供源码。本项目通过 `app/sources/` 直接内联了 FMCL 的网易云协议实现，
因此整体采用 GPL-3.0-only 是必须的，而非可选。

如果将来需要改用更宽松的许可（如 MIT），必须先把 `app/sources/` 中来自 FMCL
的部分替换为独立实现。

## 第三方依赖

| 依赖 | 许可 |
|---|---|
| PySide6 / Qt for Python | LGPL-3.0 / 商业 |
| [PySide6-FluentUI-QML](https://github.com/zhuzichu520/FluentUI) | MIT |
| requests | Apache-2.0 |
| cryptography | Apache-2.0 / BSD |
| mutagen | GPL-2.0-or-later |
| qrcode | BSD |
| Pillow | HPND |
| Playwright（网页登录） | Apache-2.0 |
| pypinyin（可选） | MIT |
