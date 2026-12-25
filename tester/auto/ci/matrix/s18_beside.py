"""3b by itself and last of the general steps: it leaves UrTV beside the TV's own home, and the steps before it want ours in front"""
import os

import s3_update
from tvlib import APKS, result


def run():
    if not os.path.exists(f"{APKS}/old-launcher-debug.apk"):
        result("3b an update beside the TV's own home", "SKIP", "4.3.8 could not be built from its tag in this run")
        return
    s3_update.beside()
