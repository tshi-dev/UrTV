"""28 the settings with one row for each job: every section, then every page of rows, each in a picture; Back from a page is its row again"""
from tvlib import *
from s26_new import own
import s27_screen
from s27_screen import look as see, press

SECTIONS = ("content", "pray", "apps", "update", "saver", "look")
PAGES = (("markets-page", "content", "الشركات الكبيرة"), ("markets-saver", "content", "أسواق الشريط"), ("apps-shown", "apps", "التطبيقات المخفية"), ("apps-order", "apps", "ترتيب المفضلة"),
         ("adhan-sounds", "pray", "المؤذن"), ("updates", "update", "تحديث تلفزيوني"), ("remote-keys", "apps", "زر نتفليكس في الريموت"), ("setup-moved", "update", "إعداد تلفزيوني"), ("beta-row", "update", "النسخ التجريبية"))


def go(screen, want=""):
    out(f"am force-stop {SAVER}")
    own(f"am start -W -n {SAVER}/.SettingsActivity --es screen '{screen}' --es hubAt '{screen}'" + (f" --es want '{want}'" if want else ""))


def run():
    s27_screen.TAG = "28"
    for s in SECTIONS:
        go(s)
        see(f"section-{s}", 7)
    for name, screen, want in PAGES:
        go(screen, want)
        see(f"page-{name}", 7)
        if name == "beta-row":
            press("DPAD_UP", 2)
            see("page-beta-row-up")
            continue
        press("DPAD_DOWN", 1)
        see(f"page-{name}-down")
        press("BACK", 2)
        see(f"page-{name}-back")
