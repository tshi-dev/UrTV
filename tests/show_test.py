#!/usr/bin/env python3
"""4.4 «اعرضها على التلفزيون»: what can only be read from the source: the photos come only from a phone and never by themselves, they are written nowhere with a name, every way of leaving the page ends
them, the doors are asked at each photo, each press and every two seconds, a guest's phone may do this and nothing else, and it is off for guests until the family says yes.
The rule itself: tests/show_rule_test.py; the server: tests/phone_test.py; the page on the phone: tests/show_phone.test.mjs.   Run: python3 tests/show_test.py"""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "android/launcher/src/main"
HOME = MAIN / "java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


r = lambda p: Path(p).read_text(encoding="utf-8")
code = lambda s: re.sub(r"//.*", "", re.sub(r"/\*.*?\*/", "", s, flags=re.S))
page, act, hold, api, ctl = r(HOME / "ShowActivity.java"), r(HOME / "phone/PhoneActions.java"), r(HOME / "phone/PhotoShow.java"), r(HOME / "phone/PhoneApi.java"), r(HOME / "phone/PhoneControl.java")
java = {f.relative_to(ROOT): r(f) for f in (ROOT / "android").rglob("*.java") if "/build/" not in str(f)}

# ---- R-858: it is the phone that starts it
starts = sorted(str(k).split("/")[-1] for k, v in java.items() if "ShowActivity.open(" in code(v) or "ShowActivity.class" in code(v) or '"sa.urtv.home.ShowActivity"' in code(v))
check("R-858: the photos' page comes only from a phone's photo (PhoneActions.showPhoto); no screen, receiver, start or notice opens it or offers it", starts == ["PhoneActions.java", "ShowActivity.java"], starts)
puts = sorted(str(k).split("/")[-1] for k, v in java.items() if "PhotoShow.TV.put(" in code(v))
check("R-858: and only a phone's photo is ever in it", puts == ["PhoneActions.java"], puts)
manifest = r(MAIN / "AndroidManifest.xml")
entry = manifest[manifest.index('android:name=".ShowActivity"'):].split("/>", 1)[0]
check("no other app can open it, it is not among the recent apps, and it stands in a task of its own (its end is what was there before)",
      'android:exported="false"' in entry and 'android:excludeFromRecents="true"' in entry and 'android:taskAffinity="sa.urtv.home.show"' in entry)

# ---- R-859: nothing is kept
check("R-859: the photos' one file loses its name before the first byte of a photo is written, and no name from the phone is ever a file's",
      code(hold).index("File.createTempFile(\"show\", null, cache)") < code(hold).index("if (!f.delete()) throw") < code(hold).index("file.write(jpeg)") and code(hold).count("new File(") == 0)
wrote = [w for w in ("getSharedPreferences", "FileOutputStream", "openFileOutput", "MediaStore", "Log.") if w in code(page) + code(hold)]
check("R-859: neither the page nor what holds the photos writes a setting, a file or a line in the log", not wrote, wrote)
fin = page[page.index("@Override public void finish()"):].split("\n    }", 1)[0]
check("R-859: every end is finish(), and it lets the photos go before the page goes", fin.index("PhotoShow.TV.end();") < fin.index("super.finish();"))
stop = page[page.index("@Override protected void onStop()"):].split("\n    }", 1)[0]
check("R-859: Home, another app or the TV turned off: the photos go (only the adhan's cover is waited for)", "if (!adhan) finish();" in stop)
check("R-859: opened again by Android with its photos gone: it closes", "if (!PhotoShow.TV.on()) { finish(); return; }" in page)
check("R-859: a phone's session that somebody ends takes its photos with it: cancelled on the TV, logged out, five wrong PINs, phone control turned off",
      ctl.count("gone(phone);") == 3 and 'if (!reason.equals("ended")) gone(null);' in ctl)
check("one photo is held at a time, read on another thread, the one before it let go; the soft copy behind an upright one is made once and very small, never a live blur",
      "io.execute(" in page and page.index("io.execute(") < page.index("decode(PhotoShow.TV.read(n)") and "was.recycle()" in page and "final int w = 96, h = 54;" in page and "RenderEffect" not in page)

# ---- R-860: the doors, and its end by itself
closed = "ShowRule.closed(LightStart.on(), WatchTime.over(c), KidsNow.on(c), Guests.on(c), Guests.photos(c), guestPhone)"
check("R-860: one rule for the doors: the children's time, kids mode, guests, a TV that started with little", closed in page and sum("ShowRule.closed(" in code(v) for v in java.values()) == 1)
show = act[act.index("@Override public Result showPhoto("):act.index("@Override public byte[] showBack(")]
check("R-860: asked at every photo before it is taken, at every press, and every two seconds while it is up", show.index("ShowActivity.closed(app, guest)") < show.index("PhotoShow.TV.put(") and show.count("ShowActivity.closed(app, guest)") == 3
      and "PhotoShow.TV.idle(now) || closed(ShowActivity.this, PhotoShow.TV.guest()) != null) { finish(); return; }" in page and "TICK_MS = 2_000" in page)
