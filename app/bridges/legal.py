"""用户协议与隐私声明：读取内置文本、校验版本并持久化同意记录。"""

from __future__ import annotations

import json
import logging
import re
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path
from typing import Optional

from PySide6.QtCore import Property, QObject, Signal, Slot

from .. import paths
from ..jsonio import atomic_write_json

logger = logging.getLogger(__name__)

TERMS_FILE = "terms_of_use.md"
PRIVACY_FILE = "privacy_statement.md"
ACCEPTANCE_FILE = "legal_acceptance.json"

_VERSION_RE = re.compile(r"版本[：:]\s*\**\s*(\d+(?:\.\d+)+)")
_EFFECTIVE_RE = re.compile(r"生效日期[：:]\s*\**\s*(\d{4}-\d{2}-\d{2})")


class LegalDocumentError(RuntimeError):
    """内置法律文本缺失、无法读取或缺少版本信息。"""


@dataclass(frozen=True)
class LegalDocument:
    filename: str
    content: str
    version: str
    effective_date: str


def parse_legal_document(filename: str, content: str) -> LegalDocument:
    """从文档头部提取版本与生效日期；缺少任一项都视为文档无效。"""
    version = _VERSION_RE.search(content)
    effective = _EFFECTIVE_RE.search(content)
    if version is None or effective is None:
        raise LegalDocumentError(f"{filename} 缺少版本号或生效日期")
    return LegalDocument(
        filename=filename,
        content=content,
        version=version.group(1),
        effective_date=effective.group(1),
    )


def load_legal_document(resource_root: Path, filename: str) -> LegalDocument:
    path = Path(resource_root) / "legal" / filename
    try:
        content = path.read_text(encoding="utf-8")
    except OSError as exc:
        raise LegalDocumentError(f"无法读取 {filename}：{exc}") from exc
    if not content.strip():
        raise LegalDocumentError(f"{filename} 内容为空")
    return parse_legal_document(filename, content)


def read_acceptance(path: Path) -> dict:
    """读取同意记录；文件缺失或损坏均视为尚未同意，不阻塞启动。"""
    try:
        raw = json.loads(Path(path).read_text(encoding="utf-8") or "{}")
        return raw if isinstance(raw, dict) else {}
    except FileNotFoundError:
        return {}
    except Exception as exc:
        logger.warning("读取协议同意记录失败，将重新请求确认: %s", exc)
        return {}


class LegalController(QObject):
    """向 QML 提供协议全文、当前版本与同意状态。"""

    consented = Signal()
    declined = Signal()
    stateChanged = Signal()

    def __init__(self, resource_root: Optional[Path] = None, data_dir: Optional[Path] = None, parent=None):
        super().__init__(parent)
        self._resource_root = Path(resource_root) if resource_root else paths.resource_dir()
        self._acceptance_path = (Path(data_dir) if data_dir else paths.data_dir()) / ACCEPTANCE_FILE
        self._terms: Optional[LegalDocument] = None
        self._privacy: Optional[LegalDocument] = None
        self._load_error = ""
        self._consent_error = ""
        self._accepted_version = ""
        self._decline_sent = False
        try:
            self._terms = load_legal_document(self._resource_root, TERMS_FILE)
            self._privacy = load_legal_document(self._resource_root, PRIVACY_FILE)
        except LegalDocumentError as exc:
            self._load_error = str(exc)
            logger.error("用户协议/隐私声明加载失败: %s", exc)
        if self._available:
            self._accepted_version = str(read_acceptance(self._acceptance_path).get("accepted_version", ""))

    @property
    def _available(self) -> bool:
        return self._terms is not None and self._privacy is not None

    @Property(bool, constant=True)
    def available(self) -> bool:  # noqa: N802
        return self._available

    @Property(str, constant=True)
    def loadError(self) -> str:  # noqa: N802
        return self._load_error

    @Property(str, notify=stateChanged)
    def consentError(self) -> str:  # noqa: N802
        return self._consent_error

    @Property(str, constant=True)
    def termsText(self) -> str:  # noqa: N802
        return self._terms.content if self._terms else ""

    @Property(str, constant=True)
    def privacyText(self) -> str:  # noqa: N802
        return self._privacy.content if self._privacy else ""

    @Property(str, constant=True)
    def termsVersion(self) -> str:  # noqa: N802
        return self._terms.version if self._terms else ""

    @Property(str, constant=True)
    def privacyVersion(self) -> str:  # noqa: N802
        return self._privacy.version if self._privacy else ""

    @Property(str, constant=True)
    def termsEffectiveDate(self) -> str:  # noqa: N802
        return self._terms.effective_date if self._terms else ""

    @Property(str, constant=True)
    def privacyEffectiveDate(self) -> str:  # noqa: N802
        return self._privacy.effective_date if self._privacy else ""

    @Property(str, constant=True)
    def acceptanceKey(self) -> str:  # noqa: N802
        if not self._available:
            return ""
        return f"{self._terms.version}/{self._privacy.version}"

    @Property(bool, notify=stateChanged)
    def accepted(self) -> bool:
        return self._available and self._accepted_version == self.acceptanceKey

    @Slot(result=bool)
    def accept(self) -> bool:
        """记录当前协议版本的同意状态；写入失败时保持未同意并给出错误提示。"""
        if not self._available:
            self._consent_error = "协议文件不可用，无法继续。"
            self.stateChanged.emit()
            return False
        accepted_at = datetime.now(timezone.utc).isoformat(timespec="seconds")
        try:
            atomic_write_json(
                self._acceptance_path,
                {
                    "accepted_version": self.acceptanceKey,
                    "accepted_at": accepted_at,
                    "terms_version": self._terms.version,
                    "privacy_version": self._privacy.version,
                },
                indent=2,
            )
        except Exception as exc:
            logger.error("保存协议同意记录失败: %s", exc)
            self._consent_error = "无法保存同意记录，请检查数据目录写入权限后重试。"
            self.stateChanged.emit()
            return False
        self._accepted_version = self.acceptanceKey
        self._consent_error = ""
        self.stateChanged.emit()
        self.consented.emit()
        return True

    @Slot()
    def decline(self) -> None:
        if self._decline_sent:
            return
        self._decline_sent = True
        self.declined.emit()
