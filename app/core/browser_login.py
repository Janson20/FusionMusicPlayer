"""通过真实浏览器完成网易云登录，并读取登录 Cookie。

这里不模拟网易的登录协议，也不伪造 IP / 设备指纹：用 Edge 或 Chrome 打开
官方登录页，由用户在页面里完成短信或扫码登录，登录成功后从浏览器上下文
读取 HttpOnly 的 MUSIC_U 等 Cookie，交给现有 AccountManager 保存。

Playwright 只负责驱动浏览器和读取 Cookie，不自动填写手机号、验证码或密码。
"""

from __future__ import annotations

import logging
import time
from typing import Any, Dict, Iterable, Optional

logger = logging.getLogger(__name__)

LOGIN_URL = "https://music.163.com/login?targetUrl=/"
COOKIE_HOST = "music.163.com"
DEFAULT_TIMEOUT_SECONDS = 10 * 60
POLL_INTERVAL_SECONDS = 1.0


class BrowserLoginError(RuntimeError):
    """网页登录失败，message 可直接展示给用户。"""


def login_with_browser(
    timeout_seconds: int = DEFAULT_TIMEOUT_SECONDS,
    cancel: Optional[Any] = None,
) -> str:
    """打开浏览器等待用户登录，返回可导入的 Cookie 字符串。

    cancel 只需要提供 is_set()（threading.Event 即可）；调用方关闭
    登录窗口时置位，轮询会在 1 秒内退出并关闭浏览器。
    """
    try:
        from playwright.sync_api import Error as PlaywrightError
        from playwright.sync_api import sync_playwright
    except Exception as exc:  # pragma: no cover - 依赖缺失时给出可操作提示
        raise BrowserLoginError(
            "未安装 Playwright，无法使用网页登录。请执行：pip install playwright"
        ) from exc

    with sync_playwright() as playwright:
        browser = _launch_browser(playwright)
        try:
            context = browser.new_context(no_viewport=True)
            page = context.new_page()
            try:
                page.goto(LOGIN_URL, wait_until="domcontentloaded", timeout=60_000)
                page.bring_to_front()
            except PlaywrightError as exc:
                raise BrowserLoginError("无法打开网易云登录页，请检查网络后重试") from exc

            deadline = time.monotonic() + max(30, int(timeout_seconds))
            while time.monotonic() < deadline:
                if cancel is not None and cancel.is_set():
                    raise BrowserLoginError("已取消网页登录")
                try:
                    if not context.pages:
                        raise BrowserLoginError("浏览器窗口已关闭，请重新发起网页登录")
                    cookies = context.cookies()
                except PlaywrightError as exc:
                    raise BrowserLoginError("浏览器窗口已关闭，请重新发起网页登录") from exc
                if _has_music_u(cookies):
                    # 登录成功时 __csrf / NMTID 可能比 MUSIC_U 晚一点写入。
                    try:
                        page.wait_for_timeout(1200)
                    except PlaywrightError:
                        pass
                    cookie = _cookie_string(context.cookies())
                    if not cookie:
                        raise BrowserLoginError("网页登录成功，但没有读到可用的 Cookie")
                    return cookie
                time.sleep(POLL_INTERVAL_SECONDS)

            raise BrowserLoginError("等待网页登录超时（10 分钟），请重新发起")
        finally:
            try:
                browser.close()
            except Exception:
                logger.debug("关闭网页登录浏览器失败", exc_info=True)


def _launch_browser(playwright: Any) -> Any:
    """优先用系统 Edge/Chrome，避免要求用户再下载 Chromium。"""
    for options in (
        {"channel": "msedge"},
        {"channel": "chrome"},
        {},
    ):
        try:
            return playwright.chromium.launch(headless=False, **options)
        except Exception:
            continue
    raise BrowserLoginError(
        "无法启动 Edge / Chrome。请安装 Microsoft Edge，"
        "或执行 playwright install chromium 后重试。"
    )


def _has_music_u(cookies: Iterable[Dict[str, Any]]) -> bool:
    return any(
        str(cookie.get("name") or "") == "MUSIC_U"
        and bool(cookie.get("value"))
        and _is_music_cookie(cookie)
        for cookie in cookies
    )


def _is_music_cookie(cookie: Dict[str, Any]) -> bool:
    domain = str(cookie.get("domain") or "").lstrip(".").lower()
    return domain == COOKIE_HOST


def _cookie_string(cookies: Iterable[Dict[str, Any]]) -> str:
    pairs: Dict[str, str] = {}
    for cookie in cookies:
        if not _is_music_cookie(cookie):
            continue
        name = str(cookie.get("name") or "").strip()
        value = cookie.get("value")
        if name and value is not None:
            pairs[name] = str(value)
    return "; ".join(f"{name}={value}" for name, value in pairs.items())
