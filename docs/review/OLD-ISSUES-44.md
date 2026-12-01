# Old issues in 4.4: every problem ever reported, checked against the 4.4 head

## ملخّص للمالك

جمعنا كل مشكلة وصلتنا: بلاغات GitHub كلها (UrTV ومشغّل UrTV)، ملاحظات X، كل صفوف سجل الرجوعات (R-001 إلى R-518)، كل سطر «fix» ورقم F في
CHANGELOG وملفات المراجعة، قائمة «أخطاء معروفة»، BACKLOG، وتقارير المختبر كلها (فرع work/tester-report). وتحققنا لكل واحدة: هل الإصلاح موجود
في 4.4، وهل فيه اختبار يفشل لو رجعت المشكلة.

- **المحلول مع اختبار:** الأغلبية. كل صفوف السجل الـ ٤٣٠ وأكثر لها اختبار، ومجموعة `regressions` تنجح على 4.4.
- **أضفنا ١٠ اختبارات جديدة** لإصلاحات ما كان عليها اختبار (R-509 إلى R-518): دعاء من الفلاشة، أسهم «صرف العملات»، ألوان اليوم الوطني بعد
  «المباريات»، صفحة مخفية تشتغل بالخلفية، لقطة شاشة قديمة تنحسب جديدة، شعار تطبيق الإنقاذ، `updatechannel stable`، وغيرها.
- **غير موجود في 4.4: #42** (شاشة التوقف على TCL 65C7K). الإصلاح انضاف ثم انشال قبل الإصدار بسبب Play Protect، وصار لـ 4.5. السجل كان يقول
  «محلول» وصحّحناه.
