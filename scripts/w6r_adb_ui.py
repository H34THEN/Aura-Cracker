#!/usr/bin/env python3
"""Minimal ADB UIAutomator helper for W6R physical acceptance on A024."""

from __future__ import annotations

import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from dataclasses import dataclass


def adb(*args: str) -> str:
    cmd = ["adb", *args]
    return subprocess.check_output(cmd, text=True, stderr=subprocess.STDOUT).strip()


def launch_app() -> None:
    adb("shell", "am", "start", "-n", "com.h34then.auracracker/.MainActivity")


@dataclass
class UiNode:
    text: str
    desc: str
    bounds: tuple[int, int, int, int]
    clickable: bool

    @property
    def center(self) -> tuple[int, int]:
        x1, y1, x2, y2 = self.bounds
        return (x1 + x2) // 2, (y1 + y2) // 2

    def matches(self, needle: str) -> bool:
        n = needle.lower()
        return n in self.text.lower() or n in self.desc.lower()


def dump_nodes(retries: int = 3) -> list[UiNode]:
    for attempt in range(retries):
        try:
            adb("shell", "uiautomator", "dump", "/sdcard/w6r-ui.xml")
            raw = adb("shell", "cat", "/sdcard/w6r-ui.xml")
            root = ET.fromstring(raw)
            nodes: list[UiNode] = []
            for node in root.iter("node"):
                bounds_raw = node.attrib.get("bounds", "")
                m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", bounds_raw)
                if not m:
                    continue
                b = tuple(int(g) for g in m.groups())
                if b[2] - b[0] < 2 or b[3] - b[1] < 2:
                    continue
                nodes.append(
                    UiNode(
                        text=node.attrib.get("text", ""),
                        desc=node.attrib.get("content-desc", ""),
                        bounds=b,  # type: ignore[arg-type]
                        clickable=node.attrib.get("clickable", "false") == "true",
                    )
                )
            return nodes
        except subprocess.CalledProcessError:
            time.sleep(0.8 + attempt * 0.5)
    raise RuntimeError("uiautomator dump failed")


def find_node(nodes: list[UiNode], needle: str, clickable_only: bool = False) -> UiNode | None:
    matches = [n for n in nodes if n.matches(needle) and (not clickable_only or n.clickable)]
    if not matches:
        matches = [n for n in nodes if n.matches(needle)]
    if not matches:
        return None
    # Prefer clickable nodes with visible text
    matches.sort(key=lambda n: (not n.clickable, -len(n.text)))
    return matches[0]


def tap(x: int, y: int) -> None:
    adb("shell", "input", "tap", str(x), str(y))


def tap_text(needle: str, clickable_only: bool = True, retries: int = 4) -> bool:
    for _ in range(retries):
        launch_app()
        time.sleep(0.6)
        node = find_node(dump_nodes(), needle, clickable_only=clickable_only)
        if node:
            x, y = node.center
            tap(x, y)
            time.sleep(0.8)
            return True
        time.sleep(0.5)
    return False


def tap_tab(route: str) -> None:
    tabs = {"today": (158, 2760), "track": (473, 2760), "sync": (788, 2760), "settings": (1103, 2760)}
    x, y = tabs[route.lower()]
    launch_app()
    time.sleep(0.4)
    tap(x, y)
    time.sleep(0.8)


def input_text(value: str) -> None:
    escaped = value.replace(" ", "%s").replace("'", "\\'")
    adb("shell", "input", "text", escaped)


def press_enter() -> None:
    adb("shell", "input", "keyevent", "66")


def texts_on_screen() -> list[str]:
    out: list[str] = []
    for n in dump_nodes():
        if n.text:
            out.append(n.text)
        if n.desc and n.desc not in out:
            out.append(n.desc)
    return out


def main() -> None:
    if len(sys.argv) < 2:
        print("usage: w6r_adb_ui.py dump|tap <text>|tab <today|track|sync|settings>|text <value>")
        sys.exit(1)
    cmd = sys.argv[1]
    if cmd == "dump":
        for t in texts_on_screen():
            print(t)
    elif cmd == "tap" and len(sys.argv) >= 3:
        ok = tap_text(" ".join(sys.argv[2:]))
        print("ok" if ok else "miss")
        sys.exit(0 if ok else 1)
    elif cmd == "tab" and len(sys.argv) >= 3:
        tap_tab(sys.argv[2])
        print("ok")
    elif cmd == "text" and len(sys.argv) >= 3:
        input_text(" ".join(sys.argv[2:]))
        print("ok")
    else:
        sys.exit(2)


if __name__ == "__main__":
    main()
