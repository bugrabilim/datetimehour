#!/usr/bin/env python3
"""Play beyan videoları için emülatörde metne göre dokunma (play-videos.sh kullanır).

Kullanım: uitap.py tap "Metin" [en çok kaydırma]   → metni bulana kadar aşağı kaydırır, ortasına dokunur
          uitap.py swipe "Metin"                    → öğenin solundan sağına kaydırır (Kaydırarak durdur)
Metin, düğümün text ya da content-desc değerine birebir ya da başta eşleşir. Bulunamazsa 1 ile çıkar.
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


def adb(*a):
    return subprocess.run(["adb", *a], capture_output=True, text=True).stdout


def find(label):
    xml = ""
    for _ in range(3):
        adb("shell", "rm", "-f", "/sdcard/ui.xml")
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        xml = adb("shell", "cat", "/sdcard/ui.xml")
        if "<hierarchy" in xml:
            break
        time.sleep(1)
    if "<hierarchy" not in xml:
        return None
    root = ET.fromstring(xml[xml.index("<hierarchy"):])
    best = None
    for n in root.iter("node"):
        for attr in ("text", "content-desc"):
            v = (n.get(attr) or "").strip()
            if v == label or (v.startswith(label) and best is None):
                m = re.findall(r"\d+", n.get("bounds", ""))
                if len(m) == 4:
                    b = tuple(map(int, m))
                    if v == label:
                        return b
                    best = b
    return best


def main():
    cmd, label = sys.argv[1], sys.argv[2]
    scrolls = int(sys.argv[3]) if len(sys.argv) > 3 else 6
    for i in range(scrolls + 1):
        b = find(label)
        if b:
            x1, y1, x2, y2 = b
            if cmd == "swipe":
                y = (y1 + y2) // 2
                adb("shell", "input", "swipe", str(x1 + 20), str(y), str(x2 - 10), str(y), "900")
            else:
                adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
            print(f"{cmd} '{label}' {b}")
            return 0
        if i < scrolls:
            adb("shell", "input", "swipe", "540", "1700", "540", "900", "400")
            time.sleep(0.8)
    print(f"bulunamadı: '{label}'", file=sys.stderr)
    return 1


sys.exit(main())
