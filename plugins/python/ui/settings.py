# Telegyou: элементы настроек плагина (имена как в SDK exteraGram, exteraSquad, GPL-3.0).
from dataclasses import dataclass, field
from typing import Any, Callable, List, Optional


@dataclass
class Header:
    text: str
    type: str = field(default="header", init=False)


@dataclass
class Divider:
    text: Optional[str] = None
    type: str = field(default="divider", init=False)


@dataclass
class Switch:
    key: str
    text: str
    default: bool = False
    subtext: Optional[str] = None
    icon: Optional[str] = None
    on_change: Optional[Callable[[bool], None]] = None
    on_long_click: Optional[Callable] = None
    link_alias: Optional[str] = None
    type: str = field(default="switch", init=False)


@dataclass
class Input:
    key: str
    text: str
    default: str = ""
    subtext: Optional[str] = None
    icon: Optional[str] = None
    on_change: Optional[Callable[[str], None]] = None
    link_alias: Optional[str] = None
    type: str = field(default="input", init=False)


@dataclass
class EditText:
    key: str
    hint: str = ""
    default: str = ""
    multiline: bool = False
    max_length: Optional[int] = None
    mask: Optional[str] = None
    on_change: Optional[Callable[[str], None]] = None
    type: str = field(default="input", init=False)

    @property
    def text(self):
        return self.hint


@dataclass
class Selector:
    key: str
    text: str
    default: int = 0
    items: List[str] = field(default_factory=list)
    icon: Optional[str] = None
    on_change: Optional[Callable[[int], None]] = None
    link_alias: Optional[str] = None
    type: str = field(default="selector", init=False)


@dataclass
class Text:
    text: str
    icon: Optional[str] = None
    accent: bool = False
    red: bool = False
    on_click: Optional[Callable] = None
    create_sub_fragment: Optional[Callable] = None
    link_alias: Optional[str] = None
    subtext: Optional[str] = None
    type: str = field(default="text", init=False)
