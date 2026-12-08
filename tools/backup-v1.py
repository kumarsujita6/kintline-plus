#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Read the confirmed Plus configuration from one authorised ADB device."""
import argparse
import json
import re
import subprocess
from pathlib import Path
from xml.etree import ElementTree

PACKAGE = "com.kumarsujita6.kintlineplus"
KEY = re.compile(r"layoutVersion|layout|fullApps|fullLandscape|touchCalibration|margin\.[0-3]|defects|defect\.(?:[0-9]|[12][0-9]|3[01])")
BLOCKS = {"clock", "date", "battery", "notifications", "player", "apps", "tiles", "buttons", "space"}
PRESETS = {"player":"player", "apps":"apps", "quick":"tiles", "classic":"notifications,buttons"}

def convert(raw, prefs):
    if len(raw) > 65536:
        raise ValueError("Configuration too large")
    props = dict(line.split("=", 1) for line in raw.splitlines() if "=" in line and not line.startswith("#"))
    geometry = {k: v for k, v in props.items() if KEY.fullmatch(k)}
    if geometry.get("layoutVersion") != "1" or "layout" not in geometry:
        raise ValueError("Confirmed v1 geometry missing. Keep your existing installation.")
    # Java Properties escapes colons and spaces. The geometry contract uses neither.
    for k, v in geometry.items():
        pattern = r"(?:[A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+(?:,[A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+)*)?" if k == "fullApps" else r"[0-9.,a-z+\-]+"
        if not re.fullmatch(pattern, v):
            raise ValueError("Unsupported geometry value for " + k)
    edge, keyboard = props.get("edge", "left"), props.get("keyboard", "full")
    if edge not in ("left","right","top","bottom") or keyboard not in ("full","compact"):
        raise ValueError("Unsupported display modes")
    blocks = prefs.get("blocks", "clock,date,battery,space," + PRESETS.get(prefs.get("layout"), PRESETS["classic"]))
    widgets = [b for b in blocks.split(",") if b in BLOCKS]
    colour = props.get("accent", "ff39ff5a")
    if not re.fullmatch(r"[0-9a-fA-F]{8}", colour):
        raise ValueError("Invalid accent")
    return dict(format=1, geometry=geometry, edge=edge, keyboard=keyboard,
                compensate=props.get("deadzone")=="true", aod=props.get("aod","true")=="true",
                accent=(int(colour,16) & 0xffffff) - 0x1000000, widgets=widgets)

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output",type=Path)
    args=parser.parse_args()
    data=subprocess.check_output(["adb","exec-out","cat","/sdcard/Android/data/"+PACKAGE+"/files/kintlineplus.conf"])
    prefs=subprocess.run(["adb","exec-out","run-as",PACKAGE,"cat","shared_prefs/panel.xml"],capture_output=True)
    values={}
    if prefs.returncode == 0 and prefs.stdout.lstrip().startswith(b"<?xml"):
        values={el.get("name"):el.text or "" for el in ElementTree.fromstring(prefs.stdout).findall("string")}
    profile=convert(data.decode("latin1"),values)
    with args.output.open("x",encoding="utf-8") as out:
        json.dump(profile,out,indent=2)
    print("Saved",args.output,"with",profile["geometry"].get("defects","0"),"confirmed defect bands. Check these values before removing v1.")
if __name__ == "__main__":
    main()
