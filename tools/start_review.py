"""Pair one authorised USB Android phone with the temporary report relay."""
from pathlib import Path
import os
import shutil
import subprocess
import sys

# Keep the credential in this process and the relay, away from adb and its daemon.
env = os.environ.copy()
env.pop("OPENAI_API_KEY", None)
adb = shutil.which("adb")
if not adb:
    exe = "adb.exe" if os.name == "nt" else "adb"
    for root in [os.getenv("ANDROID_HOME"), os.getenv("ANDROID_SDK_ROOT"),
                 Path.home() / "AppData/Local/Android/Sdk", Path.home() / "Library/Android/sdk",
                 Path.home() / "Android/Sdk", Path(__file__).parent, Path.cwd()]:
        if root and (Path(root) / "platform-tools" / exe).is_file():
            adb = str(Path(root) / "platform-tools" / exe)
            break
if not adb:
    sys.exit("Install Android SDK Platform Tools and place platform-tools beside this script, or add adb to PATH.")
cmd = [adb, "-d", "reverse"]
if subprocess.run(cmd + ["--no-rebind", "tcp:8765", "tcp:8765"], env=env).returncode:
    sys.exit("Connect one phone by USB, allow USB debugging and check that port 8765 is free.")
try:
    import runpy
    runpy.run_path(str(Path(__file__).with_name("trip_relay.py")), run_name="__main__")
finally:
    subprocess.run(cmd + ["--remove", "tcp:8765"], env=env)
