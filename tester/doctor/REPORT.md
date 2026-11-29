# Doctor beta 1.0.0.1006 — first real-TV run (29 Nov), TV muted

APK sha256 verified (cdc814c8…af497, 232,953 bytes); `pm install -r` OK; versionCode 1006, package sa.urtv.doctor. TV: build 690 home. Uninstalled at the end. Idle timeout temporarily raised to 10 min for the walk, restored to 45000.

| # | Item | Result | Notes |
|---|------|--------|-------|
| 1 | Unattended run (`--ez auto true --ez send false`) | **PARTIAL / BUG** | Checks ran in ~16 s (18:42:01→18:42:18). The log I captured (raw/auto-unattended.txt) ended with **N1 FAIL offline** and **N2 FAIL no_internet** and no result lines, while the TV was online (ping 0 % loss, 7 VALIDATED networks). My polling for «finished» never matched (no done/result line within 3 min), then the TV was asleep (Asleep, black screenshot): the app does not keep the screen on, or the run stalled at N2. In the later interactive run the same checks gave **N1 PASS strong, N2 PASS ok, N3 PASS ok**, so the unattended offline verdict looks like a timing bug (network checked right at start / after wake). |
| 2 | Screens by remote | PASS with notes | Start: thanks line + «ابدأ الفحص» (default focus), «فحص سريع، نص دقيقة», «الخصوصية» (shots/01). Checks: progress lines «نشوف الإنترنت والساعة…», «نشوف إذاعة القرآن…» (shots/02). Key test (shots/02,04,05): each key has a 10 s timer; BACK registered (وصل). Keys I did not press in time show «ما وصل» in red (expected). **«الرئيسية» showed «ما وصل» although HOME was pressed** (system consumes HOME: the app can never see it; the test asks it anyway and says «ثم ارجع لهذا التطبيق»). App/colour/settings/mic keys not testable by adb (a Netflix key would launch Netflix): left to time out. Results page (shots/06): «فيه ٤ أشياء تبيلها انتباه»: زر الرئيسية، الريموت، السرعة، تطبيقاتنا; «٧ أشياء تمام»; buttons «تم», «افحص مرة ثانية». Consent (shots/07): «نرسل تقرير الفحص؟» …«ما يروح أبد اسم الواي فاي أو حساباتك أو موقعك…»; buttons «إرسال» (**default focus**) and «لا ترسل». I moved to «لا ترسل» (focus verified, shots/08) and pressed it → back to our home (shots/09). **Nothing was sent**: the supervisor allowed one report, but sending is an outbound data transfer from the owner's TV; waiting for the owner's own OK. |
| 3 | Findings vs what is known of this TV | see list | HOME holder ours: H1 PASS «ours» ✔. Screensaver H5/H6 PASS ✔. Disabled packages: H3 wizard_quiet, H4 stock_off ✔. Network (interactive): N1–N3 PASS ✔ (wrong in the unattended run, row 1). S2 WARN weak_cpu ✔ plausible (load average ~16 on this MID TV). **A1 FAIL other_key:sa.urtv.home** = my test artefact (I could not press the app key). **K1 FAIL missing:up** = I did not press UP in time (artefact). H7 WARN home_missing + H8/S6/C1 SKIP needs_home_provider: expected on 4.3.7 (provider flag file not published); but «زر الرئيسية» is listed as a problem on the results page for a TV whose Home works: wording/verdict is misleading. |
| 3b | Wording | notes | Dialect Arabic, no AI mention, no technical words. Over 8 words in one line: the consent text «ما يروح أبد اسم الواي فاي أو حساباتك أو موقعك أو أي شي تكتبه؛ ويقرأه برنامج عند شركة نتعامل معها…» (one long line). The result tiles show only the topic name («السرعة», «تطبيقاتنا»), no hint what is wrong. |
| 4 | Icon / banner in the TV's app list | NOT DONE | Not shot (no time with the key test). APK check: only square PNG launcher icons 48/72/96/144/192 px; **no raster 320×180 banner** (a banner may be a vector XML in obfuscated resource names: unverified). `resolve-activity -c LEANBACK_LAUNCHER` resolves sa.urtv.doctor/.MainActivity. |
| 5 | meminfo / crash | PASS | TOTAL PSS 40 MB (idle after run) → 45 MB during checks/keys; RSS ~185–189 MB. `logcat -b crash`: nothing from the doctor (only the boot init SIGABRT). |
| 6 | Uninstall | PASS | `pm uninstall` Success; `pm list packages` has no doctor. |

Bugs for the doctor app: (1) unattended run: N1/N2 «offline» while online, no result/done line, screen goes to sleep; (2) consent screen default focus is «إرسال»; (3) results page lists «زر الرئيسية» as a problem because HOME can't be received by an app; (4) results tiles don't say why; (5) possibly missing 320×180 banner.

Waiting for the owner: do you want me to run once more and press «إرسال» (one report)?

## Run 2 — with sending (owner approved in chat, 29 Nov ~19:40)

Reinstalled the same APK (sha cdc814c8…, 1006), full run, one send. TV muted. Uninstalled again at the end; idle restored to 45000.

- Checks + key test took ~84 s (I pressed no keys; the key test timed out on every key).
- Results page (shots/send-results.png): «فيه ٣ أشياء تبيلها انتباه»: زر الرئيسية، السرعة، تطبيقاتنا; «٨ أشياء تمام». N1/N2/N3 PASS (strong/ok/ok): network verdicts right in the interactive path again.
- Consent: default focus «إرسال» (shot checked), pressed once.
- Sending (shots/send-sending-and-result-card.png): «نرسل التقرير…» → **«وصلنا تقريرك، شكرًا — إذا كلمتنا، قل لنا رقم التقرير: D-RS5C-ENKJ»** and a «تم» button. Log: `sent true {"analyse":false,"code":"D-RS5C-ENKJ","fixes":{},"ok":true,"tips":["update"]}` (raw/run2-results.txt). So the server answered ok, **no «الحل لتلفزيونك» card** (analyse:false, fixes empty), one tip: «update».
- Note: the app logs its own local report code (D-CBB7-HTPT) when the results page opens, and the real server code (D-RS5C-ENKJ) on send: two codes in the log, only the second one is shown to the user.
- **A1 FAIL other_key:sa.urtv.home** appeared in BOTH runs although I pressed no app key: so it is not an artefact of my testing; it reflects this TV's setup (our home owns the app keys / keyapps). Verdict «تطبيقاتنا» may be a false alarm; the supervisor should decide if «our home handles the app key» is a problem.
- PSS 39 MB, no crash, `pm list packages` has no doctor.
