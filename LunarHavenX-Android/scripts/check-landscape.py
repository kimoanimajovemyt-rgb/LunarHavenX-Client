#!/usr/bin/env python3
"""Falha se alguma tela do app puder girar para retrato (o LunarHavenX Android é só horizontal)."""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ANDROID = "{http://schemas.android.com/apk/res/android}"
ALLOWED = {"landscape", "sensorLandscape", "userLandscape", "reverseLandscape"}
REQUIRED = {".MainActivity", ".LunarHavenXSdlActivity"}

manifest = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot()
seen = {}
for activity in manifest.iter("activity"):
    name = activity.get(ANDROID + "name", "")
    seen[name] = activity.get(ANDROID + "screenOrientation")

errors = []
for name in sorted(REQUIRED):
    if name not in seen:
        errors.append(f"activity {name} não encontrada no manifesto")
    elif seen[name] not in ALLOWED:
        errors.append(f"activity {name} tem screenOrientation={seen[name]!r}; esperado um de {sorted(ALLOWED)}")

sdl = (ROOT / "app/src/main/java/com/lunarhavenx/android/LunarHavenXSdlActivity.kt").read_text(encoding="utf-8")
if not re.search(r"override fun setOrientationBis", sdl) or "SCREEN_ORIENTATION_LANDSCAPE" not in sdl:
    errors.append("LunarHavenXSdlActivity precisa sobrescrever setOrientationBis e fixar SCREEN_ORIENTATION_LANDSCAPE")

if errors:
    print("FALHOU: o app não está travado na horizontal:")
    for e in errors:
        print(" -", e)
    sys.exit(1)
print("OK: telas travadas na horizontal:", {k: seen[k] for k in sorted(REQUIRED)})
