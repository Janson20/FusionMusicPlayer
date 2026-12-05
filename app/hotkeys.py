"""全局热键（Windows）。

窗口不在前台时也要能控制播放 —— 这是「后台播放」这条用户故事在桌面端缺的那一半
（Android 那边由 MediaSession / 媒体键承担）。实现走 Win32 的 RegisterHotKey：

* 用 hwnd = NULL 注册：WM_HOTKEY 会投递到**调用线程**的消息队列，Qt 的 Windows
  事件分发器会把线程消息交给已安装的 QAbstractNativeEventFilter，于是不必自己建
  一个隐藏窗口和消息循环（那套还得自己管 WNDPROC 的引用计数）。
* 注册与注销都必须在 GUI 线程：线程消息队列属于注册它的线程。
* 同一个组合键被别的程序占用时 RegisterHotKey 返回失败，这里把「哪一个键」原样
  报回界面 —— 让用户自己换一个，而不是静默失效。

非 Windows 平台直接不可用（界面里对应区块会灰掉）。这里不依赖第三方库。
"""

from __future__ import annotations

import ctypes
import logging
import sys
from typing import Any, Dict, List, Optional, Tuple

from PySide6.QtCore import QAbstractNativeEventFilter, QObject, Signal

logger = logging.getLogger(__name__)

#: 动作名（与配置键、界面文案共用一份）
ACTIONS: Tuple[Tuple[str, str], ...] = (
    ("play_pause", "播放 / 暂停"),
    ("previous", "上一首"),
    ("next", "下一首"),
    ("volume_up", "音量 +5"),
    ("volume_down", "音量 -5"),
    ("toggle_favorite", "收藏当前歌曲"),
    ("show_window", "显示主窗口"),
)

#: Win32 修饰键
MOD_ALT = 0x0001
MOD_CONTROL = 0x0002
MOD_SHIFT = 0x0004
MOD_WIN = 0x0008
MOD_NOREPEAT = 0x4000

#: 动作名 → 默认组合键（与 app/config.py 的 hotkeys 段保持一致）
DEFAULT_BINDINGS: Dict[str, str] = {
    "play_pause": "Ctrl+Alt+Space",
    "previous": "Ctrl+Alt+Left",
    "next": "Ctrl+Alt+Right",
    "volume_up": "Ctrl+Alt+Up",
    "volume_down": "Ctrl+Alt+Down",
    "toggle_favorite": "Ctrl+Alt+F",
    "show_window": "Ctrl+Alt+M",
}

#: 键名 → 虚拟键码
_VK_NAMES: Dict[str, int] = {
    "space": 0x20,
    "enter": 0x0D,
    "return": 0x0D,
    "esc": 0x1B,
    "escape": 0x1B,
    "tab": 0x09,
    "backspace": 0x08,
    "insert": 0x2D,
    "delete": 0x2E,
    "home": 0x24,
    "end": 0x23,
    "pageup": 0x21,
    "pagedown": 0x22,
    "left": 0x25,
    "up": 0x26,
    "right": 0x27,
    "down": 0x28,
    "mediaplaypause": 0xB3,
    "medianext": 0xB0,
    "mediaprev": 0xB1,
    "mediastop": 0xB2,
    "volumeup": 0xAF,
    "volumedown": 0xAE,
    "volumemute": 0xAD,
}
for _i in range(1, 13):
    _VK_NAMES[f"f{_i}"] = 0x70 + _i - 1
for _i in range(10):
    _VK_NAMES[str(_i)] = 0x30 + _i
for _code in range(ord("A"), ord("Z") + 1):
    _VK_NAMES[chr(_code).lower()] = _code

_HOTKEY_BASE_ID = 0x4D41  # "MA"


def available() -> bool:
    """当前平台支持全局热键吗。"""
    return sys.platform.startswith("win")


def parse_binding(text: str) -> Optional[Tuple[int, int]]:
    """把 Ctrl+Alt+Space 解析成 (modifiers, vk)；解析不了返回 None。"""
    raw = str(text or "").strip()
    if not raw:
        return None
    parts = [p.strip() for p in raw.replace(" ", "").split("+") if p.strip()]
    if not parts:
        return None
    modifiers = 0
    key = ""
    for part in parts:
        low = part.lower()
        if low in ("ctrl", "control"):
            modifiers |= MOD_CONTROL
        elif low in ("alt",):
            modifiers |= MOD_ALT
        elif low in ("shift",):
            modifiers |= MOD_SHIFT
        elif low in ("win", "meta", "super"):
            modifiers |= MOD_WIN
        else:
            key = low
    if not key or key not in _VK_NAMES:
        return None
    if not modifiers:
        # 裸键（比如只写 Space）会被系统当成全局抢占，太容易误触
        return None
    return (modifiers | MOD_NOREPEAT, _VK_NAMES[key])


