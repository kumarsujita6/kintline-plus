#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Exercise actual navigation and capture it on a disposable emulator."""
import re
import subprocess
import time
from pathlib import Path
from xml.etree import ElementTree

def adb(*args):
    return subprocess.check_output(["adb",*args])

if adb("shell","getprop","ro.boot.qemu").strip()!=b"1":
    raise SystemExit("Disposable emulator required")
folder=Path("screenshots")
folder.mkdir(exist_ok=True)

def find(label):
    for _ in range(8):
        adb("shell","uiautomator","dump","/data/local/tmp/plus-ui.xml")
        tree=ElementTree.fromstring(adb("exec-out","cat","/data/local/tmp/plus-ui.xml"))
        for node in tree.iter("node"):
            if node.get("text","").casefold()==label.casefold():
                x,y,r,b=map(int,re.findall(r"\d+",node.get("bounds")))
                if r>x and b>y:return (str((x+r)//2),str((y+b)//2))
        time.sleep(.5)
    raise RuntimeError("Missing visible control "+label+"; visible labels: "+str([n.get("text") for n in tree.iter("node") if n.get("text")]))

def tap(label):
    adb("shell","input","tap",*find(label))

def capture(name):
    image=adb("exec-out","screencap","-p")
    assert image.startswith(b"\x89PNG") and len(image)>3000
    (folder/(name+".png")).write_bytes(image)

tap("Go to dashboard")
find("Display")
capture("home")
tap("Display")
find("Defects, boundaries and aspect ratio")
capture("display")
tap("Touch")
tap("Guided targets and diagnostics")
find("Start guided edge test")
capture("touch")
adb("shell","input","keyevent","4")
adb("shell","wm","size","480x1028")
adb("shell","wm","density","380")
print(adb("shell","wm","size").decode(), adb("shell","wm","density").decode(), flush=True)
adb("shell","am","force-stop","com.kumarsujita6.kintlineplus")
adb("shell","am","start","-W","-n","com.kumarsujita6.kintlineplus/.app.MainActivity")
time.sleep(1)
find("Sections  ·  Home")
capture("home-narrow")
tap("Sections  ·  Home")
tap("Settings")
find("Recovery commands")
adb("shell","wm","size","reset")
adb("shell","wm","density","reset")
