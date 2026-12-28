#!/usr/bin/env python3
"""4.3.1: «فرقي» on top of the matches page: the followed clubs and leagues, and from it the settings' teams chooser (the page is made again on return); not in kids mode.

    python3 tests/match_teams_button_test.py
"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


page = (ROOT / "src/template.html").read_text(encoding="utf-8")
act = (ROOT / "android/launcher/src/main/java/sa/urtv/home/MatchesActivity.java").read_text(encoding="utf-8")
saver = (ROOT / "android/app/src/main/java/sa/urtv/screensaver/SettingsActivity.java").read_text(encoding="utf-8")
tsv = (ROOT / "i18n/en/page.tsv").read_text(encoding="utf-8")
check("«فرقي» is the last of the words on top of the page (▲ reaches them, OK opens one), and the settings' chooser is offered only where the app can open it (the bridge has openTeams)",
      "teams:'فرقي'" in page and "{t: FB_W.teams, on: mine, act: () => mpGo({k: 'mine'})});" in page and "else if(k === 'ArrowUp'){ if(MP.tabs.length) MP.zone = 'days'; }" in page and "else if(ok) return x.act();" in page)
check("4.3.3: «فرقي» is the page's own (the followed teams and leagues, «أضف»); the settings' chooser is its button «إعدادات فرقي»",
      "MP_VIEWS.mine = () => {" in page and "if(host && host.openTeams) btns.push({t: FB_W.manage, act: () => { try{ host.openTeams(); }catch(e){} }});" in page)
check("one focus only: with no game on the page the keys are on what is there, and the drawing asks the same place", "function mpZone()" in page.replace("const mpZone = () =>", "function mpZone()") and "const z = MP.zone, at = mpZone();" in page)
check("its English word is in the table", "فرقي\tMy teams" in tsv)
check("the app opens the screensaver's settings on the teams chooser, never in kids mode, and makes the page again on return (the new teams)",
      'putExtra("manageTeams", true)' in act and "Parental.state(this).kids" in act and "if (teamsOpened) { teamsOpened = false; recreate(); }" in act)
check("the settings open the chooser on the extra, at start and when already open", 'getBooleanExtra("manageTeams", false)' in saver and "manageTeams();" in saver.split("onNewIntent", 1)[1][:500])
sys.exit(1 if failed else 0)