class _NativeFilter(QAbstractNativeEventFilter):
    """把 WM_HOTKEY 翻译成动作名（运行在 GUI 线程）。"""

    #: WM_HOTKEY
    WM_HOTKEY = 0x0312

    def __init__(self, manager: "HotkeyManager"):
        super().__init__()
        self._manager = manager

    def nativeEventFilter(self, event_type, message):  # noqa: N802
        try:
            name = bytes(event_type)
        except Exception:
            name = b""
        if name != b"windows_generic_MSG" or not message:
            return False, 0
        try:
            import ctypes.wintypes as wt

            msg = ctypes.cast(int(message), ctypes.POINTER(wt.MSG)).contents
        except Exception:
            return False, 0
        if int(msg.message) != self.WM_HOTKEY:
            return False, 0
        self._manager._on_hotkey(int(msg.wParam))  # noqa: SLF001
        return True, 0


class HotkeyManager(QObject):
    """注册 / 注销全局热键，并把按下事件发成信号。"""

    #: 动作名（见 ACTIONS）
    triggered = Signal(str)
    #: 注册结果说明（失败项会被列出来）
    registrationChanged = Signal(str)

    def __init__(self, config: Any = None, parent: Optional[QObject] = None):
        super().__init__(parent)
        self._config = config
        self._registered: Dict[int, str] = {}
        self._filter: Optional[_NativeFilter] = None
        self._enabled = False

    # ── 注册 ────────────────────────────────────────────────

    def bindings(self) -> Dict[str, str]:
        """当前生效的组合键（配置里缺项时回落默认值）。"""
        out = dict(DEFAULT_BINDINGS)
        if self._config is not None:
            for name in DEFAULT_BINDINGS:
                value = self._config.get(f"hotkeys.{name}", None)
                if isinstance(value, str):
                    out[name] = value
        return out

    def enabled(self) -> bool:
        if not available():
            return False
        if self._config is None:
            return True
        return bool(self._config.get("hotkeys.enabled", True))

    def apply(self) -> List[str]:
        """按配置重新注册；返回失败动作的说明（空列表 = 全部成功）。"""
        self.stop()
        if not available():
            return []
        if not self.enabled():
            self.registrationChanged.emit("全局热键已关闭")
            return []
        app = _app_instance()
        if app is None:
            return ["程序尚未就绪，稍后再试"]
        if self._filter is None:
            self._filter = _NativeFilter(self)
            app.installNativeEventFilter(self._filter)

        failures: List[str] = []
        for index, (action, label) in enumerate(ACTIONS):
            text = str(self.bindings().get(action) or "").strip()
            if not text:
                continue
            parsed = parse_binding(text)
            if parsed is None:
                failures.append(f"{label}：{text} 不是可识别的组合键")
                continue
            modifiers, vk = parsed
            hotkey_id = _HOTKEY_BASE_ID + index
            if not _register(hotkey_id, modifiers, vk):
                failures.append(f"{label}：{text} 已被其它程序占用")
                continue
            self._registered[hotkey_id] = action
        self._enabled = True
        if failures:
            message = "全局热键注册失败：" + "；".join(failures)
        else:
            message = "全局热键已启用"
        logger.info(message)
        self.registrationChanged.emit(message)
        return failures

    def stop(self) -> None:
        for hotkey_id in list(self._registered):
            _unregister(hotkey_id)
        self._registered.clear()
        self._enabled = False

    # ── 事件 ────────────────────────────────────────────────

    def _on_hotkey(self, hotkey_id: int) -> None:
        action = self._registered.get(int(hotkey_id))
        if action:
            self.triggered.emit(action)


def _app_instance():
    try:
        from PySide6.QtGui import QGuiApplication

        return QGuiApplication.instance()
    except Exception:
        return None


def _register(hotkey_id: int, modifiers: int, vk: int) -> bool:
    if not available():
        return False
    try:
        user32 = ctypes.WinDLL("user32", use_last_error=True)
        return bool(user32.RegisterHotKey(None, int(hotkey_id), int(modifiers), int(vk)))
    except Exception as e:  # pragma: no cover - 平台相关
        logger.debug("注册热键失败: %s", e)
        return False


def _unregister(hotkey_id: int) -> None:
    if not available():
        return
    try:
        user32 = ctypes.WinDLL("user32", use_last_error=True)
        user32.UnregisterHotKey(None, int(hotkey_id))
    except Exception:  # pragma: no cover - 平台相关
        pass


def describe(action: str) -> str:
    for name, label in ACTIONS:
        if name == action:
            return label
    return action