check("R-860: ten minutes without a key or a press end it; the phone's own looking (GET) is not a press", "IDLE_MS = 10 * 60_000L" in r(HOME / "phone/ShowRule.java") and ".used(" not in show and "s.used = now" in hold and "s.came = s.used" not in hold)
check("R-862: the screensaver does not come over it, an adhan does, with our home, and the photos are back after it only when nobody went elsewhere",
      "FLAG_KEEP_SCREEN_ON" in page and "if (sounds && !adhan)" in page and "MainActivity.class" in page and "if (stopped && !Front.home()) { finish(); return; }" in page)
check("it does not come up over an adhan, on a TV that is off, or over a film when «فوق التطبيقات» is off; and the phone is told when Android kept it behind",
      all(w in show for w in ('"show_adhan"', '"show_off"', "MessageActivity.overApps(app)", 'ShowActivity.open(app)) { PhotoShow.TV.end(); return Result.fail("open_home"); }')))

# ---- R-861: guests
guests, phone, screen = r(HOME / "Guests.java"), r(HOME / "PhoneActivity.java"), r(HOME / "GuestsScreen.java")
check("R-861: guests may show their photos only after the family turned it on; it is off until then, and their screen has the button only then", "getBoolean(PHOTOS, false)" in guests and "photos.setVisibility(shows ? View.VISIBLE : View.GONE);" in screen
      and [str(k).split("/")[-1] for k, v in java.items() if re.search(r"Guests\.photos\([^()]*, ", code(v))] == ["GuestsActivity.java"])
check("R-861: the yes on the guests' own page lets that phone in for its photos and nothing else, and that page shows nothing of the family's phones",
      "guestDoor = show && Guests.on(this);" in phone and "if (guestDoor) { control.approve(id, true); return; }" in phone and phone.index("if (guestDoor) {   // the family's phones") < phone.index('S.t("الجوالات المتصلة")'))
door = api[api.index("static boolean guestPath("):].split("\n    }", 1)[0]
check("R-861: a guest's phone: the show's three addresses and its own way out; for the rest it is a phone nobody let in",
      door.count("path.") == 4 and all(w in door for w in ("PhoneServer.SHOW_PATH", '"/api/show_op"', "SHOWN_PATH", '"/api/logout"')) and "return control.guest(header) && !guestPath(r.path) ? null : header;" in api)
check("R-861: the album is the family's: a guest's photo is never put into it", show.index('if (guest) return Result.fail("guests_on");') < show.index("photoAdd(p.jpeg, "))
rules = [r(HOME / "GuestsRule.java"), r(ROOT / "android/app/src/main/java/sa/urtv/screensaver/GuestsRule.java")]
check("both copies of the guests' rule name the page", all('{"page:ShowActivity", PARTLY,' in x for x in rules))

# ---- the pages on the phone
web, photos = r(MAIN / "assets/phone/show.html"), r(MAIN / "assets/phone/photos.html")
day = lambda s: s[s.index("/* DAY:"):s.index("/* /DAY */")].split("*/", 1)[1]
check("R-863: the day a photo was taken is read the same way on both pages, and it is all that is read: one tag (0x9003), no place, no hour, no camera", day(web) == day(photos) and re.findall(r"0x[0-9A-Fa-f]{4}\b", day(web)) == ["0xFFD8", "0xFFE1", "0x4949", "0x8769", "0x9003"] and "i < 10" in day(web))
check("R-863: what goes to the TV is drawn again on the phone, with the day alone beside it", "c.toBlob(res, 'image/jpeg', q[i])" in web and "MAX = 1920, LIMIT = 900000" in web and "'X-UrTV-Taken'" in web and "'X-UrTV-Taken'" in photos)
check("«صوري» has the one wide way to it, and it is not the page's first button", photos.index('for="pick" id="t3"') < photos.index('<a class="sec" id="t6" href="/s">'))
check("show.html builds no HTML from data, has one script with the nonce, asks nobody but the TV, takes the token out of the address bar before pairing and keeps nothing but the session and the name",
      ".innerHTML" not in web and web.count('<script nonce="__NONCE__">') == 1 and not re.search(r"https?://", web) and web.index("history.replaceState(null, '', '/s')") < web.index("pair({ token: m[1] })")
      and sorted(set(re.findall(r"(?:local|session)Storage\.setItem\('(\w+)'", web))) == ["urtv", "urtvShowName"])
said = web[web.index("  } : {"):web.index("  var $ = function")]
words = re.findall(r": '([^']*)'", said) + re.findall(r">([^<>]*[\u0600-\u06FF][^<>]*)<", web[web.index("<body>"):web.index("<script")])
check("its words: warm and short, no quote marks, none of the stiff ones", len(words) > 40 and not [w for w in words if re.search(r"[«»]|جاري|تم |تم$|خلصنا|يرجى|خطأ", w)], [w for w in words if re.search(r"[«»]|جاري|تم |تم$|خلصنا|يرجى|خطأ", w)])
sys.exit(1 if failed else 0)