- **مفتوح:** بلاغات Xiaomi «أكمل المشاهدة» (#56، السبب غير معروف بعد)، ساعة العقارب (#63)، باقي أمنيات #68، ونحو ٢٠ ملاحظة من المختبر
  وقائمة «أخطاء معروفة»، وملاحظات المراجعة المتوسطة (F135 إلى F142). لكل واحد اقتراح أصغر إصلاح تحت.
- **ما قدرنا نقرأ** مستودع urtv-reports ولا urtv-doctor (ما سُمح بالوصول من هذه الجلسة)، فبلاغات المستخدمين وصفوف D-xxxx اللي فيها بس
  ما دخلت. اللي منها وصل للسجل أو لـ GitHub موجود هنا.
- **أشياء يشوفها بس تلفزيون حقيقي:** قائمة فحص للمختبر في `tester/OLD-ISSUES-TV.md`.

## Scope and method

- Head: `origin/work/44-beta4` at `8de65f48`. This branch (`work/44-old-issues`) adds tests and register rows only; no app code changed.
- «In 4.4» is `git merge-base --is-ancestor <fix> 8de65f48` on the full history.
- **Statuses.** **FIXED+TESTED** the fix is in the head and a test fails if it is reverted. **FIXED-NO-TEST** the fix is in the head, but
  no such test exists. **NOT-IN-4.4** not in the head. **OPEN** not fixed. **CAN'T-TELL** the code looks right, but only a TV can show the
  symptom is gone (those are in `tester/OLD-ISSUES-TV.md`), or the code is in another repository. **NOT-A-BUG** by design.
- **Sources read.**
  - **GitHub.** All 41 issues of `tshi-dev/UrTV`, open and closed. `tshi-dev/UrTV-Player-new` has only dependency-bump pull requests and
    no issues. `urtv-data`'s issues could not be read from this session. Its data-health issue is mirrored as UrTV #71.
  - **The X reports** of 19 and 27 Nov.
  - **The register,** `docs/dev/REGRESSIONS.md`: every R-row and the «Known bugs» list.
  - **The release history:** `CHANGELOG.md` 4.0 to 4.4, every fix line and every F-number.
  - **The reviews:** `docs/dev/reviews/` (4.3.4 to 4.4), `docs/review/HARD-CASES-44.md`, `REVIEW-44-delta.md`, `docs/dev/CONTENT-REVIEW.md`
    and `VERIFY-2026-10.md`.
  - **The backlog,** `docs/dev/BACKLOG.md`.
  - **The tester:** every report under `tester/` on `work/tester-report`. `work/tester` and `work/44b4-tester-auto` hold only procedures.
  - **The earlier audit,** `docs/review/ISSUES-AUDIT-44.md` (branch `work/44-issues-audit`, merged). This file builds on it and rechecks
    its open rows.
- **Not read: `tshi-dev/urtv-reports` and `tshi-dev/urtv-doctor`.** Access was refused in this session. Reports and D-rows that exist only
  there are not in this file. The doctor reports the tester saved under `tester/` were read.
- **Privacy.** There is no reporter's name, handle, serial, address or network name here. Reports are given by number or date.
- **One row, one issue.** Several sources often name the same bug. The register row is cited and the issue is not repeated.

## The regressions gate

- **Local, on the head** (`python3 tests/regressions/run.py --no-browser`):
  - 293 of 294 files passed in 1404 s.
  - The one failure, `tests/check.py`, needs the private font files, which are in CI only.
- **New tests, run on their own:** `dua_usb_pick_test`, `old_fixes_44_test`, `regressions_index_test` and `privacy_test` all pass. Each new check was also run with its fix reverted, and failed as it should.
- **CI:** «Checks» (the full `tests/run.sh`, with the regressions group and `check.py`) on `2327eafc` passed: https://github.com/tshi-dev/UrTV/actions/runs/46545005013

## 1. GitHub issues and X reports (rechecked on the head)

| Issue | Saw | Fix in 4.4 | Guard | Status | Next |
|---|---|---|---|---|---|
| #42 (open) | The screensaver flashes and closes on a TCL 65C7K (Google TV). `appops … SYSTEM_ALERT_WINDOW allow` works until a power cut. | **No.** R-473 (`63af28e1`) declared the permission. R-384 (`4db53490`, review F134) took it out again, because Play Protect blocks that declaration (R-274). `OverlayNeed.ENABLED = false`. | `tests/overlay_need_test.py` pins that it is NOT declared | **NOT-IN-4.4** | 4.5: declare `SYSTEM_ALERT_WINDOW` only after a Play Protect scan of the signed APK, then set `OverlayNeed.ENABLED = true` (the row and the request are already written). Until then, `saver.sh overlay allow` after each power cut. R-473 and the Known-bugs line said «fixed»: both are corrected in this branch. TV check T1. |
| #56 (open) | «أكمل المشاهدة» says «يعمل» but nothing shows on a Xiaomi (Android 14). | R-354: the row says «ما يشارك» when the provider is empty, and logs the permission and the row counts (tag UrTVRows). | `tests/tv_rows_test.py` | **OPEN** (the cause) | Wait for a report that carries the UrTVRows line. TV check T2. |
| #63 (open) | An analogue clock. | Nothing. | — | **OPEN** (feature) | A «ساعة عقارب» choice in «الساعة», with the default unchanged. On the page, an inline SVG with three hands. On the home, a small `View.onDraw`. Test: a page .mjs at 10:10. |
| #68 (open) | Adhkar with sound, the adhan over apps, the dua al-wasila, Ethernet pairing, saving the settings on the TV. | Partly: the Kahf reminder, gold prices, the alert before the adhan, `saver.sh export`/`import`. | `tests/kahf_template_test.py` | **OPEN** (the rest deferred by the owner) | Two ready duas, as for Kahf, once the owner picks the audio source and its licence. |
| #71 (open, bot) | Match archive: one Moroccan league game 2–10 days old has no result. | Data, not app code (urtv-data `football/archive`). | the League fixtures workflow | **OPEN** (data) | Rerun urtv-data's «Football history» for that league. The issue closes itself. |
| #61, #62, #64, #67 | Reciter bin Humaid; a black screen while sound plays; the tournament tick; the control centre crash. | R-348, R-349, R-350, R-351 | `surah_set_test`, `black_screen_test`, `league_groups_test`, `control_center_token_test` | FIXED+TESTED | Reply and close when 4.4 ships. |
| #57, #60, #19, #37, #51 | Sideloaded apps; market names; WebView 66; the Settings key in apps; the Haier quick key. | R-268/R-311, R-012/R-018, R-112, the add-on's key filter, R-121 | `sideload_apps_test`, `market_names_test`, `webview66_test`, `settings_key_test`, `remote_keys_test` | FIXED+TESTED | #37: below Android 9 the key is still not caught outside our home (review 4.3.6 F6, section 2). |
| #15 (backlog part) | A Gregorian date without the Hijri line. | R-355 | `tests/hijri_line_test.py` | FIXED+TESTED | — |
| #1, #4, #9, #29, #32, #38, #46, #48, #49, #50, #52, #53, #54, #55, #58 | All closed before 4.4. Each one is a row of `ISSUES-AUDIT-44.md` 27–42. | R-117…R-122, R-035, R-028, R-038, R-059 and the 4.0 features | each row's guard (in the gate) | FIXED+TESTED | #54: going straight to the tuner on a TCL G10 is still not found (the owner said so on the issue). |
| #14, #15 (French), #36 (free card colours) | Wishes. | Owner decided no. | — | NOT-A-BUG (WON'T) | — |
| #11, #12, #16, #20, #25 | Not product bugs (pasted prompts, a login question, an empty report, an access request). | — | — | NOT-A-BUG | — |
| X 19 Nov: kids-mode exit | — | R-… (`MainActivity` «الخروج من وضع الأطفال») | `kids_exit_test`, `kids_exit_beta3_test` | FIXED+TESTED | — |
| X 19 Nov: a QR «لا يمكن الوصول» | The scanned link failed, the typed one worked. | R-352 (a hint under each QR), R-353 (the phone page logs each request) | `games_fixes_test`, `phone_request_log_test` | FIXED+TESTED, the cause CAN'T-TELL | TV check T3 (the log decides whether the request reached the TV). |
| X 27 Nov: the card shape | The size and corners did not reach the page. | `Prefs` → `&csize=`/`&ccorner=` → CSS | `tests/card_shape_chain_test.py` (added after the earlier audit) | FIXED+TESTED | — |
| X 27 Nov: a dua from a USB stick | The stick → «صوتياتي» pick → dua path. | `DuaActivity` + `AudioActivity` pick mode | **`tests/regressions/dua_usb_pick_test.py`, new: R-509** | FIXED+TESTED (guard added here) | — |
| X 27 Nov: Ja'fari method, crests, photos add/delete, adhan per prayer, own adhan, findability | — | R-327…R-333, R-336, R-337, R-340, R-343, R-347 | each row's guard | FIXED+TESTED | — |

## The guards added on this branch

| Row | What it guards | Test | Reverted-fix check |
|---|---|---|---|
| R-509 | A dua's sound from a USB stick: «صوتياتي» in pick mode shows the stick row and hands the copy back. | `tests/regressions/dua_usb_pick_test.py` | Turning `if (pick) { hand(a.item)…` off fails it. |
| R-510 | ▲/▼ in «صرف العملات» stay in the currency view (tester step 28; the Known-bugs line is removed). | `tests/regressions/old_fixes_44_test.py` | — |
| R-511 | 4.3.5 F13: national-day colours after «المباريات» (the `PAGE_FULL` gates in the catch-up). | same | Removing the gate fails it. |
| R-512 | 4.4 F126: the side-cards layout listener goes with a dead renderer. | same | Removing it in `onRenderProcessGone` fails it. |
| R-513 | 4.4 F143: an empty capture is not «saved», and the old PNG is gone. The test runs `tv.shot` with a stub TV. | same | Removing the `os.remove` fails both checks. |
| R-514 | 4.3.7 F1: no tracked symlink. | same | — |
| R-515 | 4.3.5 F10/F11: a hidden page does no clock or matches work. | same | Removing `turn`'s gate fails it. |
| R-516 | `saver.sh updatechannel stable` means latest. | same | Changing the mapping fails it. |
| R-517 | Every app's TV banner is `@drawable/banner`, 16:9, never the stretched icon (the rescue app). | same | Pointing the rescue app's banner at the icon fails it. |
| R-518 | The owner-TV round sets `LC_ALL=C.UTF-8` before any `sed` (Arabic station names). | same | — |

Also corrected in the register: the R-473 row and the «Known bugs» line for #42 (not in 4.4).

## 2. NOT-IN-4.4 and OPEN: what is missing and the smallest fix

None of these was applied here: they are app code. Grouped by how much they matter for 4.4.

**Not in 4.4**
- **#42, the TCL 65C7K screensaver.** See section 1. The fix is written but dormant: 4.5, after a Play Protect scan.

**Open, worth a decision before 4.4 ships**
- **The rescue app is never updated.**
  - What happens: `install.sh all` has no `urtv-rescue.apk`, and the in-TV updater skips it. The rescue app stays at its 4.3.3 build, and the doctor reports «تطبيقاتنا» as behind (tester, doctor reports).
  - Fix: in `install.sh`, `push_install urtv-rescue.apk` only when the rescue app is installed and older. Add a source check.
  - TV check T13.
- **«كنبة» side cards are drawn over the first column of «كل التطبيقات»** (tester 44rc1, rc3).
  - Cause: the cards are added to `android.R.id.content` (`MainActivity.java:781`).
  - Fix: hide them while the grid is open. Add a source check.
  - TV check T10.
- **The first run's USB question does not show** (adbd «Invalid base64 key», seen on 4.4).
  - Fix: log the key blob's length and adbd's first answer. With no prompt in 20 s, reconnect once and offer the key again. The runner already resumes after a restart.
  - TV check T18.
- **A reinstall wipes the home's setup record, so «تراجع» inside the home leaves apps off.** The rescue side is fixed (R-359).
  - Fix: when the home's own record is empty, read the rescue app's kept copy. Do it with F125.
- **Review 4.4, mediums:**
  - **F135:** on TVs with a setup wizard, Home is handed back over the wizard. Fix: `roleAtBoot` marks `reapplyTried` for `StockHome.WRAITH`, and `RoleBootRule` gives NONE once `WizardHome.FILE` exists.
  - **F136:** the setup can say «Home opens UrTV» when the add-on's catch cannot act. Fix: the add-on answers whether it can act; else `SAID_NO_CATCH`.
  - **F137:** a lost settings file restores only the city. Fix: decide fresh or empty before `CityKeep.restore` (`Prefs.java:167`), and apply the city last. A Java run test is possible.
  - **F138:** one failed restore loses the copy for good. Fix: keep PENDING for a few tries, and the home refuses a much smaller copy.
  - **F140:** a «never» chosen in the TV's settings is overwritten at every boot. Fix: clear the kept minutes when our row or `saver.sh idle` sees «never».
  - **F141:** `CpuClass` turns «الوضع الخفيف» on for updating TVs. Owner's call: limit it to fresh installs, or add a release-note line.
  - **F142:** a refused `pm enable` drops the package from the ledger. Fix: re-read `pm list packages -d`. A stubbed-pm test is possible.
  - **F143** (the rest): no retry after a silent timeout for an optional app (`install.sh:330-334`); check the identity before the wake key (`tv.py:754`).
  - **F68, F76** (in the review): see sections 3 and 4.
- **4.3.6 F6: below Android 9 the remote's Settings key does nothing outside our home** (part of #37).
  - Cause: the blanket check at `SettingsKey.java:119`.
  - Fix: `if (sdk < MIN_FILTER_SDK && homeFront) return false;`, plus a case in `settings_key_cases.tsv`. Or record the owner's «no» in `docs/TVS.md`.

**Open, smaller**
- **The next-prayer minute flips on a cold start.** Fix: keep the computed time when the fetched one differs by 1 minute or less. Test: a `page.test.mjs` case.
- **The matches card shows last evening's game after midnight.** Fix: drop a finished game 6 h after its end. TV check T21.
- **The iqama bar covers the apps page's first row.** Fix: a top inset there, or hide the bar. TV check T22.
- **A dock of 3 apps leaves a wide empty bar.** Fix: size the bar to its apps. TV check T23.
- **Home jank of 9–25 % on a TCL** (the limit is 15 %). Fix: profile it (S-41) and keep the warm-up out of the walk. TV check T4.
- **Density 640 comes back after every reboot.** The TV does this, not our code. Fix: `tv.py --reboot` compares `wm density` before and after and prints a `!!` line with `wm density reset`. TV check T14.
- **«سلّموا الريموت لـ %s».** Fix: «إلى %s» (`GameActivity.java:247`, `Words.java:283`).
- **The launcher's `hijriMonth` returns 0 on an exception** (`PrayerTimes.java:306`, VERIFY 5.5). Fix: the tabular fallback, as the page has.
- **PIN: an unreadable lock record and the wall-clock lockout fail open** (`PinStore.state()`, VERIFY 5.2/5.3). Owner's look (the PIN).
- **4.3.7 F4:** the doctor bar does lookups at every resume while its flag is off.
- **The games ignore the TV's font size** (BACKLOG, planned for 4.5). Fix: scale them by `Configuration.fontScale`.
- **The review lows:** F103–F119, F125, F144, F150, and 4.3.5 F6/F12, 4.3.6 F5/F9, 4.3.7 F5–F8. Each has its one-line fix in sections 3 and 4. The cheapest are F111 (`sceneBlank = false`) and F113 (`prayersAsked = false` in `onResume`).

**Remaining FIXED-NO-TEST, with the test to add**
- **4.4 F43 «٢ يوم»:** fixed by the dual-noun table (`template.html:1892`). Test: a page .mjs where a count of 2 reads «يومين». 4.4.md still lists it as open.
- **VERIFY 5.7, a page with no stamp:** `Updater.java:155-157` refuses it. Test: a `PageStampRun` case where a page with no stamp counts as older.
- **Rows with a real test but no R-row** (register work only): the black video (`black_video_test`); the add-teams freeze (`add_lag_test`, `add_lag.test.mjs`); Libya's prayer method (`prayer_math_test`); the converter's 0 (`markets_page_test`); the frozen «كل التطبيقات» (`frozen_screen_test`); the presets dialog (`presets_test`); the app icons (`apps_look_test`); the weather card (`audit_44_test`); the games review 629 (`games_fixes_test`); the three layout bugs a/f/h (`layout_bugs_44b4_test`).

**Stale lines to clean** (docs only):
- The «Known bugs» lines that are fixed now: the converter's 0 and its separators, «رملي», the league ticks (R-350), the radio after a WebView update (R-357).
- 4.4.md still lists F41 (R-381), F43 and F33 as open.

## 3. CHANGELOG, F-numbers, the register after R-347, Known bugs, BACKLOG


Head audited: work/44-old-issues = a4dba69b (origin/work/44-beta4 8de65f48 + one commit adding R-509). Read-only audit, 1 Dec 2026.

How it was done: every bold fix line of CHANGELOG 4.0 → 4.4 was matched to an R-row. 4.0 → 4.3.6 lines were already seeded into
R-001…R-347 (the previous audit found those guarded; spot-checked here: 4.0 R-068/071/081/084/086, 4.1 R-067/069/070, 4.2 R-058/062-065,
4.3.3 R-012-015, 4.3.4 R-001/004-008, 4.3.5 R-275-277, 4.3.6 R-278-281: all present). The 4.4 and 4.3.7 lines were mapped one by one; the
lines with **no R-row** were checked against tests/ (the guard opened). F-numbers come from commit subjects and the review files' headings
(the review files themselves are the other helper's). Much history before 18 Nov is squashed into 8c2e06ea, so the fix commit of an older
fix is that commit.

Legend, Status: FIXED+TESTED / FIXED-NO-TEST (no guard, or a guard that would still pass with the fix reverted) / NOT-IN-4.4 / OPEN / CAN'T-TELL.

### A. CHANGELOG fix lines with no R-row (the focus)

| Source | Saw | Cause | Fix commit | In 4.4 | Guard | Status | TV-only | Next step |
|---|---|---|---|---|---|---|---|---|
| CHANGELOG 4.3.5 «الفيديو يطلع أسود بعد فترة» + 4.4 «شاشة التوقف لا تبقى شغّالة تحت تطبيق آخر» (one fix, listed twice) | after hours on, every video in YouTube/other apps plays black until a power cycle | the full-screen screensaver activity kept a live WebView renderer behind the video app on low-RAM TVs; the page's intervals kept running hidden | 8c2e06ea (squashed), CHANGELOG a80161a3 | yes | `tests/black_video_test.py` (MainActivity.onStop frees + finish; every WebView owner frees on leave; page hidden gate run on node) | FIXED+TESTED | partly (the black video itself) | add an R-row (none exists) |
| CHANGELOG 4.4 «إضافة الفرق والدوريات بلا تجمّد» | adding teams or leagues froze; club search lagged (owner, build 570) | «الدوريات كاملة» rebuilt the list per key, searched 800 leagues and clubs on the UI thread | 38311d0e / merge fff0e44c | yes | `tests/add_lag_test.py` (+ AddLagRun.java), `tests/add_lag.test.mjs` | FIXED+TESTED | no | add an R-row |
| CHANGELOG 4.4 «مفتاح ADB» | the TV's ADB key list filled / key left on the TV after undo | key kept or regenerated per run; not deleted on «تراجع»/factory give-back | in 8c2e06ea (4.4 F20) | yes | `tests/setup_runner_test.py:87`, `tests/factory_test.py:49`, `tests/setup_engine_test.py:150` | FIXED+TESTED | no | related R-261; add «deleted on undo» to R-261's guard text |
| CHANGELOG 4.4 «أوقات الصلاة في ليبيا» | Libya on Egypt's method: Fajr ~8 min before Benghazi's published table | no Libya method | 8c2e06ea (PR #23 data) | yes | `tests/prayer_math_test.py` → `tests/PrayerMathRun.java:126-138` (Tripoli → 101; Benghazi each month within 1 min), `tests/prayer_method_test.py` | FIXED+TESTED | no | add an R-row |
| CHANGELOG 4.4 «الإيثرنت وخدمات الشبكة ما تنطفي أبداً» | a TV box with no network after an OTA (preventive) | ethernet/netd/nsd/dhcp/pppoe not in core | f7cee08b | yes | `tests/connectivity_keep_test.py` (R-312's guard, extended) | FIXED+TESTED | no | none |
| CHANGELOG 4.4 «مزوّد الوسائط في تلفزيونات Google ما ينطفي» | (preventive) USB files unreachable if a list named Google's media provider | `com.google.android.providers.media.module` not protected by name | abc22e90 (R-456 commit) | yes | `tests/usb_lists_test.py` (STORAGE list) | FIXED+TESTED | no | none |
| CHANGELOG 4.4 «ألعاب Google Play ما تنطفي تلقائياً» | Play Games (and its saves) turned off by the safe list | on tcl-safe.txt | 8c2e06ea («fix 17») | yes | `tests/input_guard_test.py:147` | FIXED+TESTED | no | none |
| CHANGELOG 4.4 «زر القائمة على بطاقة يُتلى الآن», «المصادر على أجهزة CVTE», «ما نلحّ عليك…», «تنبيه التحديث دائماً» | behaviour changes, not bugs | – | 8c2e06ea | yes | `black_screen_test.py`, `tv_vendor_test.py`, `setup_runner_test.py`, `updates_bell_test.py` | FIXED+TESTED | no | none |
| CHANGELOG 4.4, the other ~95 fix lines (lines 10-80, 91-129) | each its own symptom | – | the R-row's commit (list below) | yes | R-268…R-347, R-348…R-509 | FIXED+TESTED (index test enforces the guard file) | see R-row | none (exceptions in section C) |
| CHANGELOG 4.3.7 (TCL remote, Wi-Fi, fromEntries, protected features, accounts, doctor offer, boot crash, ClassCast log) | – | – | a1349720, 4db53490, f0d0a028… | yes | R-362, R-312, R-381, R-380, R-450, R-382, R-383, R-356 | FIXED+TESTED | R-362 yes (Percee unverified) | R-362 stays «cause not proven» |

### B. «Known bugs, not fixed yet» (docs/dev/REGRESSIONS.md:396-424), rechecked on the head

| Source | Saw | Cause | Fix commit | In 4.4 | Guard | Status | TV-only | Next step |
|---|---|---|---|---|---|---|---|---|
| Known bug, step 10 | phone page keys did nothing on YouTube's profile picker | not known | – | – | – | CAN'T-TELL | yes | re-check on a TV |
| Known bug, steps 39/60-63/86/91 | USB question never shows on the first «جهّز كل شي» until a restart | adbd «Invalid base64 key» after install (R-134 fixed one cause in 4.2; seen again 4.4) | – | – | R-134 guards the earlier cause only | OPEN | yes | needs the TV's adbd log; smallest fix: when no prompt shows within ~20 s, say «أعد تشغيل التلفزيون ثم كمّل» and resume after the reboot (the runner already resumes) |
| Known bug, step 28/28b | home stocks card inner padding 36 px, not 24 | not known (code pins 24) | – | – | `tests/fix181_test.py` item 17 (source only) | CAN'T-TELL | yes | re-measure on a TV |
| Known bug, step 28 | ▲/▼ from «صرف العملات» left the currency view | ▼ went to «محفظتي» | 8c2e06ea | yes | none: no test reads `fxBtn.setNextFocusUpId`/`DownId` | FIXED+TESTED (guard added here: R-510, `tests/regressions/old_fixes_44_test.py`) (line is stale) | no | test below (T1); remove the line, add an R-row |
| Known bug, step 27 | converter shows «٠٫٠٠٠٠٠٠» for 0; amount has no separators | fxNumber used %.6f under 0.01; raw typing shown | 8c2e06ea | yes | `tests/MarketsRun.java:123-127` via `markets_page_test.py` (fxNumber(0)=="0", typedAmount separators) | FIXED+TESTED (line is stale) | no | remove the line, add an R-row |
| Known bug, step 34 | next-prayer minute flips by one on a cold start | page draws computed times, then Aladhan's answer replaces them (`step28b_test.py` 33-3 pins this order) | – | – | – | OPEN | no | proposal: keep the computed minute when the fetched time differs by ≤1 min on the same day (or compute the countdown only from the computed table); page.test.mjs case: computed 12:01, fetched 12:02 → shown 12:01 |
| Known bug, steps 34/35 | markets header «أسعار متأخرة» with 5-min-old data | wording | 8c2e06ea (reworked: `MarketData.liveFresh` 150 s → «مباشر» / «أسعار متأخرة» / «غير مباشرة») | yes | `step28b_test.py` 34-B (page side) | CAN'T-TELL (5-min-old data with live on still says «متأخرة», which is true) | no | owner to decide if still a bug; else drop the line |
| Known bug, step 35 | English matches «Started 4:25…» cut; 3-button stock card uneven | – | 8c2e06ea (the English string no longer exists; 35-3 pins the stock card's one actions row) | yes | `step28b_test.py` 35-3 (stock card only) | CAN'T-TELL | yes | re-check English on a TV |
| Known bug, step 37 | «رملي»: reciter letter index nearly invisible; reminder card over the clock | – | 81c84243 | yes | `tests/layout_bugs_44b4_test.py` (h) | FIXED+TESTED (line is stale) | partly | remove the line, add an R-row |
| Known bug, steps 38/41 | saver «المباريات» card shows last evening's game after midnight | not known | – | – | – | CAN'T-TELL | yes | needs a TV at 00:xx with games |
| Known bug, step 39 | setup «Done» did nothing; TV unmuted ~20 s after a restart | not known; only logging added | – | – | `mute_keep_test.py:33` (logs only) | CAN'T-TELL | yes | read the UrTV mute log lines on the next report |
| Known bug, step 46 | control centre: last row title cut; «تخصيص» starts scrolled; Back closes all | panel since redesigned | – | – | control_center_test (redesign) | CAN'T-TELL | yes | re-check on a TV |
| Known bug, steps 71/73/76 | home tray jank 9-19 % (was 0.5 %) | not known | – | – | – | OPEN | yes | measure with `optimize/measure.sh` on a weak TV |
| Known bug, step 71 | league chooser tick boxes drawn empty | – | fff0e44c (R-350) | yes | `tests/league_groups_test.py` | FIXED+TESTED | yes | re-check on a TV |
| Known bug, step 71 | UrTV Player tile gone from suggested apps; Open Shelf card past safe area | not known (PLAYER_CERT is pinned) | – | – | `suggested_apps_test.py` (cert only) | CAN'T-TELL | yes | re-check on a TV |
| Known bug, step 71 | radio stopped silently when System WebView updated | home process killed | 8180643a (R-357) | yes | `tests/resume_offer_test.py` | FIXED+TESTED (mitigated: «كمّل الإذاعة» offered, no auto-restart) — line is stale | partly | reword the line or remove it |
| Known bug, step 71 | iqama bar drawn over the apps page's first row | – | 81c84243 | yes | `tests/layout_bugs_44b4_test.py` (f) | FIXED+TESTED (line is stale) | partly | remove the line, add an R-row |
| Known bug, step 73 | matches page source line runs into the title | – | R-021 (4.3.2) | yes | R-021's guard | FIXED+TESTED | yes | none |
| Known bug, step 76 | dock of 3 apps leaves a wide empty bar | – | 81c84243 | yes | `tests/layout_bugs_44b4_test.py` (a) | FIXED+TESTED (line is stale) | partly | remove the line, add an R-row |
| Known bug, steps 88/92 | setup says Home step failed while Home works | add-on waited 10 s | cc360761 (R-358) | yes | `tests/bound_wait_test.py` | FIXED+TESTED | yes | re-check on a slow TV |
| Known bug, step 92 | reinstall loses the setup record: «تراجع» and rescue leave 18 apps off | the ledger lives in the home's private files | 3e00dc8c, d1b61b28 (R-359, R-361: rescue side) | yes (rescue) | `tests/ledger_keep_test.py` | OPEN (home side) | no | «تراجع» inside the home still reads only its own (wiped) ledger; fix: when its disabled-by-us.txt is empty, ask the rescue app for its kept copy (the LedgerReceiver path R-361 already uses), or fall back to `pm list packages -d` ∩ SetupLists; with F125 |
| Known bug, step 93 | rescue leaves our screensaver | owner's call: keep ours, say so | 2053a274 (R-471) | yes | `tests/rescue_test.py` | FIXED+TESTED (by design) | no | none |
| Known bug, GitHub #42 | screensaver flashes then closes on TCL 65C7K Google TV | Android drops the overlay grant at each boot unless SYSTEM_ALERT_WINDOW is declared | 63af28e1 (R-473) then **undone** by 4db53490 (R-384, F134) | **no**: manifest has no SAW, `OverlayNeed.ENABLED = false`; CHANGELOG 4.4 says «مؤجّل لـ 4.5» | `tests/overlay_need_test.py` now guards the *absence* | NOT-IN-4.4 | yes | R-473's «Fixed 4.4» and this Known-bug line («the app declares SYSTEM_ALERT_WINDOW…») are wrong: mark R-473 «deferred to 4.5 (R-384)»; 4.5: declare SAW after a Play Protect scan of the signed APK and set ENABLED true; meanwhile `optimize/saver.sh overlay allow` (lost at power cut) |
| Known bug, GitHub #56 | «كمّل المشاهدة» never appears on Xiaomi | Xiaomi's provider returns no rows (why unknown) | 6b229a9c (R-354: a «ما يشارك» card + log) | yes | `tests/tv_rows_test.py` | OPEN (diagnostic only) | yes | wait for a report with the UrTVRows line |

### C. R-rows after R-347 (R-348 … R-509, 94 rows)

All have an existing guard file (regressions_index_test), all commits are ancestors of the head, so FIXED+TESTED, except:

| Source | Saw | Cause | Fix commit | In 4.4 | Guard | Status | TV-only | Next step |
|---|---|---|---|---|---|---|---|---|
| R-473 | see #42 above | – | 63af28e1, undone 4db53490 | no | overlay_need_test (now the opposite) | NOT-IN-4.4 | yes | fix the row's «Fixed» column |
| R-354 | Xiaomi continue watching | – | 6b229a9c | yes | tv_rows_test | FIXED+TESTED for the card/log only; bug OPEN | yes | as above |
| R-456 | USB drive not seen after setup until restart | «NOT proven» (row says so) | abc22e90 | yes | usb_lists_test | CAN'T-TELL | yes | needs a report |
| R-362 | TCL OTT Android 8 remote dead after install | partnercustomizer kept; cause not proven | a1349720 | yes | setup_engine_test, keep_restore_test | CAN'T-TELL (cause) | yes | TV re-check |
| R-357 | radio stops on WebView update | – | 8180643a | yes | resume_offer_test | FIXED+TESTED (offer, not restart) | partly | none |
| R-379 | agent retried scan on TVs with no ADB | doc row | 045d8cfe | yes | tvs_doc_test | FIXED+TESTED (doc) | no | none |

Fix commits (first commit naming the row): R-348…353 fff0e44c (merge), R-354 6b229a9c, R-355 2557d0e6, R-356 32e1f5ed, R-357 8180643a,
R-358 cc360761, R-359 3e00dc8c, R-360 afab5a3b, R-361 d1b61b28, R-362 a1349720, R-363 e4fa1b8d, R-364 7aa9a091, R-365 5b6587f4,
R-366 1469ccc3, R-367 d6cddca2, R-368 90cf50c4, R-369 1671f59e, R-370 1211152d, R-371 6f4c6abf, R-372 28d0c88f, R-373 19b3a75c,
R-374 888c3def, R-375 21ba4dc7, R-376 88fe03d6, R-377 a02bf877, R-378 fea649f2, R-379 045d8cfe, R-380 c45c548b, R-381 f0d0a028,
R-382 b8ca2a3f, R-383/384 4db53490, R-400 7dc0ea70, R-401 197d8bc9, R-402 e32444e2, R-403 1deb9eec, R-404 dd7c3360, R-405 84ee35d1,
R-406 65c6f726, R-407 61be8373, R-408 ca788b31, R-409 2d4d0136, R-410 4baf3cf4, R-411 9a9b5792, R-412 fab08600, R-420 f31b66a9,
R-421 70f03669, R-422 d5e4f830, R-423 d21235ab, R-424 6e65e7b0, R-425 ec4961b5, R-426 326a6a78, R-427 9c47cc80, R-428 7e26a748,
R-429 57026ceb, R-430 469d7be9, R-431 2b2b80a0, R-432 32878200, R-433 30f2e926, R-434 f84084aa, R-435 f3581d06, R-436 6b44ebb5,
R-437 1a04dc55, R-450 220bc43a, R-451 39e332ca, R-452 72df32d1, R-453 ab941267, R-454 ae0bcc1f, R-455 95da54c9, R-456 abc22e90,
R-470 a3c4875d, R-471 2053a274, R-472 c419ee3a, R-473 63af28e1, R-474 3e732939, R-475 d7ca8589, R-482…484 33fcc0f0, R-500 3b6e951b,
R-501 2766aa91, R-502 22067af8, R-503 9dae16a3, R-504 ff35b317, R-505…508 2de2b2b1, R-509 a4dba69b (on this branch only).
TV-only (On TV = Y): R-401, R-404…R-407, R-409, R-410, R-450…R-453.

### D. F-numbers (review findings)

| Source | Saw | Cause | Fix commit | In 4.4 | Guard | Status | TV-only | Next step |
|---|---|---|---|---|---|---|---|---|
| 4.3.4 F1, F2 | PIN cancel → hidden list; Menu in edit opens «المصادر» | – | (4.3.4) | yes | R-257, R-258 (qa_434_test) | FIXED+TESTED | no | none |
| 4.3.5 F1-F5, F7-F11 | safe page / safe mode / WebView 66 / hidden gate | – | (4.3.5, squashed 8c2e06ea) | yes | R-275…R-277, R-112, black_video_test | FIXED+TESTED | partly | none |
| 4.3.5 F13 | home cards turned national-day green after returning from «المباريات» (21-25 Sep, 20-24 Feb) | return from hidden called tickDates/applyNight in every layout | 34d65e30, a18122f5 | yes | black_video_test checks only that `PAGE_FULL = true` comes late; nothing checks the `PAGE_FULL &&` gate in the visibilitychange handler (template.html:1223/1225) | FIXED+TESTED (guard added here: R-511, `tests/regressions/old_fixes_44_test.py`) | no | test T2 |
| 4.3.5 F6 (low) | no WebView: card vanishes silently, one failure kills it for the process | – | – | – | – | OPEN | yes | retry on onResume after 60 s; one quiet line |
| 4.3.5 F12 (low) | review_gate passes a misspelled heading | tooling | – | – | – | OPEN | no | count `### F<n>` headings vs parsed |
| 4.3.6 F1-F4 | Android ≤6 setup stops; factory step; HANDLERS_SAID; no-Settings TV lost lists | – | 4c933351 | yes | input_guard_test, setup_community_test | FIXED+TESTED | no | none |
| 4.3.6 F7, F8, F10 | homeKeyLost always «lost» on 9/10; silent catch; settings_key_test never ran | – | e9ae6e2e | yes | settings_key_test (+cases.tsv) | FIXED+TESTED | partly | none |
| 4.3.6 F6 (medium) | below Android 9 the Settings key outside our home does nothing (HDMI picture mode unreachable) | blanket `if (sdk < MIN_FILTER_SDK) return false;` (SettingsKey.java:119) | – | still there | – | OPEN | yes | `if (sdk < MIN_FILTER_SDK && homeFront) return false;` + settings_key case, or the owner's word in docs/TVS.md |
| 4.3.6 F5, F9 (low) | old community-list TVs re-enable keep names; api26 test reads only literal numbers | – | – | – | – | OPEN | no | per review |
| 4.3.7 F1 | (repo) node_modules symlink tracked | – | 5632e750 | yes | none | FIXED+TESTED (guard added here: R-514, `tests/regressions/old_fixes_44_test.py`) | no | test T5 |
| 4.3.7 F2, F3 | changelog promised more than the code (fix needs a setup re-run; doctor bar) | doc | 5632e750 | yes | – | FIXED (doc) | no | none |
| 4.3.7 F4-F8 (low) | doctor-bar lookups; release-branch gate; unsigned code text; wildcard drops 47 entries; reversed guard | – | – | – | – | OPEN | no | per review |
| 4.4 F89-F102 | photos, match archive, Fajr at other prayers, pairing, lite mode, HDMI fav, look panel, tester round | – | see R-336…R-347, R-361 | yes | photo_size, match_archive, adhan_keep, audio_adhan_thread, pair_retry/pool/deadline, look_panel_affinity, lite_auto, input_fav, tester_auto | FIXED+TESTED | no | none |
| 4.4 F91 | release gate red (attribution) | 25 pre-rule commits | aa0d1e73 | yes | attribution_test | FIXED+TESTED | no | none |
| 4.4 F120-F124, F127-F129, F131, F132 | rescue ledger copy, side cards (trim, clean mode), «ما يشارك», false «توقفت الإذاعة», request log, SKIP=pass, pool | – | d1b61b28, 979c4ed2 | yes | ledger_keep, side_cards_clean, tv_rows, resume_offer, phone_request_log, photo_size, pair_pool, lite_auto | FIXED+TESTED | no | none |
| 4.4 F126 (low) | a dead renderer leaves the side cards' layout listener | – | d1b61b28 (SideCards.java:157) | yes | side_cards_test:32 checks `removeOnGlobalLayoutListener(fitter)` anywhere in the file: also in drop(), so it passes with F126 reverted | FIXED+TESTED (guard added here: R-512, `tests/regressions/old_fixes_44_test.py`) | no | test T4 |
| 4.4 F130 (low) | auto-round leaves branches; storage29 guard | tooling | 979c4ed2 | yes | tester_auto_test (part) | FIXED+TESTED | no | none |
| 4.4 F133, F134 | boot crash (second goAsync); SAW declared | – | 4db53490, 057e32e6 | yes | R-383, R-384 | FIXED+TESTED | partly | none |
| 4.4 F139 | «ساعة التلفزيون غير مضبوطة» all day after a boot before NTP | «off» kept 24 h | 46dd3883 | yes | clock_skew_test (grep of WHEN_OFF_MS) | FIXED+TESTED (one running dream keeps it) | yes | none |
| 4.4 F143 | stale screenshot reported as new | local PNG never removed before a try | 46dd3883 (tv.py:799) | yes | shot_empty_test does not fail with it reverted (review says so) | FIXED+TESTED (guard added here: R-513, `tests/regressions/old_fixes_44_test.py`) (that part); install 1500 s ×2 and wake without check_identity OPEN | no | test T3; open parts: no retry after a silent timeout for an optional app (install.sh:330-334), check_identity before KEYCODE_WAKEUP (tv.py:754) |
| 4.4 F145-F148 | «أقرب رقم» crash, domino bots, welcome OK turns parts off, keeper lost | – | 2de2b2b1 | yes | R-505…R-508 (new_games, parts, restore_scripts) | FIXED+TESTED | no | none |
| 4.4 F149 | side cards on after update, not said | default changed | 2de2b2b1 (help + release notes) | yes | – | FIXED (doc) | no | none |
| 4.4 F135 (medium) | wizard TVs: Home given back over setupwraith; misleading notice | roleAtBoot NOTICE without reapplyTried; reapplyIfLost ignores the holder | – | no fix | – | OPEN | yes | roleAtBoot marks reapplyTried for StockHome.WRAITH; RoleBootRule gives NONE for WRAITH once WizardHome.FILE exists |
| 4.4 F136 (medium) | setup says «Home opens UrTV» when the catch cannot act (Xiaomi A14) | homeCatchOn reads the pref, not homeKeyActive | – | no fix | – | OPEN | yes | add-on answers whether the catch can act; SAID_NO_CATCH otherwise |
| 4.4 F137 (medium) | settings file lost (R-403 case): only the city comes back, then the home's copy is overwritten by defaults | CityKeep writes 5 keys before the «fresh» check (Prefs.java:167) | – | no fix | – | OPEN | no | decide fresh/empty before CityKeep.restore; apply the city last |
| 4.4 F138 (medium) | screensaver reinstalled while the home is busy: settings copy lost for good | restoreSoon clears PENDING on an exception | – | no fix | – | OPEN | no | keep PENDING (few retries); export nothing until restored; home refuses a much smaller copy |
| 4.4 F140 (medium) | a «never» chosen in the TV's settings is overwritten at each boot | IdleKeep.atBoot can't tell «never» from the firmware reset | – | no fix | – | OPEN | yes | clear kept minutes when our row/`saver.sh idle` sees «never» while running; say in docs/SETTINGS.md |
| 4.4 F141 (medium) | 4-core ≤1.4 GHz TVs that were «normal» get lite mode after the update | CpuClass.weak in Prefs.java:678 | – | no fix | – | OPEN (owner's decision) | no | owner's word + release-note line, or fresh installs only |
| 4.4 F142 (medium) | a refused `pm enable` drops the package from the ledger: «تراجع»/restore/rescue never turn it back on | healKept drops lines without re-reading | – | no fix | – | OPEN | no | re-read `pm list packages -d` (as undo does) and drop only what is on |
| 4.4 F125, F103-F119, F144, F150 (low) | see docs/dev/reviews/4.4.md | – | – | – | – | OPEN | mixed | per review (other helper) |

### E. BACKLOG (docs/dev/BACKLOG.md)

| Source | Saw | Cause | Fix commit | In 4.4 | Guard | Status | TV-only | Next step |
|---|---|---|---|---|---|---|---|---|
| BACKLOG 4.5 «The games and the TV's font size» | a person with large text gets normal-size games | game screens sized in design pixels | – | – | – | OPEN (planned 4.5) | yes | scale game sizes by `Configuration.fontScale` (as the settings' text_scale does) |
| BACKLOG «Split tv.html» | weak TVs wait on a 775 KB page | – | R-286 (4.5 branch) | no (4.5) | lessons_test, check.py budget | NOT-IN-4.4 (planned 4.5) | no | none for 4.4 |
| BACKLOG, the rest | design wishes (scope words, tags, icons, tvOS ideas, key table, baseline profile) | – | – | – | – | not bugs | – | – |

### F. tests/regressions/ (what each gate test guards)

attribution (no AI identity in released commits; F91 allow list) · dua_usb_pick (R-509: a dua's sound from a USB stick) · games_release
(no unreleased game ships) · keep_list (R-KEEP: no list names a keep.txt package) · key_handlers (R-KEYS: edit modes never swallow app/colour/maker
keys) · legacy_guards (source rules for old rows that had none, plus a scripted keep.sh) · lessons (machine-checkable LESSONS rules) ·
no_bundled_packs (no photo pack in an APK) · privacy (no IP/serial/Wi-Fi/MAC in tracked notes) · regressions_index (every row has an existing
guard, unique id, Y rows in the smoke list, no IP) · release_gate_ci (publish only after checks + gate) · tester_guards (on-TV tester's fixed bugs)
· ui_thread_ipc (no new cross-process or disk call on a UI path; baseline with reasons) · run.py (runs all of them and every named guard).

### Proposed CI tests for FIXED-NO-TEST (T1–T5 are done on this branch: R-510 to R-514)

- **T1 currency view ▲/▼ (Known bug step 28):** in `tests/markets_page_test.py`, assert MarketsActivity.java contains
  `fxBtn.setNextFocusDownId(k == 3 && below != null ? below.getId() : View.NO_ID);` and `fxBtn.setNextFocusUpId(k == 3 ? fxBtn.getId() : View.NO_ID);`
  (lines 506-507). Then drop the Known-bug line and add an R-row.
- **T2 4.3.5 F13 (national-day colours on return):** in `tests/black_video_test.py`, take the `addEventListener('visibilitychange'` handler of
  src/template.html and assert it has `if(PAGE_FULL && typeof tickDates === 'function') tickDates();` and `if(PAGE_FULL && typeof applyNight === 'function') applyNight();`;
  better, in the node run define tickDates/applyNight counters with PAGE_FULL=false and assert they stay 0.
- **T3 F143 stale screenshot:** in `tests/shot_empty_test.py`, write an old PNG at the target path, run `shot()` with a stub adb whose screencap/pull
  yields nothing, assert it reports failure and the old file is gone (or, as a source check: in `def shot`, `os.remove(local)` occurs inside the
  `for i in range(1, SHOT_TRIES + 1):` loop before the pull).
- **T4 F126 side cards renderer:** in `tests/side_cards_test.py`, take the body of `onRenderProcessGone` in SideCards.java and assert it contains
  `removeOnGlobalLayoutListener(fitter)` (today's check matches drop() too).
- **T5 4.3.7 F1:** a lessons/CI check: `git ls-files -s` has no mode 120000 entry (no tracked symlink), and `.gitignore` matches `node_modules` without a trailing slash.
- Cheap register work (no new code): add R-rows for black video (black_video_test), add/leagues freeze (add_lag_test, add_lag.test.mjs),
  Libya (prayer_math_test), converter 0 (markets_page_test), the three layout bugs a/f/h (layout_bugs_44b4_test); remove the stale Known-bug
  lines (converter, رملي, iqama bar, dock of 3, radio/WebView reworded) and fix R-473 + the #42 Known-bug line.
- For OPEN items that could get a CI test with their fix: next-prayer flip (page.test.mjs: computed vs fetched within a minute keeps the computed),
  F137 (a Java run of Prefs' restore order: lost file + CityKeep → the full copy is restored), F142 (SetupEngine.healKept: a stubbed `pm enable`
  failure keeps the ledger line), 4.3.6 F6 (settings_key_cases.tsv: Android 8, home not in front → filter on).


## 4. The tester and the reviews


Base: `origin/work/44-beta4` = `8de65f48` (the 4.4 head). Every «In 4.4» is `git merge-base --is-ancestor <sha> 8de65f48` on a full
(unshallowed) history. While this audit ran, `work/44-old-issues` got two test-only commits on top (`a4dba69b` R-509, `8cd5a901`
R-510..R-514, `tests/regressions/old_fixes_44_test.py`). Where one of them guards an item it is said, as «guard added after head».

Sources read: `tester/` on `origin/work/tester-report` (REPORT.md steps 94 to the b654 round in full, steps 85 to 93 against their R-rows,
437rc, 437-who-disables, 44rc1 + auto, beta4-2c22 + auto, b654 auto r1/r4/r5, doctor x3, doctor-post, icons, step87/88/89, league-shots,
GAMES-REVIEW). `origin/work/tester` and `origin/work/44b4-tester-auto` hold no report that tester-report lacks (only RULES.md, STEP.md,
RELEASE-SMOKE.md, auto/README.md: procedures). Reviews: HARD-CASES-44, REVIEW-44-delta (same findings as 4.4.md F87-F132), reviews
4.3.4 to 4.4, CONTENT-REVIEW, VERIFY-2026-10.

Statuses: **FIXED+TESTED** fix in head and a test fails if it is reverted. **FIXED-NO-TEST** fix in head, no such test. **NOT-IN-4.4**
not fixed in head on purpose (later release). **OPEN** not fixed. **CAN'T-TELL** the code changed or is right, but only a TV shows whether
the symptom is gone (or the code lives in another repository). **NOT-A-BUG** by design; a wording or doc note at most.

Tester steps 1 to 93: 160+ R-rows were seeded from them (R-123 to R-267, R-288 to R-290, R-305, R-319 to R-325, R-344 to R-362, R-455,
R-471, …). They are FIXED+TESTED by the register's rule (`tests/regressions/regressions_index_test.py` passes on head: every row has an
existing guard). They are not repeated below one by one; rows below are the problems that have NO R-row, or whose R-row needed a check.

### 4.1 The tester, after step 93 (REPORT.md), and the other tester files

| Source | Saw | Cause | Fix commit | In 4.4 | Guard | Status | TV-only | Next step |
|---|---|---|---|---|---|---|---|---|
| step 100 (4.3.5) | Safe page «افتح الشاشة الأصلية» does nothing on a set-up TV | the setup had turned launcherx off | R-285 | yes | `tests/safe_stock_test.py` | FIXED+TESTED | yes | — |
| steps 96, 101, beta 1 (525), b654, 2c22, 44rc1 auto | Home jank 20-25 % on the TCL (limit 15), 4.3.x was 7.7 % | not found; weak TCL (load ~16); the round's walk counts more than a manual walk (44rc1 manual 7.9 %, p99 48 ms) | — | — | none (S-41 is a manual check) | OPEN | yes | Run S-41 with a warm-up and the manual RIGHT/LEFT walk kept apart; read the framestats of the slow frames. «الوضع الخفيف» already lowers it. |
| beta 1 (525), 570, 608 | First Home after an adb update opened Google TV | add-on followed the resolver, not our role; 608 had the catch off on TCL A11 | R-287, `ec25c7e3`, `ecc5482f` (608 fix) | yes | `tests/home_update_key_test.py`, `tests/key_apps_test.py` | FIXED+TESTED | yes | — |
| owner, beta 1 (525) | Into a settings section the focus is not on its first row | by design: `SettingsActivity.restoreFocus` goes to «the row last focused in it, else the first» (`:826`, `:1658`); `focus_key_test` pins that | — | — | `tests/focus_key_test.py` pins the current behaviour | OPEN (owner's wish vs design) | no | Owner decides. If «always the top»: when a section is entered from the side list/hub, forget `lastRow.get(screen)` (go to row 0); keep the kept row only after a picker returns. Change the `focus_key_test` line with it. |
| owner, beta 1 (525) | Lag moving between settings rows | not proven; UI-thread reads (QA-7, QA-11) and the smoother render (`942ac0f7`) are in | `942ac0f7`, `ca54c843`, `3f3fde22` | yes | `tests/settings_smooth_test.py`, `tests/ui_thread_44_test.py` | CAN'T-TELL | yes | TV check: hold ▼ 20 rows in «الصلاة والأذان», `dumpsys gfxinfo sa.urtv.screensaver` janky < 15 %. |
| owner, beta 1 (525) | «تحديث تلفزيوني» offered the same 4.4; «تحديث» failed with «اطلب من مساعد…» | a missing add-on file in the beta release | R-288 | yes | `tests/update_optional_test.py` | FIXED+TESTED | no | — |
| owner, beta 1 (525) | The update page looks unlike the settings | UpdateActivity kept its 4.2 card (last change `6c0d8416`, R-288 text only) | — | — | — | OPEN (design) | no | Owner decides; if yes, draw UpdateActivity with the settings' current style (GlassStyle rows). |
| owner, beta 1 (525) | Screensaver start showed an old frame with the old time ~0.8 s | kept snapshot | R-289, R-423 | yes | `tests/home_snapshot_test.py`, `tests/cover_wait_test.py` | FIXED+TESTED | yes | — |
| owner, beta 1 (525) | Games setup: focus not on the top part at open | the how-to and rows under the fold | `4025f3c3`, `2df8a86f` | yes | `tests/games_flow_test.py` (first row «كيف تلعبون؟»), `tests/games_fixes_test.py` #10 | FIXED+TESTED (no R-row) | no | Add an R-row naming both tests. |
| owner, beta 1 (525) | Home after the games, then «مركز التحكم» reopened the games | one task for the hub | R-290 | yes | `tests/games_open_test.py` | FIXED+TESTED | no | — |
| owner, beta 1 (525) | «المباريات القادمة» card shrinks/moves on focus; «كل التطبيقات» first row cut, last row lower | inset ring; grid not whole rows | R-435 | yes | `tests/card_focus_grid_test.py`, `tests/fb_focus.test.mjs` | FIXED+TESTED | yes | — |
| owner, beta 1 (525) | Weather card's last row (الرياح، الرطوبة، المحسوسة) cut off | card padding under a tall header | `32eeea49` (H2) | yes | `tests/audit_44_test.py` | FIXED+TESTED (no R-row) | yes | Add an R-row; TV: «كنبة» + weather card at 1080p, last row inside the card. |
| owner, beta 1 (525) | «تركيبات مقترحة»: no «الحالي», no focus, 4 of 6, busy backdrop, cropped preview | — | `7470f629` | yes | `tests/presets_test.py` | FIXED+TESTED (no R-row; owner PASS 19 Nov) | no | Add an R-row. |
| owner, beta 1 (525) / 570 | «شكل التطبيقات» icons small, squeezed, dark muddy tints | icon on a dark brand tint | `6d4b7c6d`, `896b92f7`, `eeac0ff0` | yes | `tests/apps_look_test.py`, `tests/tile_art_test.py` | FIXED+TESTED (no R-row; 574 PASS) | no | Add an R-row. |
| beta 2 (570) | «النسخ التجريبية» row: the small text at its top left overlaps the title | very likely the settings hint over the first row | `32eeea49` (hint gone on every screen) | yes | `tests/audit_44_test.py` («no hint over the first row») | CAN'T-TELL (never photographed: UI round A «NOT TESTED») | yes | TV: Settings › حول والتحديث › «تحديث تلفزيوني», shot of the first row. |
| owner, 19 Nov | «إضافة الأفرقة والدوريات» freezes, search lags | search ran per key over the whole list, list rebuilt per tick | `a460d115` | yes | `tests/add_lag_test.py`, `tests/AddLagRun.java`, `tests/add_lag.test.mjs` | FIXED+TESTED (no R-row) | yes (feel) | Add an R-row. |
| owner, 19 Nov | Screen froze on «كل التطبيقات», the remote still reached the app; a power cycle fixed it | a full-screen cover left over a working home (a fade that ends only on frames) | `0dc75f28`, `9c8567b0` | yes | `tests/frozen_screen_test.py` | FIXED+TESTED (no R-row) | yes | Add an R-row (R-322 is only the 720p/false-line part). |
| 19 Nov | Four settings back to older values after a power cycle | unsynced prefs | R-305 | yes | `tests/saver_flush_test.py` | FIXED+TESTED | yes | — |
| step 105 | «sport» look: «المباريات القادمة» drawn over the date line | widgets not under the clock column's lowest line | `32eeea49` (H1) | yes | `tests/audit_44_test.py` | FIXED+TESTED (no R-row) | yes | Add an R-row; `saver.sh preset sport` shot. |
| 574, 629 | Greeting drawn over the date and the Wi-Fi icon | date lift measured once | `835a3939`, R-324 | yes | `tests/scene_home_test.py`, `tests/config_change_test.py` | FIXED+TESTED | yes | — |
| 581 | `dock.sh lite-signals status` not a command | not written yet | `1e123f97` | yes | `tests/lite_auto_test.py` | FIXED+TESTED | no | — |
| 608 | New default «backtwice: on» | owner's later call | R-315 | yes | `tests/back_twice_test.py` | FIXED+TESTED | no | — |
| 616, 620 | «كنبة»: no centred glass clock with a card / with «بدون» | — | R-321, R-326 | yes | `tests/home_card_count_test.py`, `tests/glass_clock_rule_test.py` | FIXED+TESTED | yes | — |
| 616, 620 | Scene background black first / plain black | — | R-319 | yes | `tests/scene_blank_test.py` | FIXED+TESTED | yes | — |
| 616 | «الوضع الخفيف» switched itself on («playback slow twice this week») | one burst counted twice | R-339 (F99) | yes | `tests/lite_auto_test.py` | FIXED+TESTED | yes | — |
| 620, 629 | `scenestay 10` but the scene changes every 300 s | LOW tier: every 5 min whatever the setting (`SceneHome.java:168-169`, its log says so) | — | — | — | NOT-A-BUG | no | Optional: the «مدة المشهد» row says «كل ٥ دقائق في هذا التلفزيون» on a LOW tier. |
| 620, 629 | `start-saver.sh` said «not started» for a dream that came at 8-41 s | 6 s wait | R-325 | yes | `tests/music_stations_test.py` | FIXED+TESTED | no | — |
| 620 | 720p: only clock and weather; keys in «كل التطبيقات» gave 5 «frozen-screen» lines | no rebuild on config change; focus move not a frame | R-322 (`bed23990`) | yes | `tests/config_change_test.py` | FIXED+TESTED | yes | — |
| 624, 629, 437rc (687) | «انت على النسخة التجريبية…» on each install, focus on «أرسل ملاحظة»; seen on a release candidate | by design: once per beta build while the channel is beta (`BetaNotes.maybeAsk`); 690 on latest showed none | — | — | `tests/beta_notes_test.py` | NOT-A-BUG | no | Optional: default focus on «تمام» (a reflex OK opens the report page). |
| 629 radio | After station 8 stalled, every later station «no_answer 20 s» until `am force-stop` | not found; R-323 restarts a silent ready station, the «wedge» of later starts is not covered | R-323 | yes | `tests/stall_watch_test.py` (the stall, not the wedge) | CAN'T-TELL (699/694 rounds: 13/13, never stalled first) | yes | TV: `music.sh radio 8`, wait 90 s, then `music.sh radio 2`: playing within 20 s. If it fails: release the player and clear the stall state on every new pick (`stall.reset()` + a new Playback). |
| 629 radio | Muted false after `am force-stop sa.urtv.home` + HOME (volume 18) | not found (MuteKeep acts only on screen-on/boot; an adhan unmutes and re-mutes) | — | — | — | CAN'T-TELL | yes | TV: mute, `am force-stop sa.urtv.home`, HOME, wait 60 s, `dumpsys audio` Muted true; `logcat -s UrTVMute UrTVAdhan`. |
| GAMES-REVIEW (629), top 10 | Phone badge on every tile; «ابدأ» opens names; Domino hand as tofu; hex letters unreadable; charades shows the next word; ه like ٥; «خمّن الكلمة» 20 keys / any word; how-to lines clipped; room header cut after «اكتب»; rows under the fold | — | `2df8a86f`, `4025f3c3` (R-484), `32eeea49` (G1/G2) | yes | `tests/games_fixes_test.py` (1-10), `tests/games_flow_test.py` | FIXED+TESTED (no R-row for the review itself) | no | Add one R-row «games review build 629» naming `games_fixes_test.py`. |
| GAMES-REVIEW | «سلّموا الريموت لـ لاعب ١» (a stray «لـ » before a name) | `S.t("سلّموا الريموت لـ %s")` | — | — | — | OPEN | no | Text «سلّموا الريموت إلى %s» (`GameActivity.java:247`, `Words.java:283`, `i18n/en/saver.tsv`). Test: `games_fixes_test.py` asserts `"سلّموا الريموت لـ %s"` is gone from both files. |
| GAMES-REVIEW | «للأطفال: نعم» dashed with no reason; Latin answers (S, Ge) read aloud; score «١ / ٣» tiny | content/design | — | — | — | OPEN (low) | no | Say why on the locked chip («ما فيه أسئلة أطفال لهالفئة»); later. |
| owner (413), GAMES list | Phones filter did not filter; header line over its boxes; header as icons | — | R-484 (`4025f3c3`: no filter, one quiet tag) | yes | `tests/games_flow_test.py` | FIXED+TESTED | no | — |
| owner (413), GAMES list | «الأسرع»: the tail of ع and ر cut flat under the title | title line height too short for descenders | — | — | none (R-483 is the letter boxes) | CAN'T-TELL | yes | Shot of the games list at 1080p; if still cut, `setIncludeFontPadding(true)` on the tile title (as `2df8a86f` did for the how-to) and a source check. |
| owner (376) | Big clock: stair-step pixels on the digits | bitmap scaled | `43cf13e8` | yes | `tests/page.test.mjs` (large-clock pixel test) | FIXED+TESTED (step 101: smooth) | yes | — |
| owner (376) | A card that does not suit the background should be said / swapped | — | `faa62f93` (CardFit.TABLE) | yes | `tests/card_fit_test.py`, `tests/CardFitRun.java` | FIXED+TESTED | no | — |
| owner (413) | Settings: hint line spends the bottom band; rows too big | — | `32eeea49` (hint gone), `76a0a787` (couch v2) | yes | `tests/audit_44_test.py`, `tests/settings_couch_test.py` | FIXED+TESTED | no | — |
| step 88 / 413 | Google TV flashes ~0.8 s at each Home (window watch) | the watch brings ours after Google TV draws | R-263, R-500, R-405 (Home key catch) | yes | `tests/home_fix3_test.py`, `tests/boot_aware_test.py`, `tests/xiaomi_home_catch_test.py` | FIXED+TESTED | yes | — |
| b654 | The round: idle 45 s started the saver, cp1252, Broken pipe, games not exported, TotalTime 0, safety switch on a slow TV, `music.sh adhan state` shadowed, homelayout left classic | harness | R-346, R-333, R-360 | yes | `tests/tester_auto_test.py`, `tests/safety_slow_test.py`, `tests/music_adhan_state_test.py` | FIXED+TESTED | no | — |
| b654 | No way to the settings from HOME (row ends at Jellyfin, control centre has no settings) | — | `fff0e44c` (settings entry in the control centre and the couch row), `27314a5a` (H6) | yes | `tests/control_center_test.py`, `tests/settings_findability_test.py`, round «reach» step | FIXED+TESTED (44rc1: reach 9/9 layouts) | no | — |
| 2c22 | Radio step 13/13 FAIL: «the row «» was not found» | harness in the C locale dropped Arabic in sed | `c796bc81` (`export LC_ALL=C.UTF-8`) | yes | none | FIXED+TESTED (guard added here: R-518, `tests/regressions/old_fixes_44_test.py`) | no | Test: `tests/tester_auto_test.py` checks `export LC_ALL=C.UTF-8` in `tester/auto/round.sh` before its first `sed`. |
| 437rc, 44rc1, doctor 1008 | `install.sh all` leaves «إنقاذ تلفزيونك» at 4.3.3; the doctor then says «تطبيقاتنا» behind | nothing updates the rescue app: not `install.sh` (no `urtv-rescue.apk` in it), not the in-TV updater | — | — | — | OPEN | no | `install.sh all`: when `sa.urtv.rescue` is installed and older than the release's, `push_install urtv-rescue.apk sa.urtv.rescue` (never install it where it is absent). Test: a source check that `install.sh all` has that line behind `pm list packages sa.urtv.rescue`. |
| 437rc | The three TCL packages keep.sh turned on were off again after the first reboot | a reboot within 10 s lost the package-state write | `64afda66` (tv.py --reboot waits it out), R-380 | yes | `tests/settle_test.py`, `tests/keep_settle_test.py` | FIXED+TESTED | yes | — |
| 437rc | `saver.sh updatechannel stable` refused | word not known | `64afda66` | yes | none | FIXED+TESTED (guard added here: R-516, `tests/regressions/old_fixes_44_test.py`) | no | Test: `tests/beta_channel_test.py` checks `[ "$ch" != stable ] \|\| ch=latest` in `optimize/saver.sh` (or runs it with a stub TV). |
| 437rc | install.sh «safety switch put the stock home back» while ours was the home | 300 s switch on a slow TV | R-346 | yes | `tests/safety_slow_test.py` | FIXED+TESTED | yes | — |
| 44rc1 (rc2, rc3) | After every reboot «Override density: 640»: home broken, screensaver zoomed 2x | the TV/Android re-applies the owner's 1080p size override and doubles the density (not our code) | — | — | — | OPEN (TV/OS) | yes | Smallest: `tv.py --reboot` reads `wm density` before and after and prints a `!!` line with `wm density reset` when an override appeared. No app change. |
| 44rc1 (rc3) | League table: 5 rows, no «الكل / على أرضه / خارج أرضه», no P/W/L; OK opens the club page | the page has the full table, the toggle and the quick view (tested); it falls back to TheSportsDB's 5 lines when urtv-data has no archive table for the league | (feature `league_table`) | yes | `tests/league_table.test.mjs` | CAN'T-TELL (data, or build 700 older than the feature) | yes | Check urtv-data `sports/<league>.json` for the Saudi and English leagues; TV: league page shows 18/20 rows and the toggle. |
| 44rc1 (rc3) | «المباريات»: UP, UP, LEFT leaves a ring round the whole list | — | `dfc58e49` («the table's focus stands clear») may cover it | yes | — | CAN'T-TELL (minor) | yes | Re-walk once. |
| 44rc1 (rc3) | Phones room: OK on «نلعب بالريموت» did nothing (2 presses) | not found; the wiring is pinned | R-484 | yes | `tests/games_flow_test.py` («the room's way out») | CAN'T-TELL | yes | TV: «واحد مو معنا» › «جوالات» › room › OK on «نلعب بالريموت»: the game starts on one remote. If not, log the click and check the button is the focused view. |
| 44rc1 (rc3) | «كل التطبيقات» scrolled: «كنبة»'s side cards drawn over the grid's first column | SideCards is added to `android.R.id.content` above everything (`MainActivity.java:781`) and is not hidden while the grid is up | — | — | — | OPEN | yes | Hide the side cards while the grid is open (`sideCards.pause()` + `setVisibility(GONE)`) and show them on close; test: a source check that the grid's open path hides `sideCards`. |
| doctor 1006-1008 (other repo) | Unattended run says offline (N1/N2) when the screen is asleep at start; no `done` line; an interactive run sends by default | doctor app | — | n/a | n/a | CAN'T-TELL (not in this repo) | yes | For the doctor's repo: wake/keep the screen before N1; `send` default off. The rest (consent focus, Home prompt, tile reasons, banner, A1 other_key) were fixed in 1007/1008. |
| icons (30 Nov) | Rescue's banner is its square 96-192 px icon, upscaled in a 16:9 slot | no banner art | `e8cc9f93` | yes | none (only the launcher's banner file is checked, `home_tile_test.py:67`) | FIXED+TESTED (guard added here: R-517, `tests/regressions/old_fixes_44_test.py`) | no | Test `tests/banner_shape_test.py`: for app, launcher, rescue, extras the manifest's `android:banner` is `@drawable/banner` (not the icon) and each `drawable-*/banner.png` is 16:9 (w*9 == h*16), xhdpi at least 320x180. |
| icons | Home and screensaver banners have no 640x360 | — | `e64f550b` (owner: the home stays as it is) | yes | — | NOT-A-BUG (owner's pick; 320x180 at xhdpi is Google's size) | no | — |
| step 95 (other repo) | UrTV Player: beta switch off, «تحقق» shows no reason | Player app | — | n/a | n/a | CAN'T-TELL (not in this repo) | no | Player repo. |
| 437rc, step 89 | Accounts chooser with two «Settings»; katniss settings missing; com.tcl.ttvs busy at idle | the TV's own | — | — | — | NOT-A-BUG (not ours) | — | — |

### 4.2 The «Known bugs, not fixed yet» list in REGRESSIONS, checked again on head

| Source | Saw | Cause | Fix commit | In 4.4 | Guard | Status | TV-only | Next step |
|---|---|---|---|---|---|---|---|---|
| step 10 | Phone page keys did nothing on YouTube's profile picker | not re-checked since 3.152 | — | — | — | OPEN | yes | TV check (keys now go through the add-on); close if it works. |
| steps 39, 60-63, 86, 91 | The USB question never shows on the first «جهّز كل شي» (adbd «Invalid base64 key») | not found: the key file is written atomically with fsync (`AdbKeys.writeFile`), the blob is NO_WRAP + name + NUL (`AdbClient.publicKeyBlob`) | — | — | — | OPEN | yes | Log the blob's length and the first AUTH answer; if adbd gives no prompt 20 s after RSAPUBLICKEY, open a new connection once and send the key again. |
| steps 28, 28b | Stocks card padding 36 px, not 24 | not measured again | — | — | — | CAN'T-TELL | yes | S-44 at 1080p. |
| step 28 | ▲/▼ from «صرف العملات» left the currency view | focus links | (in head) | yes | `old_fixes_44_test.py` (guard added after head, R-510) | FIXED+TESTED (after head) | no | Delete the known-bugs line. |
| step 27 | Converter «٠٫٠٠٠٠٠٠» for 0, no separators | — | `ddd91df1` | yes | `tests/MarketsRun.java` (fxNumber 0 → «0», typedAmount separators), `tests/markets_page_test.py` | FIXED+TESTED | no | Line is stale: delete it, add an R-row. |
| step 34 | Next-prayer minute flips by one on a cold start | the page draws the computed times, then the API's (`template.html:1869`) | — | — | — | OPEN | no | Replace the computed time with the API's only when they differ by more than 1 minute (keep the shown minute otherwise); page test with a 1-minute difference. |
| steps 34, 35 | «أسعار متأخرة» with 5-minute-old data | `MarketData.liveFresh` = 150 s; Tadawul is delayed at its source | — | — | `tests/fix179_test.py` (the wording) | CAN'T-TELL (wording) | yes | S-44. |
| step 35 | English: «Started 4:25…» cut; 3-button stock card uneven | not re-checked | — | — | — | CAN'T-TELL | yes | S-44 in English. |
| step 37 | «رملي»: reciter letter index nearly invisible; reminder card over the clock | `a6337e02` moved the reminder card | `a6337e02` (part) | yes | — | CAN'T-TELL | yes | S-44 in «رملي». |
| steps 38, 41 | Matches card shows last evening's game after midnight | R-320 «لليوم فقط» exists but is off by default | R-320 | yes | `tests/matches_today_test.py` (the option) | OPEN (default) | yes | Drop a finished game from the card 6 h after its end with the option off; page test with a game ended at 22:00 seen at 05:00. |
| step 39 | Setup «Done» did nothing; TV unmuted ~20 s after a restart | not re-checked | R-175, R-176 (mute) | yes | `tests/mute_keep_test.py` | CAN'T-TELL | yes | S-43. |
| step 46 | Control centre: last row's title cut, «تخصيص» scrolled, Back closes all | panel redesigned | — | — | — | CAN'T-TELL | yes | S-42. |
| steps 71, 73, 76 | Home tray jank back to 9-19 % | — | — | — | — | OPEN | yes | Same row as the jank row in section 1 (S-41). |
| step 71 | League chooser tick boxes drawn empty | #64 fix | R-350 | yes | `tests/league_groups_test.py` | FIXED+TESTED | yes | S-45. |
| step 71 | UrTV Player tile gone from suggested apps; Open Shelf card past the safe area | — | — | — | `tests/suggested_apps_test.py` | CAN'T-TELL (doctor-post on rc3: the Player tile IS listed) | yes | Look at «تطبيقات مقترحة» once at 1080p; drop the Player half of the line. |
| step 71 | Radio stopped silently when System WebView updated | home process killed | R-357 | yes | `tests/resume_offer_test.py` | FIXED+TESTED | yes | S-46. |
| step 71 | Iqama bar drawn over the apps page's first row | not re-checked | — | — | — | OPEN | yes | Leave a top inset for the bar when the apps page is in front (or hide the bar there). |
| step 73 | Matches page source line runs into the big title | R-021 | R-021 | yes | R-021's guard | CAN'T-TELL | yes | Re-check; a regression of R-021 if seen. |
| step 76 | Dock of 3 apps leaves a wide empty bar | not re-checked (apps row centred by default since `7a7b1859`) | — | — | — | CAN'T-TELL | yes | 3 favourites, shot of the bar. |
| steps 88, 92 | Setup says the Home step failed while Home works | judged before the add-on bound | R-358 | yes | `tests/bound_wait_test.py` | FIXED+TESTED | yes | — |
| step 92 | A reinstall loses the setup record: «تراجع» and rescue leave 18 apps off | record in the home's data | R-359 (rescue copy) | yes | `tests/ledger_keep_test.py` | OPEN (part: «تراجع» inside the home still reads only its own record) | yes | «تراجع» asks the rescue app for its copy when the home's ledger is empty (the same provider the rescue answers); test with an empty home ledger. |
| step 93 | Rescue leaves our screensaver when nothing recorded the TV's own | owner's call | R-471 | yes | `tests/rescue_test.py` | FIXED+TESTED | no | — |
| GitHub #42 | Screensaver flashes and closes on a TCL 65C7K | needs «over other apps», lost at reboot without the declaration | R-473 then R-384 (declaration removed, `OverlayNeed.ENABLED = false`) | n/a | `tests/overlay_need_test.py` pins it OFF | NOT-IN-4.4 (4.5) | yes | Doc: R-473's row and the known-bugs line still say «declared, asked only when needed»: rewrite both («dormant in 4.4, 4.5 after a Play Protect scan»). |
| GitHub #56 | «أكمل المشاهدة» never appears on Xiaomi | Xiaomi's provider empty (not known why) | R-354 (says «ما يشارك» and logs counts) | yes | `tests/tv_rows_test.py` | OPEN (cause), diagnostic FIXED+TESTED | yes | Wait for a report with the `UrTVRows` line. |

### 4.3 HARD-CASES-44 (7 cases)

| Source | Saw | Cause | Fix commit | In 4.4 | Guard | Status | TV-only | Next step |
|---|---|---|---|---|---|---|---|---|
| HC 1 | UI froze after a day of Quran playback | not proven | R-454 | yes | `tests/soak_test.py` | FIXED+TESTED (cause unproven) | yes | 24 h playback soak on a TV. |
| HC 2 | Lag and hangs switching apps | not proven | R-455 (`95da54c9`) | yes | `tests/app_switch_test.py`, `tests/back_twice_test.py` | FIXED+TESTED | yes | `tester/perf/switch.sh` medians (44rc1: leave 137 ms, back 74 ms). |
| HC 3 | USB drive not seen after setup until reboot | — | R-456 | yes | `tests/usb_lists_test.py` | FIXED+TESTED | yes | — |
| HC 4 | Assistant and accounts page errors after setup | — | R-450 | yes | `tests/accounts_keep_test.py` | FIXED+TESTED | yes | S-58. |
| HC 5 | Focus jumps, another app opens | — | R-451 | yes | `tests/home_focus_keep_test.py` | FIXED+TESTED | yes | S-59. |
| HC 6 | Screensaver ANR; a reinstall reset its settings | — | R-452, R-453 | yes | `tests/dream_hold_test.py`, `tests/settings_copy_test.py` | FIXED+TESTED | yes | S-60, S-61. |
| HC 7 | Row 765: remote freezes after install (TCL Android 8) | NOT proven | R-362 | yes | `tests/setup_engine_test.py`, `tests/keep_restore_test.py`, `tests/input_guard_test.py` | FIXED+TESTED (cause unproven) | yes | S-50. |

### 4.4 Reviews

#### 4.4a Fixed findings

| Source | Saw | Cause | Fix commit | In 4.4 | Guard | Status | TV-only | Next step |
|---|---|---|---|---|---|---|---|---|
| 4.3.4 F1, F2 | Hidden apps after a cancelled PIN; Menu in an edit mode opened Sources | — | R-257, R-258 | yes | `tests/qa_434_test.py` | FIXED+TESTED | no | — |
| 4.3.5 F1-F5, F7-F9, F13 | Safe page, crash-loop counting, UI-thread fsync, ES2017 | — | R-275..R-277, `old_fixes_44_test` (F13, after head) | yes | `tests/crash_loop_test.py`, `tests/webview_guard_test.py`, … | FIXED+TESTED | no | — |
| 4.3.5 F10, F11 | Hidden gate: the seconds clock and match paging kept working; the return refreshed only clock and cards | — | `ccae3942` | yes | none (`black_video_test.py` checks only the setInterval gate) | FIXED+TESTED (guard added here: R-515, `tests/regressions/old_fixes_44_test.py`) | no | Extend `tests/black_video_test.py`: `if(document.hidden) PAGE_SKIPPED = true; else tickClock()` in onSecond, `else renderMatches(true)` in turn, and the catch-up calls tickPrayer (`template.html:6239`, `:1224`). |
| 4.3.6 F1-F4, F7, F8, F10 | Host setup without `cmd`, factory step, Settings-app check, homeKeyLost on A9/10 | — | commits named in the review | yes | `tests/settings_key_test.py`, `tests/setup_*` | FIXED+TESTED | no | — |
| 4.3.7 F1 | node_modules symlink tracked | — | `5632e750` | yes | `old_fixes_44_test.py` (after head, R-514) | FIXED+TESTED (after head) | no | — |
| 4.3.7 F2, F3 | Heal reaches a TV only via setup; doctor bar «once» not true | — | `5632e750` (CHANGELOG words), R-382 | yes | `tests/doctor_offer_test.py` (F3) | FIXED+TESTED (F3); F2 doc only | no | — |
| 4.4 F1-F21, F47-F62, F66, F69, F80-F83, F85, F87-F102, F120-F124, F126-F134, F139, F145-F149 (79 findings) | see 4.4.md | — | each names its commit; all are ancestors of head | yes | each commit adds or changes a test (`control_center_test`, `crash_loop_test`, `saver_review44_test`, `tafsir_timer_test`, R-334..R-347, R-361, R-383, R-384, R-505..R-508, …); «tests pinned» for F49-F62, F69, F80-F85 | FIXED+TESTED | no | F21, F50-F62, F69, F80-F85 name no test file in the review text: when the next review runs, write the test file next to «tests pinned». |

#### 4.4b Open findings (4.4.md as updated at rc2; checked in head where cheap)

| Source | Saw | Cause | Fix commit | In 4.4 | Guard | Status | TV-only | Next step (the review's smallest fix) |
|---|---|---|---|---|---|---|---|---|
| 4.4 F41 | Object.fromEntries on old WebViews | — | R-381 (polyfill `template.html:1209`) | yes | `tests/check.py` | FIXED+TESTED (review still says open) | no | Mark fixed in 4.4.md. |
| 4.4 F43 | «٢ يوم» | — | dual noun table (`template.html:1892`) | yes | — | FIXED-NO-TEST (review still says open) | no | Page test: a count of 2 reads «يومين». |
| 4.4 F33 | Domino with phones asks for team names first | — | `2df8a86f` (names only via «الأسماء») | yes | `tests/games_fixes_test.py` #2 | FIXED+TESTED (moot) | no | Mark fixed. |
| 4.4 F22 | A11yHeal first check never sees «stuck» | — | — | — | — | OPEN (low) | yes | Extras.askNow() on a worker, then decide. |
| 4.4 F23 | ≤2 cores = LOW tier | — | — | — | — | OPEN (low) | no | Count cores from /sys…/possible. |
| 4.4 F24 | SetupHook.homeUp IPC in onResume | — | — | — | — | OPEN (low) | no | Run in AfterFrame.run. |
| 4.4 F25 | Power cut mid-setup resumes it a day later | — | — | — | — | OPEN (low) | yes | Auto-resume only within ~15 min. |
| 4.4 F26 | USB-debugging wait spins to the timeout when the socket closes | — | — | — | — | OPEN (low) | yes | Stop on a closed socket. |
| 4.4 F27 | Downloader code unchecked | — | — | — | — | OPEN (owner) | no | Owner confirms before release. |
| 4.4 F28, F29 | Home catch eats the key if ours cannot start; 2-3 brings | — | — | — | — | OPEN (low, unsure) | yes | Pass GLOBAL_ACTION_HOME after 1 s; burst dedupe on the non-fight path. |
| 4.4 F30, F31 | Duas' next time and station JSON on the main thread | — | — | — | — | OPEN (low) | yes | Executor / cache for a minute. |
| 4.4 F32, F35 | Pack index every quiz open; «حزم المحتوى» becomes the last game | — | — | — | — | OPEN (low) | no | Once a day; skip setLast for "packs". |
| 4.4 F34 | English name keyboard keys the filter removes | — | — | — | — | OPEN (low) | no | Remove the four keys. |
| 4.4 F36 | `saver.sh preset <unknown>` says saved | — | — | — | — | OPEN (low) | no | Validate the name in SaverReceiver. |
| 4.4 F37 | Search-list name passes the tz check | — | — | — | — | OPEN (low) | no | Count only built-in matches. |
| 4.4 F38, F39 | Look note raw Arabic; remote rows ask the system per render | — | — | — | — | OPEN (low) | no | S.t keys; compute once per render. |
| 4.4 F40, F42, F45, F46 | sports.js CSS on WebView 66; tabular Hijri in TV zone; no retry offline; «نظيفة» check on UI thread | — | — | — | — | OPEN (low) | some | As in 4.4.md. |
| 4.4 F44 | tv.html budget 9 KB left | — | — | — | — | OPEN (owner) | no | BACKLOG before 4.5. |
| 4.4 F53, F63-F65, F67, F84, F86 | Add-on overlay as a window change; hub acts while stopped; GlassSource drop; hidden gate catch-up; key after adhan; saver row cannot say permission; HomePage.copy lock | — | — | — | — | OPEN (low) | some | As in 4.4.md (one line each there). |
| 4.4 F68 | Sealed group-B games openable with a GPU | — | — | — | — | OPEN (medium, accepted rule) | no | Keep nothing private in the file; optionally CODE_LEN ≥ 10. |
| 4.4 F70-F75 | Release file integrity; Menu flicker; engine games no «!»; heavy pack loading; PBKDF2 on weak TV; lobby OK silent | — | — | — | — | OPEN (low) | some | As in 4.4.md. F75: toast «يلزم %s لاعبين على الأقل». |
| 4.4 F76 | Newer page copy without quotes.json: the day's verse differs | — | — | — | — | OPEN (medium) | no | Provider also gives quotes.json (or the copy takes it). |
| 4.4 F77-F79 | Sync XHR on http; no quotes test; table rank = index | — | — | — | — | OPEN (low) | no | As in 4.4.md. |
| 4.4 F103-F119 | Idle radio restart unlimited; offline preview muezzin; «لا فلاشة»; add-on swallows Home; ARM only; paired-route leftovers; home stays shrunk; safe page may enable a maker-disabled home; sceneBlank never reset; alignment on «زجاجي» 2-3 rows; stale prayer rows; tvOS layout alone; «رجّع الشكل السابق»; settings_432 list; auto-round prune; honours from next; honours fallback | — | — | — | — | OPEN (low) | some | The one-line fixes in 4.4.md; F111 (`sceneBlank = false` when the layer is made again) and F113 (`prayersAsked = false` in onResume) are one line each. |
| 4.4 F125 | Stale ledger copy never cleared | — | — | — | — | OPEN (low) | no | Push a «cleared» marker after an undo. |
| 4.4 F135, F136 | Wizard TVs: reapply gives Home back over the wizard; setup says «Home opens UrTV» when the catch cannot act | — | — | — | — | OPEN (medium) | yes | RoleBootRule NONE for WRAITH once WizardHome.FILE exists; add-on answers whether the catch can act. |
| 4.4 F137, F138 | Kept city blocks the settings copy; one failed restore loses the copy | — | — | — | — | OPEN (medium) | no | Decide fresh/empty before applying the kept city; keep PENDING on an exception. |
| 4.4 F140 | IdleKeep puts our delay back over the person's «never» at every boot | — | — | — | — | OPEN (medium) | yes | Clear the kept minutes when «never» is seen while the app runs. |
| 4.4 F141 | CpuClass.weak changes a default for updating TVs | — | — | — | — | OPEN (medium, owner) | no | Owner's word and a release note. |
| 4.4 F142 | Ledger lines dropped without checking the enable took | — | — | — | — | OPEN (medium) | yes | Re-read `pm list packages -d` and drop only what is on. |
| 4.4 F143 | Optimize tools: stale screenshot, an extra holds setup 50 min, wake key to an unknown device | — | stale screenshot part: guard after head (R-513) | part | `old_fixes_44_test.py` (after head) | OPEN (part) | no | No retry after a silent timeout; identity before the wake. |
| 4.4 F144, F150 | Batch-1 and final-gate lows (13 items) | — | — | — | — | OPEN (low) | some | As listed in 4.4.md (e.g. `cardstyle:` printed twice, CallAloud verses.json on the UI thread, «ابدأ» asked twice in one-remote games). |
| 4.3.5 F6 | No WebView: the card disappears without a word | — | — | — | — | OPEN (low) | yes | A line where the card was. |
| 4.3.5 F12 | review_gate passes a misspelt heading | — | — | — | — | OPEN (low) | no | Fail when `### F` count ≠ parsed count. |
| 4.3.6 F5, F9 | Keep names flagged until the next run; api26 test ignores named constants | — | — | — | — | OPEN (low) | no | As in 4.3.6.md. |
| 4.3.6 F6 | Below Android 9 the Settings key outside our home is gone on every TV | `SettingsKey.java:119` blanket SDK gate | — | — | — | OPEN (medium, owner) | yes | Gate only the in-home case below 28, or owner accepts it with a docs/TVS.md line. |
| 4.3.7 F4 | Doctor bar: two package lookups and a prefs read at every resume while the flag is off | eager arguments (`MainActivity.java:2992-2994`) | — | — | — | OPEN (low) | no | Evaluate `isInstalled` only when `doctorOn` is on. |
| 4.3.7 F5-F8 | Release branch lacks the gate; unsigned code text; connectivity wildcard drops 47 lines; guard reversed on an unproven cause | — | — | — | — | OPEN (low, owner calls) | no | As in 4.3.7.md. |

#### 4.4c VERIFY-2026-10 and CONTENT-REVIEW

| Source | Saw | Cause | Fix commit | In 4.4 | Guard | Status | TV-only | Next step |
|---|---|---|---|---|---|---|---|---|
| VERIFY headline | Oman 5 min early vs the ministry | method | Oman method 100 (section 6) | yes | `tests/prayer_*` (method table) | FIXED+TESTED | no | — |
| VERIFY 5.1 | dock.sh/saver.sh say done on no answer | `send` accepted an empty answer | (in head) | yes | `tests/dock_names_test.py`, `tests/photos_sh_test.py` | FIXED+TESTED | no | — |
| VERIFY 5.4 | Prayer API answer without a date used | — | `checkedTimings` (`template.html:1711`) | yes | `tests/page.test.mjs:3500` | FIXED+TESTED | no | — |
| VERIFY 5.5 | hijriMonth 0 on an exception = «not Ramadan» | — | page: tabular fallback (`template.html:2165`); launcher still `return 0` (`PrayerTimes.java:306`) | part | — | OPEN (launcher part) | no | Launcher: fall back to the tabular month (as the page does); a Java run test with ICU throwing. |
| VERIFY 5.6 | Late adhan alarm plays at the wrong time | — | `AdhanLate.skipReason` | yes | `tests/adhan_late_test.py`, `tests/AdhanLateRun.java` | FIXED+TESTED | no | — |
| VERIFY 5.7, 5.8 | Unstamped page kept; captive page kept as adhan | — | page refused when older/unstamped (`Updater.java:155-157`); adhan size/expected length | yes / part | — | FIXED-NO-TEST (5.7), OPEN low (5.8 content type) | no | 5.7: a PageStampRun case «no stamp is older». |
| VERIFY 5.2, 5.3 | Missing PIN record = no PIN; lockout on the wall clock, unparseable = no lock | `PinStore.state()` returns {0,0} | — | — | — | OPEN (medium, PIN: owner's look) | no | Unparseable → longest wait; store against elapsedRealtime + boot count. |
| VERIFY 5.9-5.12 | Corrupt lat/lon → Riyadh; computePrayers catch; tasks parse; extras no hash | — | — | — | — | OPEN (low) | no | As in VERIFY. |
| CONTENT-REVIEW | (an inventory of 1001 verses/hadith for a scholar) | — | — | — | — | no problem listed | no | Owner's reviewer reads it. |

#### TV checklist candidates (the checklist itself: tester/OLD-ISSUES-TV.md)

Each step on the owner's TCL G08 unless said; TV muted; `saver.sh show` saved first and compared after. «S-n» = the line in
`tester/RELEASE-SMOKE.md` that already holds it.

1. **Home jank (S-41).** `tester/auto/round.sh --only health` after a 2-minute warm-up, then 20 s of RIGHT/LEFT on the apps row with
   `dumpsys gfxinfo sa.urtv.home reset` before. Pass: janky < 15 % and p99 < 120 ms in both; send `raw/gfxinfo.txt` if not.
2. **Settings section focus and lag.** Settings › «الصلاة والأذان»: Back, open it again. Note which row has the focus (owner wants the
   first). Hold ▼ for 20 rows. Pass: the focus moves every press, `dumpsys gfxinfo sa.urtv.screensaver` janky < 15 %.
3. **«النسخ التجريبية» row.** Settings › «حول والتحديث» › «تحديث تلفزيوني». Pass: nothing drawn over the first row's title (shot).
4. **Weather card rows («كنبة», 1080p).** `saver.sh home-card weather` (or the couch strip with weather). Pass: الرياح، الرطوبة،
   المحسوسة inside the card.
5. **«sport» look.** `saver.sh preset sport`, HOME, shot. Pass: «المباريات القادمة» under the date, no overlap. Put the preset back.
6. **Frozen «كل التطبيقات».** DOWN from the apps row, then 30 keys inside the grid. Pass: every key moves the focus, `logcat -d -s
   UrTVHome | grep -c frozen-screen` is at most 1.
7. **Side cards over the grid (new, OPEN).** «كنبة» with side cards on, open «كل التطبيقات», scroll down 3 rows. Pass: no side card
   drawn over the first column (FAIL today on rc3).
8. **Radio wedge.** `music.sh radio 8`, wait 90 s, `music.sh status`; then `music.sh radio 2`. Pass: station 2 `playing=1` with the
   position moving within 20 s, no `no_answer`.
9. **Mute after a home restart.** Mute; `am force-stop sa.urtv.home`; HOME; wait 60 s. Pass: `dumpsys audio | grep -i muted` true;
   `logcat -d -s UrTVMute UrTVAdhan` says nothing unmuted it.
10. **Rescue update.** `pm dump sa.urtv.rescue | grep versionCode` after `install.sh all`. Pass (after the fix): equals the release's.
    Today: stays 460.
11. **Density after a reboot.** `wm size; wm density`; `tv.py --reboot`; wait 4 min; `wm density`. Pass: no new «Override density».
    Today: 640 comes back.
12. **League table.** Matches › a followed league › «الترتيب والنتائج» for the Saudi and the English leagues. Pass: 18/20 rows, the
    «الكل / على أرضه / خارج أرضه» row, P W D L columns, OK on a row opens the quick view (▲ ▼ steps).
13. **«نلعب بالريموت».** Games › «واحد مو معنا» › «كيف تلعبون؟» = «جوالات» › room › OK on «نلعب بالريموت». Pass: the game starts on
    one remote. Put the row back to «ريموت واحد».
14. **«الأسرع» title.** Games list shot at 1080p, zoom 4x on «الأسرع». Pass: ع and ر tails whole.
15. **USB question on a fresh «جهّز كل شي» (S-40).** After `reset.sh`, install and «جهّز كل شي». Pass: «Allow USB debugging?» shows;
    capture `logcat -d | grep -i adbd` if not (the «Invalid base64 key» line).
16. **Known-bugs visuals (S-44).** At 1080p, Arabic then English: stocks card padding 24 px (measure the shot), converter ▲/▼ stays,
    «Started …» not cut, the 3 stock buttons even, «رملي» letter index readable, reminder not over the clock, «أسعار متأخرة» wording.
17. **Control centre (S-42)** and **Setup Done / mute after restart (S-43)**, **league ticks (S-45)**, **cut-off offer (S-46)**,
    **«ما يشارك» (S-48)**, **rescue copy (S-49)**, **Android 8 remote (S-50)**, **accounts (S-58)**, **focus keep (S-59)**, **screensaver
    start with the home stopped (S-60)**, **screensaver settings after reinstall (S-61)**: as written there.
18. **Matches card after midnight.** Follow a team with an evening game; look at the home card at 05:00 with «لليوم فقط» off. Pass
    (after the fix): no finished game of yesterday.
19. **Iqama bar over the apps page.** During the iqama countdown open the apps page. Pass: the bar does not cover the first row.
20. **Dock of 3.** `dock.sh` favourites = 3 apps, HOME, shot. Pass: the bar is sized to its apps (no wide empty bar).
21. **Suggested apps.** Settings › «تطبيقات مقترحة». Pass: UrTV Player listed; the Open Shelf card inside the 5 % margin.
22. **Phone keys on YouTube's profile picker (step 10).** Open YouTube to its profile picker, use the phone page's arrows and OK. Pass:
    the picker moves and opens a profile.
23. **Update page look (owner).** Open «تحديث تلفزيوني» right after the settings; owner says if the change of style is still jarring.

