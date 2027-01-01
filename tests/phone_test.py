#!/usr/bin/env python3
"""«تحكم من الجوال» (phone control): the logic on a plain JVM (tests/PhoneRun.java: one-time token and its expiry, the lockout after five tries,
session idle and maximum time, Host/Origin, private ranges, the JSON allow-list, the signer check, the PIN hook, and that with the feature off
no ServerSocket is ever created), plus what can only be read from the source: where the one ServerSocket is, who may turn it on, that nothing
advertises it, that the page has no outside file and builds no HTML from data, and that its calls are the server's endpoints.
Needs javac for the first part (skipped with a note without).   Run: python3 tests/phone_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
LAUNCHER = ROOT / "android/launcher/src/main"
JAVA = LAUNCHER / "java/sa/urtv/home"
PHONE = JAVA / "phone"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


def text(p):
    return Path(p).read_text(encoding="utf-8")


all_java = sorted((ROOT / "android").rglob("*.java"))
phone_java = sorted(PHONE.glob("*.java"))

# ---- where it listens, and who may start it
makers = [f"{f.relative_to(ROOT)}" for f in all_java if re.search(r"new\s+ServerSocket\s*\(", text(f))]
check("the only `new ServerSocket` in the apps are PhoneServer.DefaultBinder (the remote) and QuizServer (the quiz's game-only server, docs/QUIZ.md, bound to the TV's private address, answering local addresses only)",
      makers == ["android/app/src/main/java/sa/urtv/screensaver/QuizServer.java", "android/launcher/src/main/java/sa/urtv/home/phone/PhoneServer.java"]
      and re.findall(r"new\s+ServerSocket\s*\(([^)]*)\)", text(ROOT / "android/app/src/main/java/sa/urtv/screensaver/QuizServer.java")) == ["0, 16, bind"]
      and "lanOnly && !local(c.getInetAddress())" in text(ROOT / "android/app/src/main/java/sa/urtv/screensaver/QuizServer.java"), makers)
check("it is always bound to a given address and port (never the one-argument form that listens on every address)",
      re.findall(r"new\s+ServerSocket\s*\(([^)]*)\)", text(PHONE / "PhoneServer.java")) == ["port, 8, address"], "")
check("no wildcard address in the phone code", not any(re.search(r"0\.0\.0\.0|getByName\(\s*\"0|INADDR_ANY|anyLocalAddress\(\)\s*[^.]", text(f).replace("isAnyLocalAddress", "")) for f in phone_java), "")
starts = [f.name for f in all_java if re.search(r"\bturnOn\(", text(f)) and f.name not in ("PhoneHost.java",)]
check("only the owner's button can turn it on: PhoneHost.turnOn is called from PhoneActivity and nowhere else", starts == ["PhoneActivity.java"], starts)
act = text(JAVA / "PhoneActivity.java")
on_create = act.split("protected void onCreate")[1].split("protected void onResume")[0]
check("opening the screen starts nothing (no turnOn or start in onCreate)", "turnOn" not in on_create and ".start(" not in on_create, "")
check("R-786: five wrong codes with a phone connected: the TV says in words why no code is shown and how to add a phone", 'control.pairingLocked() ? S.t("الرمز انكتب غلط خمس مرات، ووقّفنا إضافة الجوالات. ' in act, "")
click = re.search(r'button\(S\.t\("تشغيل"\).*?\}\s*\}\);', act, re.S)
check("«تشغيل» is a button the owner presses with the remote", bool(click) and "turnOn()" in click.group(0), "")
others = [f.name for f in all_java if re.search(r"PhoneHost\.|\bPhoneControl\b", text(f)) and "/phone/" not in str(f) and f.name not in ("PhoneActivity.java",)]
check("no other screen, receiver or boot code touches the phone control", others == [], others)
manifest = text(LAUNCHER / "AndroidManifest.xml")
check("no receiver, service or boot hook for the phone control in the manifest (only the installer's answer, not exported)",
      "PhoneInstallReceiver" in manifest and re.search(r'PhoneInstallReceiver"\s+android:exported="false"', manifest) is not None
      and not re.search(r"Phone(Control|Service|Boot|Server)", manifest), "")
check("the screen is in the manifest, and nothing says it should start at boot", 'android:name=".PhoneActivity"' in manifest, "")
says = [f.name for f in all_java if "/launcher/" in str(f) and re.search(r"NsdManager|registerService|jmdns|MulticastSocket|SSDP", text(f))]
makes = [f.name for f in all_java if "/launcher/" in str(f) and "new LinkAnnounce(" in text(f)]
check("nothing is advertised on the network (no mDNS / NSD / jmdns / UPnP) but the linked phones' own door, off until the person switches them on (4.5, CONTRACT-45 A4; tests/link_door_test.py); never this page",
      says == ["LinkAnnounce.java"] and makes == ["LinkedControl.java"] and not any("LinkAnnounce" in text(f) for f in phone_java), (says, makes))
check("nothing in the phone code runs a command, a shell, SQL or deletes files",
      not any(re.search(r"Runtime\.getRuntime|ProcessBuilder|\.exec\(|rawQuery|execSQL|pm uninstall|\.uninstall|deletePackage|factory.?reset|\.delete\(\)", text(f).replace("f.delete()", "").replace("file.delete()", "")) for f in phone_java), "")
check("only the update's own downloaded files are deleted (inside its own folder)", len(re.findall(r"\.delete\(\)", text(PHONE / "PhoneUpdater.java"))) == 1, "")
check("the update asks Android's installer and never installs silently (no INSTALL_PACKAGES permission, no pm install)",
      "android.permission.INSTALL_PACKAGES" not in manifest and "pm install" not in text(PHONE / "PhoneUpdater.java") and "STATUS_PENDING_USER_ACTION" in text(PHONE / "PhoneUpdater.java")
      and "REQUEST_INSTALL_PACKAGES" in manifest, "")
upd = text(PHONE / "PhoneUpdater.java")
check("an APK is verified (package, version, signer) before it is handed to the installer", upd.index("UpdateRules.verify") < re.search(r"installNext\((c|app)\);", upd).start(), "")
check("the update's URLs are the ones optimize/install.sh uses",
      all(f in text(ROOT / "optimize/install.sh") for f in ("urtv-screensaver.apk", "urtv-home.apk")) and "releases/download/${APK_TAG:-apk-latest}" in text(ROOT / "optimize/install.sh")
      and "releases/download/\"" in text(PHONE / "UpdateRules.java") and 'BASE = RELEASES + "apk-latest/"' in text(PHONE / "UpdateRules.java"), "")
check("the PIN hook is there for the parental branch (PinGate, PhoneControl.setPinGate)", "setPinGate" in text(PHONE / "PhoneControl.java") and "interface PinGate" in text(PHONE / "PinGate.java"), "")
check("the screen the owner answers on is out of the phone's reach (PrivateScreen)", "implements Activity" not in act and "PrivateScreen" in act and "instanceof PrivateScreen" in text(PHONE / "PhoneActions.java"), "")

# ---- the same code paths as the TV's own settings
check("the city and the home cards go through SaverReceiver.set, the code optimize/saver.sh uses", "SaverReceiver.set(" in text(ROOT / "android/app/src/main/java/sa/urtv/screensaver/ConfigProvider.java"), "")
check("the provider's phone calls need the signature permission", "checkCallingPermission(PHONE_PERMISSION)" in text(ROOT / "android/app/src/main/java/sa/urtv/screensaver/ConfigProvider.java")
      and 'sa.urtv.screensaver.PHONE_SETTINGS"\n        android:protectionLevel="signature"' in text(ROOT / "android/app/src/main/AndroidManifest.xml"), "")
check("the provider lets the phone set only the city, the home cards, the idle time, «اللغة», «تطبيقات في الشريط» and «زجاج البطاقات» (R-1420)", re.search(r'for \(String k : new String\[\] \{"city", "home_panel", "idle", "lang", "favbar", "cardglass"\}\)', text(ROOT / "android/app/src/main/java/sa/urtv/screensaver/ConfigProvider.java")) is not None, "")
til = JAVA / "tilawah"
check("the adhan goes through AdhanSettings, for the ADB receiver and for the phone alike", "AdhanSettings." in text(til / "MusicReceiver.java") and "AdhanSettings." in text(til / "PhoneBridge.java"), "")
voices = re.search(r"COUNT = (\d+)", text(til / "AdhanVoices.java"))
check("Schema.ADHAN_VOICES is AdhanVoices.COUNT", voices and f"ADHAN_VOICES = {voices.group(1)};" in text(PHONE / "Schema.java"), voices and voices.group(1))
check("the settings screen of the screensaver opens it like «ترتيب المفضلة»", "sa.urtv.home.PhoneActivity" in text(ROOT / "android/app/src/main/java/sa/urtv/screensaver/SettingsActivity.java"), "")

# ---- the phone page
page = text(LAUNCHER / "assets/phone/index.html")
check("the page is Arabic, right to left and made for a phone", 'lang="ar" dir="rtl"' in page and 'name="viewport"' in page, "")
api = text(PHONE / "PhoneApi.java")
font_urls = re.findall(r"url\(([^)]*)\)", page)
allowed = re.search(r"FONTS = java\.util\.Arrays\.asList\(([^)]*)\)", api)
allowed = re.findall(r'"([^"]+)"', allowed.group(1)) if allowed else []
check("the page loads nothing from outside (no http(s) address, no src/href to elsewhere, no import); its only url() are the TV's own fonts",
      not re.search(r"https?://|//cdn|@import|<link|<img|src=", page) and font_urls and all(u.startswith("/fonts/") for u in font_urls), re.findall(r"https?://\S+", page) + font_urls)
check("the page's fonts are exactly the server's allow-list (PhoneApi.FONTS), Thmanyah first in the stack with the phone's own font after it, shown at once (swap)",
      sorted(u[len("/fonts/"):] for u in font_urls) == sorted(allowed) == ["Thmanyah-Medium.woff2", "Thmanyah-Regular.woff2"]
      and page.count("@font-face") == 2 and page.count("font-display:swap") == 2
      and "font:16px/1.45 'Thmanyah',system-ui,-apple-system,\"Segoe UI\",Tahoma,sans-serif" in page, (font_urls, allowed))
check("the font route is answered before the session check, read from the APK's fonts/ (where copyWeb puts the woff2) and only for an allowed name",
      api.index('startsWith("/fonts/")') < api.index("String secret = session(r);") and "if (!FONTS.contains(name)) return json(404" in api
      and "\"font/woff2\"" in api and "font-src 'self'" in api and '"fonts/" + name' in text(PHONE / "PhoneHost.java")
      and "if (!PhoneApi.FONTS.contains(name)) return null;" in text(PHONE / "PhoneHost.java")
      and "from('../../assets/fonts') { include '*.woff2'; into 'fonts' }" in text(ROOT / "android/launcher/build.gradle"), "")
check("the page builds no HTML from data (no innerHTML, outerHTML, insertAdjacentHTML, document.write, eval, new Function)",
      not re.search(r"innerHTML|outerHTML|insertAdjacentHTML|document\.write|\beval\(|new Function|setTimeout\(\s*['\"]", page), "")
check("the page's one script carries the nonce the server fills in", page.count("<script") == 1 and '<script nonce="__NONCE__">' in page, "")
check("the page sends the session in X-UrTV-Session and the cookie goes with it", "'X-UrTV-Session'" in page and "credentials: 'same-origin'" in page, "")
check("the page takes the token out of the address bar at once", "history.replaceState" in page and page.index("history.replaceState") < page.index("pair({ token: h })"), "")
api = text(PHONE / "PhoneApi.java")
served = set(re.findall(r'case "(/api/[a-z_/]+)"', api)) | {"/api/state"} | ({"/api/icon/"} if 'startsWith("/api/icon/")' in api else set()) \
    | ({"/api/audio_piece"} if "r.path.equals(PhoneServer.AUDIO_PATH)" in api and 'AUDIO_PATH = "/api/audio_piece"' in text(PHONE / "PhoneServer.java") else set())
# «محفظتي»'s own page (/m): the same rules as the main page
pf = text(ROOT / "android/launcher/src/main/assets/phone/portfolio.html")
check("portfolio.html builds no HTML from data, has one script with the nonce, sends the session the same way",
      not re.search(r"innerHTML|outerHTML|insertAdjacentHTML|document\.write|\beval\(|new Function|setTimeout\(\s*['\"]", pf)
      and pf.count("<script") == 1 and '<script nonce="__NONCE__">' in pf and "'X-UrTV-Session'" in pf and "credentials: 'same-origin'" in pf, "")
check("portfolio.html takes the token out of the address bar before pairing, and keeps no holding (no localStorage write, the form cleared after saving)",
      pf.index("history.replaceState") < pf.index("pairToken(m[1])") and "localStorage.setItem" not in pf and "$('buys').textContent = '';" in pf, "")
au = text(ROOT / "android/launcher/src/main/assets/phone/audio.html")   # 4.4 «صوتياتي» (/a)
served |= {"/api/show"} if "case PhoneServer.SHOW_PATH: return ok(" in api and 'SHOW_PATH = "/api/show"' in text(PHONE / "PhoneServer.java") else set()   # 4.4 «اعرضها على التلفزيون»
served |= {"/api/show_photo/"} if 'static final String SHOWN_PATH = "/api/show_photo/";' in api else set()   # a photo back to its own phone
served |= {"/api/photo_thumb/"} if 'static final String THUMB_PATH = "/api/photo_thumb/";' in api else set()   # 4.4 «صوري»: one photo's small picture
ph = text(ROOT / "android/launcher/src/main/assets/phone/photos.html")   # 4.4: the photos on the TV and their delete (the page's other calls are raw routes)
used_ph = {u for u in re.findall(r"['\"](/api/[a-z_/]+)['\"]", ph) if u in ("/api/photos", "/api/photo_del", "/api/photo_thumb/")}
bk = text(ROOT / "android/launcher/src/main/assets/phone/backup.html")   # 4.4 «نسخة احتياطية» (/b): its file comes from /api/backup (its restore is a raw route)
used_ph |= {u for u in re.findall(r"['\"](/api/[a-z_/]+)['\"]", bk) if u == "/api/backup"}
gu = text(ROOT / "android/launcher/src/main/assets/phone/guests.html")   # 4.5 «وضع الضيوف» (/g): the guests' Wi-Fi typed on the phone
used_ph |= {u for u in re.findall(r"['\"](/api/[a-z_/]+)['\"]", gu) if u == "/api/guests"}
kh = text(ROOT / "android/launcher/src/main/assets/phone/khatma.html")   # 4.5 «ختمة البيت» (/k)
used_ph |= {u for u in re.findall(r"['\"](/api/[a-z_/]+)['\"]", kh) if u == "/api/khatma"}
an = text(ROOT / "android/launcher/src/main/assets/phone/adhan.html")   # 4.4 «الجوال والأذان» (/n)
used_ph |= {u for u in re.findall(r"['\"](/api/[a-z_/]+)['\"]", an) if u in ("/api/adhan", "/api/audio_piece")}
check("adhan.html builds no HTML from data (a name is text), and the sounds' page links it", "innerHTML" not in an and "insertAdjacentHTML" not in an and 'href="/n"' in text(ROOT / "android/launcher/src/main/assets/phone/audio.html"))
check("khatma.html builds no HTML from data (a name is text), has one script with the nonce, sends the session the same way, takes the token out of the address bar before pairing, and keeps on the phone only which name it presses for",
      not re.search(r"innerHTML|outerHTML|insertAdjacentHTML|document\.write|\beval\(|new Function|setTimeout\(\s*['\"]", kh)
      and kh.count("<script") == 1 and '<script nonce="__NONCE__">' in kh and "'X-UrTV-Session'" in kh and "credentials: 'same-origin'" in kh
      and kh.index("history.replaceState") < kh.index("pairToken(m[1])") and set(re.findall(r"localStorage\.setItem\('([A-Za-z]+)', ([^)]+\))", kh)) == {("urtvKhatma", "String(me)")}
      and re.findall(r"sessionStorage\.setItem\('([a-z]+)'", kh) == ["urtv"], set(re.findall(r"localStorage\.setItem\('([A-Za-z]+)', ([^)]+\))", kh)))
check("guests.html builds no HTML from data, has one script with the nonce, sends the session the same way, takes the token out of the address bar before pairing and keeps nothing typed",
      not re.search(r"innerHTML|outerHTML|insertAdjacentHTML|document\.write|\beval\(|new Function|setTimeout\(\s*['\"]", gu)
      and gu.count("<script") == 1 and '<script nonce="__NONCE__">' in gu and "'X-UrTV-Session'" in gu and "credentials: 'same-origin'" in gu
      and gu.index("history.replaceState") < gu.index("pairToken(m[1])") and "localStorage.setItem" not in gu and "$('pw').value = ''" in gu
      and [k for k in re.findall(r"sessionStorage\.setItem\('([a-z]+)'", gu)] == ["urtv"], "")
sh = text(ROOT / "android/launcher/src/main/assets/phone/show.html")   # 4.4 «اعرضها على التلفزيون» (/s; tests/show_test.py)
used_ph |= {u for u in re.findall(r"['\"](/api/[a-z_/]+)['\"]", sh) if u.startswith("/api/show")}
wa = text(ROOT / "android/launcher/src/main/assets/phone/watch.html")   # 4.5 «وقت المشاهدة» (/w)
used_ph |= {u for u in re.findall(r"['\"](/api/[a-z_/]+)['\"]", wa) if u == "/api/watch"}
check("watch.html builds no HTML from data, has one script with the nonce, sends the session the same way, and keeps no PIN",
      not re.search(r"innerHTML|outerHTML|insertAdjacentHTML|document\.write|\beval\(|new Function|setTimeout\(\s*['\"]", wa)
      and wa.count("<script") == 1 and '<script nonce="__NONCE__">' in wa and "'X-UrTV-Session'" in wa and "credentials: 'same-origin'" in wa and "Storage.setItem" not in wa, "")
lists = lambda src, name: re.search(r"\b" + name + r" = \{([0-9, ]+)\}", src).group(1).replace(" ", "")
sheet = text(ROOT / "android/launcher/src/main/java/sa/urtv/home/WatchTimeActivity.java"); schema = text(PHONE / "Schema.java")
check("the phone's watch times are the sheet's own: how long, and how much more (the sheet, Schema and the page agree)",
      lists(schema, "WATCH_MINUTES") == lists(sheet, "CHOICES") == re.search(r"\[([0-9, ]+)\]\.forEach\(function \(m\) \{ chip\('start'", wa).group(1).replace(" ", "")
      and lists(schema, "WATCH_MORE") == lists(sheet, "MORE") == re.search(r"\[([0-9, ]+)\]\.forEach\(function \(m\) \{ chip\('more'", wa).group(1).replace(" ", ""), "")
used = set(re.findall(r"['\"](/api/[a-z_/]+)['\"]", page)) | set(re.findall(r"['\"](/api/[a-z_/]+)['\"]", pf)) | set(re.findall(r"['\"](/api/[a-z_/]+)['\"]", text(ROOT / "android/launcher/src/main/assets/phone/adb.html"))) | set(re.findall(r"['\"](/api/[a-z_/]+)['\"]", au)) | used_ph   # 4.4 beta 3: + the pairing code page (adb.html)
check("every call of the page (and of portfolio.html and audio.html) is an endpoint the server has, and the reverse", used == served, (used ^ served))
check("the page says plainly what it cannot do: keys to other apps, and text outside our screens",
      "فعّل إضافات تلفزيونك" in page and "تحتاج أندرويد ١٣" in page and "وفي التطبيقات الثانية ينكتب بعد ما تفعّل خدمة تسهيل الاستخدام" in page and "/api/text" in page, "")
# 4.4 beta 3: the one ADB-related thing on the page is the row that opens the pairing code page, shown only while the TV's own factory page armed the pairing (state.adb_pair); it changes nothing itself
check("the page has no reset, uninstall, ADB or PIN-changing control (the row to the pairing code page, shown only while the TV armed it, is the one allowed mention)",
      not re.search(r"reset|uninstall|adb|إعادة ضبط|حذف التطبيق", page.replace('id="adbRw" href="/q"', "").replace("$('adbRw').classList.toggle('hidden', !s.adb_pair);", ""), re.I), "")

# ---- docs and registration
runsh = text(ROOT / "tests/run.sh")
check("the tests are registered in tests/run.sh", "tests/phone_test.py" in runsh and "tests/phone_qr_test.py" in runsh, "")
features = text(ROOT / "docs/FEATURES.md")
settings = text(ROOT / "docs/SETTINGS.md")
check("FEATURES.md has «تحكم من الجوال» and says honestly what the phone page can't do", "تحكم من الجوال" in features and "لا يقدر" in features.split("تحكم من الجوال", 1)[1], "")
check("SETTINGS.md has a row for it", ("تحكم من الجوال" in settings or "الجوالات المسموح لها" in settings), "")

# ---- the family PIN: the phone asks the same store as the TV's keypad
activity = text(JAVA / "PhoneActivity.java")
check("PhoneActivity puts the family lock's PinStore behind the phone's PIN gate before anything can be asked",
      "setPinGate(new sa.urtv.home.phone.PinStoreGate(Parental.pin(this)" in activity)
allow = activity.split("private void allow(String id) {")[1].split("\n    }\n")[0]
check("R-1217: with a family PIN, «سماح» asks for it on the TV, and the answer is for the phone that was asked about",
      "control.approve()" not in activity and "allow(pending.id)" in activity and "Parental.confirm(" in allow
      and allow.index("pinSet") < allow.index("Parental.confirm(") and allow.count("control.approve(id)") == 2)
check("the gate asks PinStore.verify (the shared lockout), never a PIN of its own", "store.verify(pin, clock.now())" in text(PHONE / "PinStoreGate.java"))

# ---- the logic itself
if not shutil.which("javac"):
    print("SKIP phone control logic: no javac here")
    sys.exit(1 if failed else 0)
pure = ["Json", "Schema", "ShowRule", "PhotoShow", "PhoneMessage", "PhoneDraw", "Pairing", "Sessions", "Guard", "QrCode", "UpdateRules", "PinGate", "PinStoreGate", "Actions", "PhoneServer", "RequestLog", "PhoneControl", "PhoneApi"]
family = [str(JAVA / "PinStore.java"), str(JAVA / "PinCrypto.java")]   # the family lock's PIN store, which the gate stands on
family += [str(JAVA / "KhatmaRule.java"), str(JAVA / "KhatmaJson.java"), str(ROOT / "tests/KhatmaTv.java")]   # 4.5 «ختمة البيت»: the real rule behind the real server
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp] + [str(PHONE / f"{n}.java") for n in pure] + family + [str(ROOT / "tests/PhoneRun.java")], check=True)
    run = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.phone.PhoneRun"], capture_output=True)
out = run.stdout.decode("utf-8")
print(out, end="")

check("4.3 S7: a text job that timed out is cancelled (never typed later, after the phone was told it failed and sent it again)",
      "job.cancel(false);" in text(PHONE / "PhoneActions.java") and "catch (java.util.concurrent.TimeoutException e)" in text(PHONE / "PhoneActions.java"))
# the remote's newer parts: apps, icons, launch, adhan stop, do, family
apps_src = text(JAVA / "PhoneApps.java")
main_src = text(JAVA / "MainActivity.java")
actions_src = text(PHONE / "PhoneActions.java")
check("the apps and icons are the favourites the home shows (Dock.shown, kids mode applied); an icon is only given for one of them",
      "Dock.shown(app, all)" in apps_src and "ParentalPolicy.visible(st," in apps_src and "if (!shown) return null;" in apps_src)
check("an app that asks for the PIN is never started by the phone: the home screen is brought up with the request and asks ON THE TV",
      "locked = Parental.needsPin(app, target);" in apps_src and "if (!locked) {" in apps_src and "putExtra(EXTRA_LAUNCH, target)" in apps_src and "pin_on_tv" in apps_src)
check("the home runs the request through the very guard of a tap, for the favourites and the pills only, once",
      "phoneRequested(" in main_src and "guarded(ParentalPolicy.REMOTE_APP, t, labelOf(t), () -> openPackage(t))" in main_src and "i.removeExtra(PhoneApps.EXTRA_LAUNCH)" in main_src
      and "for (String[] a : PhoneApps.apps(this)) shown |= a[0].equals(t);" in main_src)
check("kids mode shows the phone no pills and no app outside the allowed list", "if (st.kids) return out;" in apps_src and 'Parental.state(app).kids' in apps_src)
check("the family summary is read only and never carries the PIN", "public static Map<String, Object> family(" in apps_src and "pin_set" in apps_src and "Parental.pin(" not in apps_src and "PinStore" not in apps_src)
# 4.4 beta 3: the only way from the phone to ADB is to hand six digits to PairBridge.submit, taken only while the TV's own factory page armed the pairing (behind the family PIN)
_phone = "".join(text(p) for p in PHONE.glob("*.java"))
_allowed = _phone
for _w in ("(the TV's factory page armed it)", "the TV's factory page armed it", "(only while the TV's factory page armed it)", "PairBridge.submit(app, code)", "PairBridge.status(app)", "PairBridge.why()"):
    _allowed = _allowed.replace(_w, "")
check("the phone has no way to change the family lock, reset, uninstall or reach ADB: no such call anywhere in the phone package (but PairBridge.submit's six digits, taken only while the TV armed the pairing)",
      not re.search(r"setLocked|setKids|setAllowed|adbSet|adbReset|adbLock|turnOff\(|\.uninstall\(|deletePackage|uninstallPackage|Runtime\.getRuntime|ProcessBuilder|\"adb\"|pm clear|factory", _allowed)
      and _phone.count("PairBridge.") == 3 and 'if (!armedHere()) return "not_armed";' in text(JAVA / "setup/PairBridge.java"), "")
check("Back, Home and the arrows reach every app through our accessibility services when one is on (RemoteNav says which call; our own screens keep dispatchKeyEvent): see tests/remote_nav_test.py",
      'PhoneApps.pressKey(key)' in actions_src and "performGlobalAction(st.code)" in text(ROOT / "android/extras/src/main/java/sa/urtv/home/ExtrasA11yService.java") and "GLOBAL_BACK = 1" in text(JAVA / "RemoteNav.java") and "a.dispatchKeyEvent" in actions_src)
check("the adhan stop and the sleep timer go through the app's own code", "MusicService.stopAdhan(c)" in text(til / "PhoneBridge.java") and "SleepTimer.start(" in apps_src and "SleepTimer.MINUTES" in apps_src)
check("the favourites are looked up at most every few seconds and cleared on a package or favourites change; an icon comes from the cache after that check and expires",
      "APPS_TTL_MS = 5_000" in apps_src and "public static synchronized void invalidate()" in apps_src and "PhoneApps.invalidate();" in main_src and main_src.count("PhoneApps.invalidate();") == 2
      and "ICON_TTL_MS" in apps_src and apps_src.index("for (String[] a : apps(app)) shown |= a[0].equals(pkg);") < apps_src.index("ICONS.get(pkg)"))
check("kids mode and the locks reach the phone at once: the cache is cleared when they change, and launch looks at kids mode again",
      "PhoneApps.invalidate();" in text(JAVA / "Parental.java") and text(JAVA / "Parental.java").count("PhoneApps.invalidate();") == 3
      and "ParentalPolicy.visible(Parental.state(app), target)" in apps_src)
check("kids mode: a pill request from the phone is ignored by the home (it shows none); only its way out «@parental» opens (4.4 beta 3)", 'if (t.startsWith("@") && !"@parental".equals(t) && Parental.state(this).kids) return;' in main_src)
check("R-788: so is deleting a photo or a sound, and choosing what a sound is for", 'endpoint.equals("photodel") || endpoint.equals("audio");' in api
      and 'only(body, "id", "pin")' in text(PHONE / "Schema.java") and 'only(body, "op", "id", "as", "pin")' in text(PHONE / "Schema.java"))
check("cancelling the sleep timer from the phone is a PIN-protected change", '(endpoint.equals("do") && "sleep_cancel".equals(v.get("op")))' in api and 'only(body, "op", "pin")' in text(PHONE / "Schema.java"))
check("the new settings are the app's lists", re.findall(r"MINUTES = \{([0-9, ]+)\}", text(JAVA / "SleepTimer.java"))[0].replace(" ", "") == "15,30,60,90"
      and re.findall(r"IDLE_MINUTES = \{([^}]*)\}", text(ROOT / "android/app/src/main/java/sa/urtv/screensaver/Prefs.java"))[0].replace('"', "").replace(" ", "") == "1,2,5,10,15,30", "")

sys.exit(1 if failed or run.returncode != 0 or "FAIL" in out else 0)
