#!/usr/bin/env bash
# Every check in one go: static checks, then the screen in a real browser. See tests/check.py and page.test.mjs.
#   pip install fonttools==4.68.0 brotli==1.2.1 pillow==13.0.0 cryptography==50.0.2 numpy==2.5.5 scipy==1.18.1 opencv-python-headless==4.14.0.94 -r .github/tools/cities-world/requirements.txt && npm install --no-save playwright@1.56.1 acorn@8.14.0 && npx playwright install chromium
set -euo pipefail
cd "$(dirname "$0")/.."
# «regressions»: the release gate's group alone (docs/dev/REGRESSIONS.md, docs/dev/RELEASE.md): bash tests/run.sh regressions
if [ "${1:-}" = "regressions" ]; then shift; exec python3 tests/regressions/run.py "$@"; fi
python3 tests/check.py
python3 tests/arabic_spacing_test.py   # Arabic letters stay joined: no letter-spacing on anything that can hold Arabic
python3 tests/tilawah_test.py
python3 tests/no_banned_names_test.py   # the owner: no Palestine and no Israel in any game or quiz
python3 tests/hadith_number_test.py   # Sahih Muslim: the standard number, never the dataset index
python3 tests/prayer_math_test.py
node tests/adhan_port_test.mjs   # the port the crosscheck leans on
python3 tests/prayer_crosscheck_test.py
python3 tests/prayer_crosscheck_world_test.py
python3 tests/prayer_cache_zone_test.py   # 4.4 beta 4: the kept prayer times are the zone's
python3 tests/hijri_crosscheck_test.py
python3 tests/prayer_method_test.py
python3 tests/asr_hanafi_test.py
python3 tests/place_choice_test.py
python3 tests/prayer_adj_test.py
python3 tests/hijri_offset_test.py
python3 tests/saver_hijri_test.py
python3 tests/clock_skew_test.py   # 4.4 beta 4: the TV clock against the network's
python3 tests/photo_log_test.py   # 4.4 beta 4: photo load errors in the log, a bundled photo stands in
python3 tests/upload_test.py
python3 tests/photo_twin_test.py   # 4.4 beta 4: the same photo is kept once
python3 tests/install_extras_test.py
python3 tests/extras_install_test.py   # R-562 report 837: «ثبّت الإضافة» finds the add-on in apk-latest, apk-beta or apk-next; the installer's refusal in words
python3 tests/share_test.py
python3 tests/install_versions_test.py
python3 tests/install_together_test.py
python3 tests/install_retry_test.py
python3 tests/install_stream_test.py   # 4.3.3: the APK streamed to `cmd package install -S`, else the file as before
python3 tests/rescue_test.py   # 4.4 «إنقاذ تلفزيونك» and the other ways back with no computer
python3 tests/homedoctor_test.py   # 4.4 the Home doctor (optimize/homedoctor.py): parsing, verdicts, a fake Google TV run
python3 tests/home_fix2_test.py   # 4.4 steps 87-88: the watch counts one bring per press, wanted, the dialog, the language, R3 off
python3 tests/home_fix3_test.py   # 4.4 step 88 (build 386): R2g, never skip the home step, TCL appops, the result page, «تراجع»
python3 tests/compact_test.py   # 4.4 compact: every size of the setup, update, install, rescue and add-on screens
python3 tests/layout_grid_test.py   # docs/design/LAYOUT.md: one grid for the home, the gap above the dock, the dock's focus inside its tray, the settings' fade
python3 tests/home_fix_test.py   # 4.4 step 86 B: the switch survives, the Home watch, one ADB key, «إلغاء» on the prompt, the small setup window
python3 tests/home_update_key_test.py   # 4.4 beta 2: the first Home after an update of the home opens ours (the add-on's catch judged again)
python3 tests/pair_commands_test.py   # 4.4 beta 3: the paired route only for our home with our certificate, and only the setup's own commands (by shape)
python3 tests/pair_test.py   # 4.4 beta 3: wireless debugging in the add-on only (pinned libraries), the home through its provider, 5555 first, fails closed
python3 tests/extras_test.py   # 4.3.3 «إضافات تلفزيونك»: the add-on with the accessibility service, the home without one
python3 tests/addon_net_test.py   # R-730: a frozen add-on ends itself (the remote was slow at every key); R-731: the Settings key and the app buttons without our home
python3 tests/stock_kept_test.py   # 4.3.3: the computer's home switch keeps the stock home and the wizard on; the factory provider
python3 tests/cast_test.py   # «البث من الجوال»: a Chromecast keeps its setup wizard (the cast credentials); dock.sh cast on|off|status
python3 tests/step52_test.py   # the tester's step 52 findings in the source: the saver's first frame, the debug switches, the top row's layout, the dark patch, the clean row
python3 tests/party_games_test.py   # «واحد مو معنا» and «بدون كلام / وصّف»: the rules on a plain JVM, the bundled word files
python3 tests/back_layer_test.py   # R-775: the home's backdrop as one ready picture, on a TV of the MID tier only while the home is in front
python3 tests/ram_tier_test.py   # the three memory tiers (LOW under 2000 MB, MID under 2600, NORMAL), one rule per app, the test switch
python3 tests/night_pics_test.py   # 4.4 «صور ليلية»: the rule, the photos' light, the wiring
python3 tests/lite_offer_test.py   # 4.4: «الوضع الخفيف» never on by itself: one small message on the home offers it, twice at most, never after an answer
python3 tests/lite_auto_test.py   # 4.4 beta 3: «الوضع الخفيف» تلقائي also from what this TV shows (memory low in front, a slow first frame, a low-memory kill): said once, never on the UI thread
python3 tests/cpu_class_test.py   # 4.4 beta 4: the processor's class turns lite mode on
python3 tests/matches_today_test.py   # «بطاقة المباريات لليوم فقط» (PR #65): the setting from the command to the page
python3 tests/people_ideas_test.py   # 4.4 the ideas from people on GitHub: their settings from the command to the page, the dua's words, its time on the home (PeopleIdeasRun.java)
python3 tests/card_keys_test.py   # 4.4 the keys while a card is over the screensaver or its preview: never kept by a mark left over (CardKeys)
node tests/people_page_test.mjs   # the same four on the page: the night line, gold by karat, the big game, the dua card
python3 tests/scene_blank_test.py   # 4.4 beta 4: no scene draws: logged, and the wall photos instead of a black home
python3 tests/scene_home_test.py   # 4.3.3 «المشاهد»: the scene rules per tier on a JVM, the Saudi pack's files and sizes, the Couch TV download checks, the wiring
python3 tests/presets_test.py   # 4.4 «أشكال جاهزة»: six looks, the person's own values kept and put back, «مخصّص», the flags, saver.sh preset
python3 tests/looks_keep_test.py   # R-1083 to R-1085: every look after every other, from a TV of 4.3.8 and a full one of 4.4: the person's things stay
python3 tests/earlier_looks_test.py   # «شكلك السابق»: the looks before this one (LookHistory, LookKeep), going back swaps, one sitting is one step, the pictures
python3 tests/parts_test.py   # 4.4 «ابدأ بـ» and «أجزاء UrTV»: each part off goes everywhere, on comes back as it was
python3 tests/parts_locked_test.py   # 4.4 R-514: a part that is off shows «الجزء مقفل، فعّله» in the settings search; the phone page leaves out the adhan's rows
python3 tests/kids_start_pin_test.py   # 4.4 R-515: «ابدأ بـ» «للصغار» waits for a PIN (the launcher says set or not), nothing is applied before
python3 tests/parts_names_test.py   # 4.4 R-516: the adhan is named by one part only («المواقيت والأذان»); the Quran part is «تلاوة»
python3 tests/saver_flush_test.py   # R-305: «saved» only after the settings file is written to the TV's storage (a lost write came back after a power cycle)
python3 tests/settings_smooth_test.py   # 4.4 «smoother» settings: one section built per render, the side list opens on a rest, focus recolours only, 120 ms scale, live search

python3 tests/webview66_test.py   # #19 WebView 66: a fallback before each inset/clamp/min/max, flex gap as margins, the Hijri date without Umm al-Qura
python3 tests/tafsir_timer_test.py   # 4.4 review: a redraw of another card does not stop the paged tafsir (the timer is per list)
python3 tests/motion_test.py   # 4.4 the same easing everywhere (Motion: 200 ms, couch-tv's curve; a fade with «الوضع الخفيف»)
python3 tests/sweep_test.py   # 4.4 the consistency sweep: what it fixed stays fixed
python3 tests/theme_family_test.py   # the theme family (docs/design/THEME.md): one soft dark by default everywhere (the owner, 1 Dec), one box, one token set
python3 tests/page_ground_test.py   # R-950: the photo of the home is seen behind every page of ours, and every word on it reads (measured on a JVM)
python3 tests/our_letters_test.py   # R-1368: no word of the apps, the TV's page or a phone page in another font than ours
python3 tests/design_everywhere_test.py   # R-951: no message, page or card outside the games in the TV's own font and bubble or in the old greens
python3 tests/separators_test.py   # 4.4 no «·» or «•» on a screen, in either language (S.sep)
python3 tests/settings_couch_test.py   # 4.4 «كنبة»: the settings in couch-tv's style (its numbers, row kinds, pages, search, thumbnails), every registry row, Arabic mirrored
python3 tests/whole_words_test.py   # R-1520 the first «ك» and the last «ر ج ي» are drawn whole: WordsText run against a stand-in that cuts as Android's TextView does; every page uses it
python3 tests/settings_rows_whole_test.py   # R-836 no row of a settings page ends in dots: each row's words measured with the app's font, both languages, large letters
python3 tests/settings_one_name_test.py   # R-839 a page has the name of the row that opens it, in both apps; the search still finds the other word
python3 tests/settings_one_form_test.py   # 4.5 one settings form for every look (Prefs.ONE_FORM): every row and tile of the 4.3.2 hub listed with its new place
python3 tests/look_switch_test.py   # 4.5 a look applied whole: one write and signal, HomeLook's cover and one fade (a cut when light), undo on failure, no black card, focus kept, «رجّع الشكل السابق»
python3 tests/look_crash_test.py   # R-1924: from «الملعب» to «رَحب» with its cards on the side the home ended (the real home with URTV_ROBO)

python3 tests/settings_classic_test.py   # 4.4 «شكل كنبة» switches the settings screen too: every row in both layouts (4.3.2 and the side list), search in both, the switch in both
python3 tests/settings_tree_test.py   # docs/SETTINGS-TREE.md is what the code says now (.github/tools/settings_tree.py)
python3 tests/version_tap_styles_test.py   # the owner's pass: the version note is wired to versionTap the same in every settings style and layout
python3 tests/scene_zoom_test.py   # 4.4 the owner: the clock where it is, the picture lower: more of the digits above the scenery (the visible share on a JVM over the scene's real cut-out)
python3 tests/photo_masks_gate_test.py   # 4.4 the gate every cut-out passes before it is published: fringe, stairs, floating pieces, the digits' fit (FIT / FRONT-ONLY / REJECT)
python3 tests/photo_glass_test.py   # 4.4 «الساعة: زجاجية» over our photos: which cut-out, where the digits go (on a JVM), made only while chosen, never «الحرمين»
python3 tests/cache_sweep_test.py   # 4.3.3 «مسح الملفات المؤقتة»: the caches only, on a JVM over made-up folders
python3 tests/sources_rule_test.py   # 4.4 «مصادر البيانات» under «حول»: each source, its terms, its row; the page's 60%-and-half-the-light rule
python3 tests/lowram_test.py   # a weak TV (Ram.low): no key filter, the clock off the UI thread, pictures let go behind apps, markets «عادي» and 60 s, #lowram=1
python3 tests/netlog_test.py   # G3: the request log (NetLog: requests by host, one UrTVNet line per 10 minutes with the bytes)
python3 tests/page_cache_test.py   # G3: the page revalidates its data (ETag, 304) through the WebView cache, and skips periodic loads while offline
python3 tests/net_cache_test.py   # G3: Net.cached: ETag and date revalidation, calls merged, the offline back-off, the size cap; the markets, next match and leagues list use it
python3 tests/photo_size_test.py   # G3: photos kept at the TV's own screen size (1280 on a 720p screen or a weak TV)
python3 tests/lite_mode_test.py   # A14: «الوضع الخفيف» auto (low memory or 2 cores) / on / off in both apps, its row and command
python3 tests/home_return_test.py   # G4: less before the home's first frame: no live TV lookup at a cold start; the provider, update record and changed packages off the return's path
python3 tests/deadman_test.py
python3 tests/run_lock_test.py
python3 tests/run_identity_test.py
python3 tests/run_report_test.py
python3 tests/setup_phone_test.py
python3 tests/requirements_pin_test.py   # optimize/requirements.txt: exact versions with hashes; UAD-ng at a fixed commit; check-packages exit codes
python3 tests/saver_city_input_test.py   # 4.3 R1-2/R1-3: lat and lon go together and stay on the Earth
python3 tests/phone_userland_test.py
python3 tests/adb_client_test.py
python3 tests/setup_engine_test.py
python3 tests/saver_hold_test.py
python3 tests/mute_keep_test.py   # a muted TV stays muted after its own sleep or a restart (step 27)
python3 tests/fix181_test.py   # step 27: the update flow end, tasks, reset, setup, markets sources
python3 tests/step28b_test.py   # step 28b: home card ▲, matches day, fx fallback, station retry, Tadawul fulldayPrice, adhan on a muted TV
python3 tests/reciter_order_test.py   # step 27: favourite reciters and the letter index
python3 tests/setup_runner_test.py
python3 tests/setup_end_test.py
python3 tests/setup_prep_test.py
python3 tests/setup_community_test.py
python3 tests/setup_install_test.py
python3 tests/setup_report_test.py
python3 tests/type_test.py
python3 tests/tester_fixes_test.py   # the tester's steps 16 to 20 (TCL, build 174): the fixes without a JVM case of their own
python3 tests/setup_lang_test.py   # Arabic is the default everywhere; the installer's «العربية | English» switch
python3 tests/tray_check_test.py   # the favourites tray's rendered check: its rules on made-up dumps and the CI wiring
python3 tests/fix179_test.py   # build 179 re-check: the round buttons, Tilawah rows, PIN pad, settings gap, markets, football names
python3 tests/portfolio_window_test.py   # «محفظتي» and the phone: the extra never trusted, only the TV renews the window (4.2 review R02, R03)
python3 tests/reminder_fixes_test.py   # reminders: the next repeat stays on the alarm, overlapping ones each delivered once, calendar days over summer time (4.2 review R04, R07, R08)
python3 tests/spacing_178_test.py   # build 178 alignment: footers inside y 1026, gaps on the 8 px scale, matches and markets by keys
python3 tests/setup_i18n_test.py   # «إعداد تلفزيوني» in English: the start, plan and progress screens (build 178 GO)
python3 tests/stream_url_test.py   # the live stations: radiojar's https -> http redirect, qurango's random 500 tried again
python3 tests/radio_policy_test.py   # 4.3: every station through ExoPlayer, joined again quietly, a second source, «صيغة» only when it never played (scripted server)
python3 tests/update_ui_test.py   # the update screen: card, steps, bar, one button
python3 tests/album_card_test.py   # «ألبوم صوري»: the card of the own photos (page, saver, home)
python3 tests/home_nudge_test.py   # «خلّ تلفزيونك يفتح على UrTV»: the card while we are not the Home
python3 tests/home_words_test.py   # R-979: the words at the top of the home over a photo as light (or as dark) as they are
python3 tests/last_pages_test.py   # R-982 to R-988: the last look at the pages (report code, letters, markets, sizes, ticks, no thin lines, factory step, gear)
python3 tests/look_tweaks_test.py   # «اللون والتحكم»: accents, tray strength, wallpaper dimming, focus style
python3 tests/photo_dim_test.py   # 4.4: the photo's darkness is --pdim, never the colour --dim (an opacity read from a colour is 1: a solid black photo)
python3 tests/security_43_test.py   # 4.3 security and speed round
python3 tests/provider_ours_test.py   # R-789: photos, tasks and settings go only to our own screensaver app
python3 tests/appearance_test.py   # the look and backgrounds page
python3 tests/sync_look_test.py   # 4.3 «توحيد المظهر»: one material for the home's upper buttons, cards and apps bar in every look; off, each on its own
python3 tests/home_packs_test.py   # photo packs on the home, shuffled
python3 tests/home_cards_test.py   # R-1826, R-1827: Home does not use up the update's card; a quick OK is no answer to what came by itself (the real keys with URTV_ROBO)
python3 tests/update_notice_test.py   # the home offers the update screen when the screensaver is older or a newer build is out
python3 tests/apk_fetch_test.py   # R-1670, R-1671: the update over a weak line: it goes on from where it stopped, and ten slow minutes are not «stuck»
python3 tests/update_half_test.py   # R-1550..R-1555: one update for all of UrTV: Android asked not to ask, which app is next, a lost question, «كمّل» on the home
python3 tests/workflow_steps_test.py   # R-1860 to R-1862, R-1864: the steps that move the beta and the leagues, run over a pretend gh
python3 tests/update_source_test.py   # R-1800..R-1807: the home by the beta's link: which release brings the rest, how often it is asked, when «كمّل» counts as seen (the real classes over a pretend TV)
python3 tests/update_optional_test.py   # 4.4 R-288: an optional package whose file is absent at the release (the add-on on apk-beta) is skipped, never counted as behind and never a failed download
python3 tests/shuffle_test.py   # the photo rotation is shuffled across «صورنا» and the packs
python3 tests/reboot_test.py
python3 tests/tv_identity_test.py
python3 tests/tv_read_only_test.py
python3 tests/tv_safety_test.py
python3 tests/tweaks_trim_test.py
python3 tests/tweaks_journal_test.py
python3 tests/settings_audit_test.py
python3 tests/power_test.py
python3 tests/familydns_test.py
python3 tests/family_dns_test.py
python3 tests/receiver_flags_test.py
python3 tests/target_sdk_test.py   # both apps target 34 (Play Protect): FGS types, exact alarms, background starts, the notifications ask
python3 tests/restore_scripts_test.py
python3 tests/power_fixes_test.py
python3 tests/settle_test.py
python3 tests/measure_transport_test.py
python3 tests/measure_space_test.py   # measure.sh with a run folder whose path has spaces (macOS Application Support)
python3 tests/restore_complete_test.py
python3 tests/reset_home_read_test.py   # R-402: reset.sh reads the TV's own home when the journal names none (G-TEN A15)
python3 tests/reset_restore_rc_test.py
python3 tests/failclosed_test.py
python3 tests/key_home_test.py
python3 tests/dock_names_test.py
python3 tests/dock_input_names_test.py
python3 tests/input_names_test.py
python3 tests/input_fav_test.py
python3 tests/games_tile_test.py   # 4.4 «الألعاب» as a tile beside the apps
python3 tests/look_panel_affinity_test.py
python3 tests/audio_adhan_thread_test.py
python3 tests/pair_pool_test.py
python3 tests/pair_retry_test.py
python3 tests/pair_deadline_test.py
python3 tests/safety_slow_test.py
python3 tests/phone_request_log_test.py
python3 tests/card_shape_chain_test.py
python3 tests/hijri_line_test.py
python3 tests/music_receiver_station_test.py
python3 tests/resume_offer_test.py
python3 tests/bound_wait_test.py
python3 tests/ledger_keep_test.py
python3 tests/side_cards_clean_test.py
python3 tests/dua_usb_pick_test.py
python3 tests/input_display_test.py
python3 tests/input_once_test.py   # 4.4 beta 4: each socket once in «المصادر»
python3 tests/tv_vendor_test.py   # «المصادر» on any TV: the live TV app and source picker found on the TV (TCL, CultraView, MediaTek…)
python3 tests/dock_sleep_test.py
python3 tests/find_tv_test.py
python3 tests/wireless_test.py
python3 tests/precheck_test.py
python3 tests/install_saver_webview_test.py
python3 tests/autostart_test.py
python3 tests/find_team_test.py
python3 tests/team_search_test.py
python3 tests/team_ids_test.py
python3 tests/city_match_test.py
python3 tests/own_place_test.py
python3 tests/cities_world_test.py
python3 tests/cities_more_test.py   # 4.3.3 the offline city search: the list (GeoNames + Wikidata), its generator, the ranking
python3 tests/cities_md_test.py
python3 tests/home_card_count_test.py   # 4.4 beta 4: «بدون» counts no card (the glass clock comes back)
python3 tests/home_card_test.py
python3 tests/night_rebuild_test.py
python3 tests/football_off_test.py   # 4.3.4: «بدون» turns the football home's widgets off
python3 tests/home_page_test.py   # the home's cards on the screensaver's newer page (its stocks stayed stale on the APK's own)
python3 tests/perf_idle_test.py
python3 tests/league_fixtures_test.py
python3 tests/match_archive_test.py   # 4.3.1 the match archive: append-only, a corrected score, the live window, the backfill names
python3 tests/sports_files_test.py   # 4.4 the sports cards' files: sports/<league>.json from the store, f1/next.json once a day
python3 tests/honours_study_test.py   # 4.5 honours study: a season's champion from our archive only when sure (both legs of a final, never MLS's table leader)
python3 tests/form_style_test.py   # 4.4 beta 5 «شكل آخر المباريات»: the row, SettingsHub, saver.sh formstyle, export/import, docs
python3 tests/move_export_test.py   # 4.4: the settings export for the one app (4.5): who may ask for it, and every settings file is carried or named as left
python3 tests/honours_test.py   # 4.5 honours: champions and top scorers from the archive, Wikidata and Wikipedia, weekly (docs/HONOURS-STUDY.md)
python3 tests/name_ar_test.py   # R-970 a club's or player's Arabic name from an open source must say the same name
python3 tests/kickoff_test.py   # 4.4 «تنبيه بداية المباراة»: the rules on a JVM (KickoffRun.java), the whistle, the defaults, the settings, saver.sh and dock.sh overlay
python3 tests/overlay_offer_test.py   # 4.4 the add-on's «فوق تطبيق آخر» offered once on the first run (rule on a JVM, the bar, the once-flag, the changelog line)
python3 tests/league_catalogue_test.py   # 4.3 «كل الدوريات»: the CI catalogue (the walk, the content rules, the Arabic names)
python3 tests/catalogue_leagues_test.py   # 4.3 «كل الدوريات» on the TV: read only when the picker opens, picked ones only, 8 at most
python3 tests/data_host_test.py   # 4.3.3 the data files: tshi-dev/urtv-data first, the old data branch second, one map in both apps and the page
python3 tests/prayer_fix_test.py   # 4.3.3 published prayer corrections: by country and city, by date, never over the person's own minutes, through adj=
python3 tests/seasonal_test.py   # 4.3.3 seasonal photo packs: only between their days, first in the picker, licensed, the same checks as every pack
python3 tests/device_rule_test.py   # 4.3.3 per-model defaults: matched by brand, model, device and SDK, applied only where nothing is set
python3 tests/notice_test.py   # 4.3.3 remote notices: one at a time, once per id, never over playback, no links
python3 tests/market_prices_test.py
python3 tests/markets_page_test.py   # «الأسواق»: the data and the sums on a JVM, only the sources we have, «الأخبار» off, the ways in
python3 tests/market_names_test.py   # 4.4 (#60): the home names every code the page names (MarketNames.java is generated from the page's maps)
python3 tests/portfolio_privacy_test.py   # «محفظتي» stays on the TV: share.py, Report, settings_move, ConfigProvider, the commands
python3 tests/stocks_search_test.py   # «قائمة الأسهم»: a Tadawul code, ٢٢٢٢ or a company name, and the match shown
python3 tests/adhkar_tool_test.py
python3 tests/saver_tasks_test.py
python3 tests/saver_quote_test.py
python3 tests/quote_every_test.py
python3 tests/quran_letters_test.py   # R-1731, R-1732: the Quran in the games in the mushaf's letters; «الله» with one shadda in the hadith and the adhkar
python3 tests/user_options_test.py   # «الآية والحديث», «إظهار الثواني», «الخروج من تلفزيونك»: off by default
python3 tests/photo_interval_test.py
python3 tests/photo_packs_test.py   # photo packs: sha256 before use, safe names, the index, the picker
python3 tests/make_pack_test.py   # the pack builder: the content rule and the zip
python3 tests/hide_parts_test.py
python3 tests/update_row_test.py
python3 tests/haram_live_test.py
python3 tests/settings_move_test.py
python3 tests/saver_off_test.py
python3 tests/saver_reload_test.py
python3 tests/listen_pill_test.py
python3 tests/updates_bell_test.py
python3 tests/versions_test.py
python3 tests/version_name_test.py
python3 tests/home_tile_test.py
python3 tests/icons_family_test.py   # 4.4 the family's icons: adaptive vectors and the flattened PNGs (docs/mockups/icons)
python3 tests/back_saver_test.py
python3 tests/back_saver_row_test.py
python3 tests/channel_test.py
python3 tests/app_fixes_test.py
python3 tests/keep_test.py
python3 tests/keep_restore_test.py
python3 tests/accounts_keep_test.py   # R-450: no list turns off an account, sign-in, sync, partner-setup or Assistant app; an earlier run's are turned back on
python3 tests/home_focus_keep_test.py   # R-451: a rebuild of the favourites and the grid gives the focus back to the same app (by package), never to the first one
python3 tests/early_keys_test.py   # R-769: a key pressed while the home starts never leaves the focus on the buttons at the top; left and right walk the row once it is there
python3 tests/saver_opening_test.py   # R-757: the screensaver opens with a soft picture and the real clock; the page is shown when it is finished
python3 tests/off_as_44_test.py   # R-1692 R-1694 R-1695 a TV updated from 4.4 with nothing chosen stays as it was; the move, the cleaning and the guests together
python3 tests/home_to_saver_test.py   # R-1450: from the home to the screensaver as one screen: the same photo and clock, nothing waits, any doubt is the start of before
python3 tests/saver_net_test.py   # R-720 to R-724: the screensaver is never blank: a plain clock when the page cannot, the app ends itself when it is stuck
python3 tests/dream_hold_test.py   # R-452: the dream asks the launcher on a thread (setupWaiting, setupRunning), never on its main thread
python3 tests/settings_copy_test.py   # R-453: the home keeps a copy of the screensaver's settings and a fresh install takes it back, once, from our own signed home
python3 tests/soak_test.py   # R-454: the soak's judge (growth, a restart, an ANR) on made-up series, the manual workflow, and the session sends only what changed
python3 tests/app_switch_test.py   # R-455: the card's still at half size into a kept picture (onPause), StrictMode in debug builds only, the app-switch numbers' parser
python3 tests/usb_lists_test.py   # R-456: no list turns off Android's storage, MTP or USB-host path (Google's media provider is core)
python3 tests/community_test.py
python3 tests/connectivity_keep_test.py
python3 tests/input_guard_test.py
python3 tests/reset_screensaver_test.py
python3 tests/reset_tweaks_test.py
python3 tests/task_voice_test.py
python3 tests/task_ids_test.py
python3 tests/task_typed_test.py
python3 tests/render_gone_test.py
python3 tests/sleep_boot_test.py
python3 tests/watch_rule_test.py
python3 tests/start_rule_test.py   # R-864 to R-867: «يفتح على طول»: once per wake, never by surprise, any button stops it
python3 tests/net_sign_test.py   # R-869: a cut line is not «online», and a TV that never validates is not «cut»
python3 tests/watch_time_test.py
python3 tests/kids_day_test.py   # 4.5 «وقت الأطفال كل يوم»: what counts, the day at 04:00, clocks that are moved, the power button and the plug, the parents' extra time, 400 families in any order
python3 tests/turn_rule_test.py   # 4.4 «دور مين؟»: whose turn, what counts, beside the watching time and never longer than it, an hour with nobody, the plug, a moved clock, 400 families
python3 tests/turn_page_test.py   # 4.4 «دور مين؟»: one timer and one alarm, off until the names are written, the PIN, guests, the soft sound, its words
python3 tests/photo_prep_test.py
python3 tests/photos_sh_test.py
python3 tests/music_adhan_own_test.py
python3 tests/own_adhan_test.py
python3 tests/own_adhan_keep_test.py
python3 tests/adhan_keep_test.py   # 4.4 beta 3: the chosen adhan recordings kept in the app files, a saved voice stands in, a missed adhan said
python3 tests/adhan_more_test.py   # an own recording that will not play gives way to the muezzin, a muezzin of one prayer is kept too, a file for one prayer
python3 tests/music_service_run_test.py   # R-1620 to R-1623, R-1631: the service's own methods run: a try never touches a real adhan, «لوقت لاحق» loses nothing unheard
python3 tests/adhan_screens_test.py   # R-1624 to R-1631: the adhan's screens wait for nobody, guests, a held arrow, the voices gone over with the arrows
python3 tests/adhan_phone_test.py   # the adhan from an accepted phone, the iqama's own minutes, the list for later: rules and wiring
python3 tests/player_logic_test.py
python3 tests/stall_watch_test.py   # 4.3 A2: the live station's stall watchdog and ExoPlayer for HLS
python3 tests/net_reconnect_test.py   # 4.4 radio: bigger buffer, pre-buffer, join again when the network is back, «يعيد الاتصال…»
python3 tests/station_sources_test.py   # 4.4 radio: every source of a station in turn (alt, mirrors)
python3 tests/station_rows_test.py   # 4.4 beta 5: a stations row plays its own station (auto-19)
python3 tests/music_stations_test.py   # 4.4 beta 4: music.sh stations lists the installed app's stations; start-saver.sh waits for a slow dream
python3 tests/station_status_test.py    # 4.4 radio: a station dead three checks in a row is hidden (stations/status.json)
python3 tests/radio_week_test.py        # 4.4 radio: the stations' troubles of the last 7 days, kept and reported
python3 tests/surah_recover_test.py      # 4.4: a surah through ExoPlayer (file buffer, Range resume), on from its place, no loop of prepares
python3 tests/surah_buffer_test.py   # 4.4 beta 4: a surah's buffer (two hours over a weak link) and its MP3 decoder
python3 tests/adhan_hand_test.py   # R-1776: an adhan the person turned down or muted goes on so after a cut; the next one is always heard at its level
python3 tests/maghrib_test.py   # 4.5 «قبل المغرب» (R-1926 to R-1931): our mute never stays, no adhan under it; the real classes over a pretend TV; off it does nothing
python3 tests/adhan_over_test.py   # R-1782: an adhan, an iqama or a dua that takes the place of a sound the person had muted is heard, at its own or the TV's level
python3 tests/adhan_level_test.py        # 4.4 «مستوى صوت الأذان»: 0-100 or like the TV, per prayer; «كل الصلوات بصوت عدا الفجر»
python3 tests/iqama_test.py             # 4.4 «الإقامة»: a sound and a notice at the iqama (off by default; never in kids mode over other apps)
python3 tests/audio_upload_test.py      # 4.4 «صوتياتي»: one upload at a time, no lock held over a copy, the iqama on delete, the page's words
python3 tests/surah_places_test.py      # 4.4 «تلاوة وأذان»: each surah its place, saved while it plays, the sleep timer and the adhan, the letters, the card
python3 tests/dua_time_test.py         # 4.4 the duas after midnight, on a DST day, the Hijri shift; the adhan's previews
python3 tests/focus_rule_test.py   # 4.3.3 G1: the player keeps on behind the screensaver and the TV's settings; another sound pauses it and it comes back
python3 tests/dream_back_test.py   # 4.4 beta 4: a sound lost to the screensaver comes back when it ends
python3 tests/surah_set_test.py   # 4.3.3: a reciter with «missing» surahs; the player steps over them
python3 tests/audio_library_test.py   # 4.4 «صوتياتي»: sound files from a USB stick or the phone, kept in the app; the caps; the own adhan from them
python3 tests/dua_test.py   # 4.4 «الأدعية والتذكيرات»: the rule (days, both calendars, prayer times), the alarm, playing like the adhan, the card
python3 tests/prayer_sound_test.py   # 4.4 «أذان كل صلاة»: silent prayers, a muezzin or own recording per prayer
python3 tests/prayer_screen_test.py   # 4.4 beta 4 «الأذان لكل صلاة»: each prayer's screen apart from its sound (the bar, the notice, the phone, music.sh)
python3 tests/prayer_summary_test.py   # 4.4 beta 4: one summary rule for the settings row and the player's row, driven by one case table
python3 tests/adhan_from_file_test.py   # 4.4 beta 4 «أذاني من ملف»: the last row of «المؤذن», «التنزيلات» beside the USB stick
python3 tests/photo_from_file_test.py   # 4.4 beta 4: photos from a stick or Downloads into «صوري», the screensaver app with no storage permission
python3 tests/tester_auto_test.py   # 4.4 beta 4: the automatic tester round (tester/auto): its parsing on saved answers, the whole round on a stand-in TV, the putting back, never a blind key
python3 tests/pray_rows_test.py   # 4.4 beta 4: «المؤذن», «الأدعية والتذكيرات», «صوتياتي» as rows of «الصلاة والأذان», the dua count from the phone
python3 tests/music_adhan_state_test.py   # 4.4 beta 4: `music.sh adhan state <prayer> <state>` is reached (R-333); `adhan state` alone is still the status
python3 tests/setup_cancel_test.py   # 4.4 beta 4 review F87 (R-262): «إلغاء» is its own message with its retry, also when the paired route exists
python3 tests/extras_trust_test.py   # 4.4 beta 4 review F88: the add-on's provider is called only when its owner is the add-on signed as the home
python3 tests/quiet_hours_test.py   # 4.4 touch «ساعات الهدوء»
python3 tests/asleep_test.py   # 4.4 «البيت نايم»: every sound of ours asks, the adhan is the family's, it ends by itself after a power cut too, a step darker with a small moon
python3 tests/kahf_template_test.py   # 4.4 touch: the Friday Kahf, ready
python3 tests/fade_in_test.py   # 4.4 touch «يبدأ بهدوء»
python3 tests/friday_dhuhr_test.py   # 4.4 touch «أذان الجمعة»
python3 tests/black_screen_test.py   # 4.4 #62 «شاشة سوداء»: listening with the picture off
python3 tests/photo_delete_test.py   # 4.4 «صوري»: delete one photo from the phone or the TV; search aliases
python3 tests/loudness_test.py   # the recitation and the adhan lifted inside the player (LoudnessEnhancer), never the TV volume or mute
python3 tests/seek_burst_test.py
python3 tests/pill_text_test.py
python3 tests/control_center_test.py
python3 tests/sound_rule_test.py   # #81: a quick return from the TV's sound screen is not always its crash
python3 tests/control_center_token_test.py   # 4.4 beta 3, GitHub #67: «مركز التحكم» opens only over a live window (one retry once attached; never BadTokenException)
python3 tests/back_twice_test.py   # 4.4 beta 3: «رجوع مرتين يفتح شاشة التوقف» (on by default, never a single Back, never in kids mode); the cards keep their last frame on the way back
python3 tests/frozen_screen_test.py   # 4.4 beta 3: every cover over the home ends by a deadline; the key watchdog «frozen-screen recovered»
python3 tests/calm_window_test.py   # R-1770: a window made new behind the picture that stands on the TV, the old way when it is not proven; the judge of the films of scenario 37
python3 tests/calm_row_test.py   # R-1781: the apps row stands where it stood when it is built again after the calm cure
python3 tests/tv770_small_test.py   # R-1772 to R-1775: the settings' search, the line under «من القارئ», the names on the control centre's second page
python3 tests/config_change_test.py   # 4.4 beta 4: a change of the screen's size or density makes the home again; a focus move is a frame
python3 tests/tv_round3_test.py   # R-1044, 1046, 1047: what the round on the owner's TV found in build 741
python3 tests/market_room_test.py   # R-1100 to R-1106: the stocks page as one room: its rules on a JVM, and the remote walked over every button of the wallet and the currencies
python3 tests/markets_tabs_test.py   # R-1060: the stocks page keeps its tabs as built
python3 tests/icon_ground_test.py   # R-1061: a small emblem in a banner, an icon on its own colour
python3 tests/card_hold_test.py   # R-1062: another card, from the card itself, in every look
python3 tests/own_art_test.py   # R-1063: our own drawing for SmartTube, beside YouTube
python3 tests/big_digits_test.py   # R-1124: no clock is given to the GPU as large letters
python3 tests/own_app_test.py   # R-1086, R-1087: an app's own name and picture in every look and every kind of row
python3 tests/glass_clock_rule_test.py   # 4.4 beta 4: in «كنبة» the big glass clock stays centred with a card; the strip fits at 720p
python3 tests/tasks_card_test.py
python3 tests/reminders_test.py   # «المهام» with a time: the alarm, the cards, the keys, saver.sh, the phone's date and time (the page's card: reminder_page.test.mjs)
python3 tests/now_playing_test.py
python3 tests/now_card_close_test.py   # 4.4 beta 4: Back closes «يُتلى الآن», paused 10 minutes it hides
python3 tests/digits_text_test.py
python3 tests/page_stamp_test.py
python3 tests/page_parts_test.py   # R-820: a page that updated itself brings the parts of its code, all or nothing, from its own build's branch
python3 tests/greeting_test.py
python3 tests/greeting_name_test.py
python3 tests/netgate_test.py
python3 tests/clock_text_test.py
python3 tests/clock_setting_test.py
python3 tests/saver_clock24_test.py
python3 tests/card_box_test.py
python3 tests/no_decoration_test.py   # the owner (19 Nov): no AI-look decoration (accent bars, chips, decorative gradients, glows)
python3 tests/apps_align_test.py   # 4.4 beta 2 «محاذاة التطبيقات»: the apps row centred by default, right or left
python3 tests/tile_art_test.py   # 4.4 beta 2 (the owner's test of 525): an app's tile (banner, else its icon on a neutral tile; tiny, wide, white, transparent) and the grid's whole-row scroll
python3 tests/couch_faces_test.py   # 4.4 beta 4: couch-tv's app faces for «أيقونات» (one table, MIT notice, the marks listed)
python3 tests/couch_plan_test.py   # 4.4 «كنبة»: where everything stands (one to three cards, 5 to 14 apps, nothing cut or overlapping, 1080 and 720)
python3 tests/couch_rows_test.py   # 4.4 «كنبة»: the rows ▼ brings are whole with their title and the app's name (R-776), the clock leaves for them, one pair of edges (R-777)
python3 tests/one_look_test.py   # R-1560 to R-1562: «رَحب», one look with its choices: nobody's screen changes by itself, «tvOS» moves once, each choice is one setting
python3 tests/cards_place_test.py   # 4.4 «ترتيب الشاشة»: a row, one big card, a column or none; clear of the clock and the tray, the row as it was
python3 tests/cards_pick_test.py   # 4.4 «بطاقاتك»: a place and its card by picture, a card moved on the home by hand
python3 tests/countdown_page_test.py   # 4.4 «العدّ التنازلي» set on the TV: the next time a day comes, how it is said, one checked write
python3 tests/tvos_plan_test.py   # 4.4 «tvOS» (LAYOUT.md §11): the approved numbers, every word readable on all 16 scenes and any sky, whose turn it is among the cards
python3 tests/couch_clock_test.py   # 4.4 «كنبة»: the clock behind the scenery stays readable in every minute of the day, on every cut-out scene
python3 tests/couch_show_test.py   # 4.4 «كنبة»: clock and mountain are one finished picture after any order of events
python3 tests/couch_copy_test.py   # 4.4 beta 4: «كنبة» as couch-tv: the bar's «الإعدادات» and «كل التطبيقات», the date over the big clock
python3 tests/icons_no_home_grid_test.py   # 4.4 beta 4: «أيقونات» has no apps grid on the home; DOWN from the row never lands in the apps
python3 tests/card_fit_test.py   # 4.4 the owner: a home card that does not suit the look says so, and is swapped within its kind when the look changes
python3 tests/glow_look_test.py
python3 tests/unsplash_header_test.py
python3 tests/bounded_test.py
python3 tests/adhan_bar_test.py
python3 tests/adhan_keys_test.py
python3 tests/adhan_options_test.py
python3 tests/fav_edit_test.py
python3 tests/apps_edit_test.py
python3 tests/app_actions_test.py
python3 tests/all_apps_hold_test.py   # R-1510: OK held on an app in «كل التطبيقات» is its menu (the real keys with URTV_ROBO)
python3 tests/menu_dots_test.py
python3 tests/remote_keys_test.py
python3 tests/key_apps_test.py
python3 tests/settings_key_test.py
python3 tests/remote_nav_test.py
python3 tests/dpad_rtl_test.py
python3 tests/home_grid_test.py
python3 tests/spring_test.py
python3 tests/look_test.py
python3 tests/tv_rows_test.py
python3 tests/home_rows_test.py   # 4.4 «صفوف تحت المفضلة»: the apps by kind under the favourites, built only on ▼, ▲ back, the focus kept, the setting
python3 tests/off_until_yes_test.py   # 4.4 the owner: new things are off until a yes (the kick-off alert, the rows in the first look, the Friday adhan): R-932 to R-934
python3 tests/config_kept_test.py   # R-936: a home that starts while the screensaver app cannot answer draws the whole kept answer, never five favourites and the defaults
python3 tests/whatsnew_test.py   # 4.4 «الجديد في التحديث»: the page per version, one offer after an update (never on a fresh install or a second start), every version from 4.4 has its page
python3 tests/backup_test.py   # 4.4 «نسخة احتياطية»: both apps' settings to a file or the phone and back through «راح يتغيّر»; an allow-list of the stored types, no secret, no address
python3 tests/adhan_reply_test.py
python3 tests/clock_zone_test.py
python3 tests/zone_fix_test.py   # 4.3 issue #55: every native time from ZoneFix (a recent tz table, the TV's data, the page's word): Morocco +00, fake old data
python3 tests/phone_test.py
python3 tests/pairing_screen_test.py
python3 tests/glass_test.py
python3 tests/type_into_test.py
python3 tests/fix7_test.py
python3 tests/fix159_test.py
python3 tests/a11y_heal_test.py
python3 tests/saver_cards_test.py
python3 tests/phone_qr_test.py
python3 tests/kids_exit_beta3_test.py   # 4.4 beta 3: kids mode always shows its way out (the home row, the phone page); under every QR what to do when it does not open
python3 tests/update_test.py
python3 tests/update_cover_test.py   # step 41: the screensaver's cover over the home app's own replace (no last app in front)
python3 tests/suggested_apps_test.py   # 4.3 «تطبيقات مقترحة»: the catalog, the pinned IPTV player, the settings screen, the setup boxes
python3 tests/player_update_test.py   # 4.3 UrTV Player updates from inside it: the provider (the Player with its key only), INSTALL_PLAYER, urtv-player.version
python3 tests/phone_draw_test.py   # 4.3 #53 «ارسم»: live strokes from the phone over the TV's screen
python3 tests/lang_provider_test.py   # 4.3: «اللغة» read only for UrTV Player (content://sa.urtv.home.lang/lang)
python3 tests/match_app_test.py   # 4.3 «شاهد المباراة»: the match app and the FIND_MATCH contract
python3 tests/update_channel_test.py
python3 tests/beta_channel_test.py   # 4.3.3: «النسخ التجريبية», apk-beta, promote-beta.yml
python3 tests/beta_report_test.py   # 4.3.3: «channel: beta|latest» in the report
python3 tests/beta_notes_test.py   # 4.3.3: the one-time beta line and the crash question
python3 tests/beta_pill_test.py   # 4.3.3: the home update pill follows the channel
python3 tests/android_compile_test.py
bash tests/android_compile.sh   # both apps against android-all API 34; SKIP (not a failure) when offline or the jar is not cached
python3 tests/countdown_text_test.py
python3 tests/month_names_test.py
python3 tests/focus_key_test.py
python3 tests/settings_hub_test.py
python3 tests/settings_groups_test.py   # 4.5: the rows of one job on a page of their own; every row of 4.4 is still found and opened
python3 tests/saver_ayah_test.py   # the verse or hadith in every design of the screensaver
python3 tests/screen_rooms_test.py   # «شاشتك»: both rooms and every row in them
python3 tests/what_may_go_wrong_test.py   # 29 Dec: what the two lists of possible faults found
python3 tests/on_off_test.py   # on/off rows: the owner's choice I (green triangles and word), both apps
python3 tests/parental_text_test.py   # «الرقابة الأبوية»: the card and its two buttons, the count of locked apps (docs/UX-REVIEW.md)
python3 tests/fav_bar_test.py   # the favourites bar: the tray, five tiles, the focus inside it, the one 40 px move (docs/PROPOSALS-NOV2.md §1)
python3 tests/apps_look_test.py   # 4.4 «شكل التطبيقات»: بنرات / أيقونات / مربعات ملونة, centred, A and B with no tray and «تكبير وظل», nothing bundled
python3 tests/card_focus_grid_test.py   # 4.4 beta 4: the widget focus and the all-apps grid
python3 tests/surah_rows_test.py   # 4.4 (R-1830): whole rows on the surah page
python3 tests/banner_fit_test.py   # 4.4 beta 4: a banner of another shape is shown whole on its tile
python3 tests/tvos_home_test.py   # 4.4 the full look «tvOS»: the preset, the layout only through it, one large card, CardFit, the weak TV
python3 tests/saver_keep_test.py   # 4.4 (R-475): the screensaver keeper: put back once or said once, never against the person's choice
python3 tests/idle_floor_test.py   # 4.4 (R-474): Google TV's 6-minute floor for the idle delay
python3 tests/overlay_need_test.py   # 4.4 GitHub #42 (R-473): SYSTEM_ALERT_WINDOW declared, asked only on a TV that needs it
python3 tests/team_cap_test.py   # 4.4 the owner (R-472): «حد الفرق» 40 by default, 80 or none after the warning; saver.sh teamcap
python3 tests/side_new_setups_test.py   # 4.4 the owner (R-470): a fresh install opens the settings in «كنبة», an update never switches
python3 tests/settings_tvos_test.py   # 4.4 «شكل شاشة الإعدادات: tvOS»: the approved list and its preview, the 4.3.2 logic, light on a weak TV
python3 tests/glass_dock_test.py   # 4.5 «زجاجي»: the glass bar's size and rows, «كل التطبيقات» as glass, «تغيير الأيقونة»; R1, R3, the tvOS Launcher credit
python3 tests/called_off_test.py   # 4.3 A1-A3: a called-off game is never live or upcoming; a team's game read from the copy further on
python3 tests/usb_test.py   # 4.3 B8: the USB viewers are never off and always in the apps row (issue #50)
python3 tests/sideload_apps_test.py   # #57: a sideloaded app shows on the home next to a Google home (only the TV's own phone-only helpers stay out)
python3 tests/home_apps_test.py
python3 tests/kids_exit_test.py   # 4.3.3: kids mode always has a way out to «الرقابة الأبوية» (the long OK box, Menu, star, a long Settings key), behind the PIN
python3 tests/date_num_test.py   # the home's date with its year; «التاريخ بالأرقام» on the home and the screensaver
python3 tests/global_search_test.py   # «بحث» on the home: the TV's own search inside the apps, off by default
python3 tests/report_words_test.py   # 4.3 B10: the report page asks what happened, required
python3 tests/phone_message_test.py   # 4.3 #53: a short message from a paired phone on the TV's screen
python3 tests/photos_phone_test.py   # 4.3 «صوري»: 50, and from a paired phone (no camera data)
python3 tests/own_adhan_fajr_test.py   # 4.3 C16: a second own adhan, for Fajr
python3 tests/football_test.py   # the football home and «المباريات»: the setting, the pages, the widgets' focus, the tray's move, the broadcast table (docs/PROPOSALS-NOV2.md §1)
python3 tests/three_teams_test.py   # 4.3.3 A3: three followed teams through every step (saver Prefs, the provider, the launcher's link, the page)
python3 tests/follow_limit_test.py   # 4.4 more than 8 leagues and 20 clubs: one warning once, at most 24 and 40, every place a person adds one
python3 tests/follow_store_test.py   # 4.3.3 following from «المباريات» with the screensaver app missing or older: the home keeps it, joins it, hands it over
python3 tests/settings_report_test.py   # «أرسل تقرير»: share.py's allowlist, nothing personal
python3 tests/dialog_fit_test.py
python3 tests/second_card_test.py
python3 tests/pin_store_test.py
python3 tests/pin_recovery_test.py
python3 tests/parental_policy_test.py
python3 tests/parental_wiring_test.py
python3 tests/dock_pin_test.py
python3 tests/i18n_test.py   # «اللغة»: the translation table, its completeness, Arabic byte for byte (docs/ENGLISH.md)
python3 tests/ar_style_test.py   # docs/STYLE-AR.md: the Arabic wording check warns (never fails), the approved Saudi wording is in the app
# English phase 1 (the screensaver app): its new tests go right under this line
python3 tests/i18n_saver_test.py   # the settings in English (Words, WordMatch, Places), Arabic as it was, «اللغة» in «المزيد»
python3 tests/joined_words_test.py   # 4.4: every value a settings row can have is English whole; nothing is joined before it is put into English
python3 tests/screen_fit_test.py   # 4.4 a TV that says twice its density (1080p at 640): our screens keep their size
python3 tests/text_scale_test.py   # 4.4 beta 4: the settings' words scaled to the screen (720p and 1080p)
#
# English phase 2 (the page): its new tests go right under this line
python3 tests/i18n_page_test.py   # dist/tv-en.html: built beside tv.html (byte for byte), current, under budget; the app and the home card pick it
python3 tests/idle_rule_test.py
python3 tests/google_tv_home_test.py
python3 tests/wifi_hotspot_test.py
python3 tests/dev_help_test.py
python3 tests/setup_reasons_test.py   # R-1850: every reason of a step that did not finish, in plain words and in English
python3 tests/setup_words_test.py   # R-1851 to R-1855: the words of the setup's end, the factory page and «ثبّت الجزء الثاني»
python3 tests/workflow_steps_test.py   # R-1860 to R-1864: the steps that move releases and data, run over a pretend gh
python3 tests/build413_test.py
python3 tests/report_lists_test.py
python3 tests/quick_measure_test.py
python3 tests/dock_exact_test.py
python3 tests/install_fallback_test.py
python3 tests/run_resume_test.py
python3 tests/prefetch_test.py
# 4.4: tests that existed but CI never ran (all pass on next; about 50 s together)
python3 tests/adhan_late_test.py   # Hotfix 4.3 «الأذان الساعة 12 الليل»: an adhan alarm that arrives late, early, with no prayer time or not near
python3 tests/clean_update_43_test.py   # a TV that used 4.3's «UrTV النظيف»: every choice of it is there after the update, on and off
python3 tests/guests_rule_test.py   # 4.5 «وضع الضيوف»: every card, word, page, button, notice and alarm of our apps is decided in GuestsRule; a new one with no decision fails here
python3 tests/show_rule_test.py   # 4.4 «اعرضها على التلفزيون»: its whole rule run as it is: whose photos are on, the count, the ends, the ten minutes, which photo fills the screen, a photo known by its own bytes
python3 tests/show_test.py   # 4.4 «اعرضها على التلفزيون»: only a phone starts it, nothing keeps a name on the disk, every door closes it, the adhan covers it
python3 tests/khatma_rule_test.py   # 4.5 «ختمة البيت»: its whole rule run as it is: parts, two phones on one part, sharing out, names, the goal, the end once
python3 tests/khatma_days_test.py   # 4.5 «ختمة البيت»: the days a goal can be: the end of the month, the end of Ramadan, from any day of the year
python3 tests/khatma_page_test.py   # 4.5 «ختمة البيت», the page and its doors: one press for each step, the second press said kindly, the end once and over nothing, hidden from guests, words that blame nobody
python3 tests/guests_test.py   # 4.5 «وضع الضيوف»: the guests' Wi-Fi leaves the TV in its code only (read back by a decoder), the way back, the PIN
python3 tests/eid_rule_test.py   # 4.5 «تهنئة العيد»: which day of which Eid it is in this house: the home's rule and the page's side by side over eight years, and the 29th of Ramadan is never announced
python3 tests/eyes_test.py   # R-843 to R-852: what a second look at the new pages of 4.5 found, each kept as a number
node tests/eid_page.test.mjs   # 4.5 «تهنئة العيد» on the screensaver: the eve from Maghrib, each day by its name, never on the 29th, off by one word, and nothing drawn over the adhan or a reminder
python3 tests/eid_test.py   # 4.5 «تهنئة العيد»: no network, no setting of the person's written, the name in no address, guests see no name and no photo, nothing it draws runs on, the photos are ours
python3 tests/eid_gifts_test.py   # 4.5 «العيدية»: the hidden cards are mixed whole, opened once, that day's only; no money, no network, not for guests, and a child's mode opens them but writes none
python3 tests/takbeer_rule_test.py   # «تكبير العيد»: after which prayers of which days, the home's rule and the page's side by side, minute by minute
python3 tests/takbeer_test.py   # «تكبير العيد»: its words by their hash and in one place, off until yes, offered once, no sound, and what goes before it
node tests/takbeer_page.test.mjs   # «تكبير العيد» on the screensaver: its card and its page, a key, an adhan, off by itself, English and 720
python3 tests/friday_place_test.py   # 4.5: a photo's place only when its own title says it; the switch; Friday's line is a plain reminder
python3 tests/clean_mode_test.py   # 4.4 «الوضع البسيط» (until 4.3 «UrTV النظيف»): a mask over the home; off is the home as it was, for every look; three presses from a fresh TV
python3 tests/clean_prayer_card_test.py   # the prayer card of «الوضع البسيط» (4.3's «UrTV النظيف») («بطاقة الصلاة»: بدون / سطر تحت التاريخ / بطاقة; «مكان البطاقة»: وسط / تحت الساعة
python3 tests/clear_text_test.py   # «نص أوضح» (4.3.1): one setting that makes the grey words and numbers of the home and the screensaver as clear
python3 tests/start_fit_test.py   # 4.4: the first screen ends on the screen with the TV's font at 1.3
python3 tests/control_shape_test.py   # 4.3.1 «شكل لوحة التحكم»: the control center is the tall panel (default, as 4.3) or a wide page; both fit 1080p
python3 tests/control_tint_test.py   # R-1078 the control centre's glass: the words read on it in every look over any photo, the crests are seen, one blur off the main thread
python3 tests/dock_retry_test.py   # Hotfix 4.3: after a cold start the favourites row showed only five apps (two users, 4.2 and 4.3). showApps() f
python3 tests/icons_note_test.py   # rc8 report 847: «أيقونات» leaves the other apps in «كل التطبيقات»; the home says so once
python3 tests/factory_test.py   # «تخلّص من واجهة المصنع» (its own row in the settings): the engine on SetupEngineRun's fake TV (the offer and i
python3 tests/rescue_home_test.py   # 4.4 (R7): the rescue's fallback home: armed before the stock home goes, off when it is back; the factory step only where needed; a PC-switched TV gets its stock home back
python3 tests/fragment_keep_test.py   # 4.3.2 (a user's adhan times and prayer card disappeared after 4.3.1): the home keeps the screensaver's last RE
python3 tests/glow_mode_test.py   # «توهّج لون التطبيق» (4.3.1): the glow behind the focused app is OFF by default (new installs and old ones), ha
python3 tests/home_snapshot_test.py   # The home's stand-in picture (HomeSnapshot): the rules pinned from the source: what the key is made of, the age
python3 tests/snapshot_own_test.py   # 4.4 beta 4: the home's start picture is its own screen
python3 tests/page_push_test.py   # 4.4 beta 4: the markets line change is pushed into the running page
python3 tests/cover_wait_test.py   # 4.4 beta 4: the start picture gives way in 1.5 s, never into the next minute
python3 tests/install_saver_test.py   # 4.3.2 «ثبّت الجزء الثاني»: a TV with only the home (a Fire TV, or installed with Downloader) must never meet a
python3 tests/league_groups_test.py   # 4.3.1 «البطولات الكبرى» and «اختر دورياتك»: the big tournaments' list is one data file that resolves against t
python3 tests/add_lag_test.py   # 4.4 beta 2: adding leagues and clubs never freezes (the search waits, folds once, ticks in place, off the UI thread)
python3 tests/match_teams_button_test.py   # 4.3.1: «فرقي» in the matches page's header opens the settings' teams chooser (the page is made again on return
python3 tests/net_test.py   # Net: the small GET the apps use for their own data files (IPv4 first, 4 s per address, a deadline, a size cap,
python3 tests/phone_room_test.py   # «اللعب بالجوالات»: the generic phone room of the party games and the game-only server on a plain JVM (tests/Ph
python3 tests/first_press_test.py   # whose turn it is stands large and lit in every game, the first press is decided once, nobody answers for somebody else (R-1350 to R-1354)
python3 tests/radio_fault_test.py   # 4.3.1 «الإذاعة»: why a station stopped, in one plain line (no internet / the station did not answer / format n
python3 tests/settings_sections_test.py   # 4.3.2 «الإعدادات تكون مضبوطة»: every option lives in the one section it belongs to, in a set order, found by a
python3 tests/settings_findability_test.py   # 4.4 beta 4 (the owner, the findability review): one tree in every settings style, every audited row reachable within section ← row ← picker, the hidden features found by their words
python3 tests/side_cards_test.py   # 4.4 beta 4: «كنبة»'s side cards (A, B) behind sidecards, off by default (the owner's pick)
python3 tests/side_cards_floor_test.py   # R-514: the side column starts below the quick buttons bar
python3 tests/gregdate_test.py   # R-514: a space between the month and the year on the home
python3 tests/start_full_scroll_test.py   # R-516: «كامل»'s parts list scrolls and «كمّل» stays pinned
python3 tests/layout_bugs_44b4_test.py   # 4.4 beta 4: the known layout bugs a (a few apps, a snug bar), f (the iqama bar over the apps page), h («رملي»)
python3 tests/audit_44_test.py   # 4.4 beta 4: the owner's standard («ما تخلي شيء مكرر ولا متكرر ولا صعب»), the one-pass audit's fixes (docs/ui/AUDIT-44.md)
python3 tests/setup_row_test.py   # 4.3.1 «إعداد تلفزيوني» is a row of the settings (Home screen) that always opens the setup, even when UrTV is a
python3 tests/step46_test.py   # The tester's step 46 findings (build 214, a real TCL), the ones that are pinned in the source: «تطبيقات مقترحة
python3 tests/step47_test.py   # The tester's step 47 findings (build 222, a real TCL) that are pinned in the source: the update screen opened
python3 tests/tournaments_fixtures_test.py   # 4.3.1 the CI tool of «البطولات الكبرى» (.github/tools/tournaments_fixtures.py) with TheSportsDB mocked: three
python3 tests/vector_drawables_test.py   # Every vector drawable's pathData must be one the Android Gradle plugin's own vector parser reads (the release
python3 tests/wall_first_frame_test.py   # Hotfix 4.3: the home never shows black on the way back (a user's Mi Box on 4.3: the cards on black for a few s
python3 tests/wall_turn_test.py   # 4.4 beta 4: the home's photo moves on by the timer only
python3 tests/wall_keep_test.py   # 4.4 beta 4: the return puts the kept photo back before its first frame
python3 tests/your_tv_hub_test.py   # «تلفزيونك» (YourTvHubActivity): what opening the app shows: four windows (the markets, the matches, the games,
python3 tests/rescue_code_test.py   # the rescue app's Downloader code: the same on the setup page and in docs/RESCUE.md
python3 tests/run_list_test.py   # every test file is run by this script (CI runs nothing else)

node tests/crest_keep.test.mjs   # 4.4 beta 4: the crest cache never throws out a club that is on the page
node tests/old_webview.test.mjs   # 4.4: no CSS or function newer than Chrome 58 in the built pages without a fallback or a reason (tests/fixtures/chrome58.tsv)
node tests/es2017_parse.test.mjs   # #19: the built pages parse as ES2017 (Android 9 TVs stuck on WebView 66)
node tests/date_num.test.mjs   # «التاريخ بالأرقام» on the screensaver page: day/month/year in the digits chosen
node tests/frost_layout.test.mjs   # docs/design/LAYOUT.md: the frosted cards on the grid, one slot a short list, nothing under 22 px, the focus keeps its shape
node tests/card_tap.test.mjs   # R-1062: the page says where every card stands and rings the one in focus
node tests/wx_icon.test.mjs   # the screensaver's weather line: the condition's icon beside the temperature
node tests/js_strip_test.mjs   # the pages ship without the script's comments: the same program (acorn trees), 50 KB smaller
python3 tests/ui_thread_channel_test.py   # 4.3.3 hotfix: no query to the screensaver on the home's UI thread (the TCL remote froze)
python3 tests/ui_thread_44_test.py   # 4.4 (QA-6..QA-10, R1): the add-on, the home key, the adhan preview, the follows and the notices file off the UI thread
python3 tests/home_review2_test.py   # 4.4 review round 2: the kept settings copy, the tasks focus, the language guard, the page copy lock, the markets queue, the overlay notice token
python3 tests/home_review3_test.py   # 4.4 review round 3: «بطاقاتك»'s timers, the simple mode heard at once, the gear's arrows, the national card's part, the countdown's old words, the night photo's turn
python3 tests/black_video_test.py   # 4.4: no page of ours keeps working behind another app (the screensaver activity, every WebView owner, the page's hidden gate)
python3 tests/games_open_test.py   # 4.3.4: «الألعاب» opens a fresh «تلفزيونك» on its games (an open settings task came back instead)
python3 tests/hidden_apps_way_test.py   # 4.3.4: a way back to hidden apps (settings «التطبيقات المخفية»), the toast names it, the mode survives onResume
python3 tests/options_fit_test.py   # 4.3.4: the app options box is as wide as its words (they were cut off on a small tile)
python3 tests/update_rows_focus_test.py   # 4.3.4: a step down in «تحديث تلفزيوني» no longer skips «تحديث صفحة شاشة التوقف» (fullScroll moved the focus)
python3 tests/ok_hold_test.py   # 4.3.4: a settings rebuild while OK is held waits for the release (the first press was lost)
python3 tests/edit_keys_test.py   # the edit modes keep only the keys they use: a remote's app, colour, channel and maker keys go on
python3 tests/qa_434_test.py   # 4.3.4: the release gate's findings: the first clock draw from memory (QA-1), the reminder card read off the UI thread (QA-3), the favourites move keeps only its keys (QA-5), the review's F1/F2
python3 tests/beta_newest_test.py   # 4.3.4: «النسخ التجريبية» takes the newer of apk-beta and apk-latest (a beta user got no update again)
python3 tests/beta_confirm_test.py   # 4.3.4: a beta build asks «نسخة تجريبية» on the TV before anything is downloaded
python3 tests/webview_guard_test.py   # 4.3.5: no WebView on the TV: the home draws without its card, never a crash at start (a CVTE Android 9 black screen)
python3 tests/crash_loop_test.py   # 4.3.5 (R7): two crashes right after start open SafeActivity (the TV's own home one press away), never a black screen
python3 tests/safety_net_test.py   # R-713 to R-717: never a blank screen: every end of the home counts, a page that stopped is started again, the page that repairs by itself, a light home, ours rests
python3 tests/safe_look_test.py   # 4.4 the safe pages: one packed photo after the first picture, whatever fails leaves the colours, none after a light home fell; the row of 0, 3 and 40 apps; the D-pad
python3 tests/safe_stock_test.py   # 4.4 (step 100): «افتح الشاشة الأصلية» turns a stock home an earlier setup turned off back on (our key), else says the way by hand; never silent
python3 tests/api28_compile_test.py   # 4.3.5: the home compiles against Android 9 with every newer API behind a Build.VERSION check; the reports name the WebView
python3 tests/android5_api_test.py   # R-1260: the app (android/app) asks Android 5 and 6 for nothing they do not have (its minSdk is 21)
python3 tests/api26_compile_test.py   # 4.3.6: the home against Android 8.0 (its minSdk): every newer API behind a version check for 27 or newer (a Percee OTT box)
node tests/i18n_page_test.mjs   # dist/tv-en.html in a browser: left to right, no Arabic in its own words on any card
#
# English phase 3 (the home app): its new tests go right under this line
python3 tests/last_words_test.py   # 4.4: a text names the button by its own word, «no internet» only when there is none, plain words, one language on a page
python3 tests/i18n_home_test.py   # the home's words: none left behind, Arabic byte for byte (tests/i18n_home_cases.tsv), English with no Arabic, Dir, the Quran's names
#
# English phase 4 (the phone page): its new tests go right under this line
python3 tests/i18n_phone_test.py   # phone/index.en.html: generated by src/phone_en.py and current, under 64 KB, no Arabic of its own; the link; PhoneHost serves «اللغة»
node tests/i18n_phone_test.mjs   # phone/index.en.html in a browser: left to right, English on every tab, the link both ways; docs/shots/phone-en.png
#
# «الألعاب» (docs/QUIZ.md, docs/GAMES-KIT.md, docs/GAMES-DATA.md): each game's session adds its own test right under this block's last line
python3 tests/quiz_test.py   # «الأسرع»: the room, the picking, the server and the bank on a plain JVM, and the TV side's pins
FONTS="$PWD/assets/fonts" node tests/quiz_phone.test.mjs   # «الأسرع»: the phone page at 360 px in a browser
node tests/phone_bars.test.mjs   # R-1305: every phone page is one colour with the phone's own bars, in every state
node tests/home_phone_page.test.mjs   # «أرقام البيت» on the phone pages: the known people, a new person, a guest
node tests/quiz_e2e.test.mjs   # «الأسرع»: two phones against the real room and server on the loopback
node tests/quiz_crowd.test.mjs   # «الأسرع» with twelve real browsers at once, five of them from outside when the website's relay is beside this repo
python3 tests/quran_questions_test.py   # R-1212: the questions of the surahs' order against the app's own list of them
python3 tests/games_data_test.py   # the games' data: the forms, the limits, the bundled starters
python3 tests/howto_test.py   # «طريقة اللعب»: the small «!» on a start screen and the panel behind it, the texts of the 19 games (rules on a plain JVM, the three places a text lives, the Android side by its source)
python3 tests/games_kit_test.py   # the games' kit, the registry and the list, «خمس خانات» and «الكلمة المفقودة» (their rules on a plain JVM)
python3 tests/games_plan_test.py   # the last points of the games' plan: one point, no clock, characters by the remote, sounds, plain lines (R-925 to R-931)
python3 tests/games_fixes_test.py   # the tester's ten game bugs of build 629: the tile and setup words, «ابدأ», the Domino backs, the hex letters, «بدون كلام»'s cover, «ه» and the letter names, «خمّن الكلمة», the how-to, the room page, the setup rows
python3 tests/games_last_test.py   # the last faults of the games before 4.4 (R-798, R-799, R-831 to R-835): the packs and the how-to in the games' look, the phones' language, one chosen button, whole names, the setup's two buttons, Back on the end page, the stones of a hand
python3 tests/games_moves_test.py   # a setup page keeps every size and place between «ريموت واحد» and «جوالات», only the numbers that can be chosen, and the games' page glides from one game to the next (R-1052 to R-1054)
python3 tests/counts_test.py   # «إحصائية الاستخدام»: sums only, one place that sends, once a day, the switch asked everywhere
python3 tests/touch_test.py   # a finger or a mouse where only the remote's keys worked; nothing new takes the focus
python3 tests/game_sounds_test.py   # the games' sounds: small files, each one's source written down, the switch, and never over the Quran, the radio or the adhan
python3 tests/game_people_test.py   # the games' new look: one list of 20 characters for the TV and the phone, the drawings, the simple look's switch, how many play each game, what keeps a weak TV safe
python3 tests/games_fair_test.py   # three reviews of the games before beta 3 (R-1600 to R-1612): pictures let go, typed numbers, first press, times of the fastest, answers on the way at the reveal, the way to play
python3 tests/games_flow_test.py   # the phone / no-phone flow: one mode row on the game's page, no phones filter, the room as one block, the way out to the remote
python3 tests/glyph_centre_shots.py   # every letter in the middle of its tile: GlyphCentre on a JVM, the ink measuring on drawn images, the glyph views in the word game and «خمس خانات» (CI also measures real shots)
python3 tests/letters_test.py   # a letter alone in a box stands in the middle by its ink (R-1185, R-1186): the apps' own InkText draws every letter, at two letter sizes and two screens
python3 tests/tv750_test.py   # what the real TV showed on build 750 (R-1205 to R-1208)
node tests/letters.test.mjs   # the same on the TV page and the phones' pages, measured from pictures (R-1187)
python3 tests/remote_modes_test.py   # «اللعب بالريموت بس»: the question games in turns, «على الظهر», «واحد يكذب» by hands: the rules on a JVM and the wiring by source
python3 tests/reciter_test.py   # «من القارئ؟»: its table of verses, the rules on phones and in turns on one remote, the clips' store against a small server, and the respect rules by source (docs/GAMES-QURAN.md)
python3 tests/who_said_test.py   # «من قالها؟»: the bundled bank whole, how each kind is asked, never the same question before the others, the four places, and the respect rules by source (docs/GAMES-WHO-SAID.md)
python3 tests/play_pick_test.py   # 4.4 «وش نلعب؟»: which game suits the people in the room (the rule and the games' facts run as they are), its box in the row and its page
python3 tests/small_reads_test.py   # R-1688: a volume key during the count, a notice of two sentences, a phone back while the rules are open
python3 tests/penalty_test.py   # «ركلات الترجيح»: the rules on a JVM; a phone that reads every message of the real room learns nothing of a choice before both are ready; what moves and what is hidden
python3 tests/play_modes_test.py   # the owner's rule of 1 Dec 2026: every game on phones, «نلعب بالريموت» only for a game with a remote way, a secret on its player's own phone only (docs/games/PLAY-MODES.md)
python3 tests/switch_points_test.py   # R-920 to R-924: the points, names and place in the round stay when a game goes from the phones to one remote or back, in all 18 games
python3 tests/home_people_test.py   # «أرقام البيت»: the people of the home and their numbers: percent, runs, a new name, a double, a guest, from zero, the rooms; off by default, nothing leaves the TV
python3 tests/domino_test.py   # «دومينو»: the rules and the computer players on a plain JVM, whole games from seeds (docs/DOMINO.md)
#
python3 tests/tvports_test.py   # BETA LG/Samsung packages: manifests, files, sizes (docs/LG-SAMSUNG.md)
python3 tests/games_board_test.py   # «خلية الحروف» and «خمّن الكلمة»: both engines on a plain JVM against the bundled data
node tests/prayer_crosscheck_page.mjs
node tests/asr_hanafi_page.mjs
node tests/prayer_crosscheck_world_page.mjs
node tests/hijri_crosscheck_page.mjs
node tests/page.test.mjs
node tests/old_webview_page.test.mjs   # 4.4 Android 8 to 10: the page without AbortController, inset-inline, clamp and a right Hijri Intl; a failed load asked again soon
node tests/saver_opening.test.mjs   # R-757: the page's side of the opening, and the clock's place (OpenClock) against the page's own
node tests/saver_memory.test.mjs   # R-942: a night of the screensaver's page in seconds: no node, listener, timer or formatter more after the first hour
node tests/saver_net_page.test.mjs   # R-721: does the page live, what the app asks it every few seconds
node tests/mkbar_push.test.mjs   # 4.4 beta 4: «شريط الأسواق» on or off reaches the running page
node tests/clock_off.test.mjs   # 4.4 beta 4: a TV clock far off: «ساعة التلفزيون غير مضبوطة» instead of a wrong date
node tests/photo_log.test.mjs   # 4.4 beta 4: a photo that does not load is said, and a bundled one that loads stands in
node tests/photo_old_engine.test.mjs   # reports 841/845: without `inset` (WebView 80-86) the photo still covers the screen, a pack's shows, never under a black layer
node tests/lite_cpu.test.mjs   # 4.4 beta 4: «الوضع الخفيف» stays light (no animation, under 2 % main thread)
node tests/fb_focus.test.mjs   # 4.4 beta 4: the football widgets' focus is a scale and a shadow
node tests/pack_fallback.test.mjs   # 4.4 beta 3: a pack or «صوري» photo that does not load never leaves the screensaver black (a bundled photo shows)
node tests/tafsir.test.mjs   # «التفسير الميسر» (#tafsir=1): every verse of the deck has its tafsir, whole, in pages of three lines at most, never «…»
node tests/saver_designs.test.mjs   # 4.4 the screensaver's designs (the owner approved them): each shows what it should; a prayer's name and time never touch
node tests/night_pics_page.test.mjs   # 4.4 «صور ليلية» on the page: Isha, Fajr, the first frame, never with the dimming
node tests/clear_first.test.mjs   # R-1030: a card of the home is clear from the page's first byte, never a dark box on a slow TV
node tests/screen_fit_page.test.mjs   # 4.4 the page of a TV that says twice its density: every box where the usual TV has it
node tests/lone_card_fit.test.mjs   # 4.4 the owner: a lone card on the launcher is fitted to its box, never a row cut at the bottom
node tests/saver_depth.test.mjs   # 4.4 «نظيفة» with depth on the screensaver: the photo's own cut-out, never off its pixels, never over unreadable digits
node tests/quran_letters.test.mjs   # R-1731, R-1732: the same in a real browser, on the phone's page and the TV's
node tests/verse_hadith.test.mjs   # 4.4 «آية» and «حديث» at once: the hadith card beside the verse card, each its own
node tests/strip_steady.test.mjs   # 4.4 the screensaver's bottom strip stays put as the slot turns (games, scores, weather, markets)
node tests/sources_rule.test.mjs   # 4.4 the owner's rule: a source on a card is a tiny dim line at most (60%, half the light), never a provider named elsewhere
node tests/cards_batch3.test.mjs   # 4.4 card review batch 3 (12 adhkar, 13 tasks, 14 now playing, 16 year, 17 today, 18 shows): new look by default, the old one with «الشكل السابق»
node tests/tafsir_short.test.mjs   # 4.4 the tafsir card short: the Muyassar whole, «التفسير الميسر، صفحة N» under it, the pages stored per verse
node tests/football_look.test.mjs   # R-952 the matches pages' look and keys: no line, ring or pill on any screen in any look, a solid readable focus, nothing cut, no dead end; the goals' file
node tests/glass_align.test.mjs   # R-1424 the matches' cards measured in px in the three levels of glass, Arabic and English, 1080p and 720p: edges, gaps, crests, names, columns, and the glass on its card
node tests/glass_words.test.mjs   # R-1422 every word of every kind of card on the person's own glass at its brightest, by day and at night, Arabic and English: 4.5 to 1
node tests/sport_page.test.mjs   # R-1090 to R-1095 «الملعب»: the football home as the picture: the team's game, live, the table, the quiet states; 4.3's home as it was
node tests/dots.test.mjs   # R-1130 to R-1134 one card that turns through several things: the dots of the cards, the strips, the tafsir and the adhkar; an older app sees none
node tests/control_match.test.mjs   # R-1072 the control centre's match block: the next game, the live score, a game on another day, none
node tests/football_page.test.mjs   # the football home's widgets and «المباريات» in a browser, on fixed games
node tests/sports_cards.test.mjs   # 4.4 «الرياضة»: the sports cards (dist/sports.js) on the home, the couch row and the screensaver, the takeover, only the page's own build
node tests/many_follows.test.mjs   # 4.4 40 clubs and 24 leagues in the page: the extra ones asked every 2nd load, files 4 at a time, the bar built once a minute, the warning's two OKs, «فرقي» at 720p
node tests/sports_hist.test.mjs   # 4.4 the league page's table from the archive first (TheSportsDB's after it, a plain line when neither), the club page's all-time meetings
node tests/football_truth.test.mjs   # R-957 to R-965 the football pages say nothing false: a knockout's round by its name, a game left half way has no result, hours not set yet, the NBA's part table, a club's last title from every competition
node tests/club_page.test.mjs   # 4.4 beta 5 the club page (mockup 6): tabs, its place and latest title, the last five as tiles, the next game, the table round it; nothing the files do not say
node tests/season_schedule.test.mjs   # 4.4 the season's schedule: every round of a league, past seasons, a club's months, the clubs' grid, cups (R-911 to R-915)
node tests/league_table.test.mjs   # 4.4 beta 5 the league's full table (phase a): movement, zones, form styles, focused mode, live toggle, sizes at 720p and 540p
node tests/honours.test.mjs   # 4.5 the league page's seasons, «الأبطال», «الهدّافون» with their source, the club page's titles (docs/HONOURS-STUDY.md)
node tests/sport_tops.test.mjs   # «رياضي»: SPORTS.tops(n), the top of every followed league from the files the TV has, never invented
node tests/matches_archive.test.mjs   # «المباريات» with the match archive (data-archive): every followed team, yesterday's results, a club, a league, the chooser
node tests/add_lag.test.mjs   # 4.4 beta 2: the page's chooser of 800 leagues draws round the focus; the club search draws once the typing rests
node tests/phone_page.test.mjs
node tests/phone_watch.test.mjs   # 4.5 «وقت المشاهدة»: its small page on the phone (/w), what it sends to /api/watch and what it says, the PIN, both languages
node tests/sync_cards.test.mjs   # «توحيد المظهر» on the page: the cards in the material's fill, line and ink, readable on a light look
node tests/guests_page.test.mjs   # 4.5 «وضع الضيوف»: the pages opened with a stripped address draw nothing of the family
node tests/guests_phone.test.mjs   # 4.5 «وضع الضيوف»: the phone's page for it: the Wi-Fi goes once and nothing of it stays or comes back, the PIN, both languages
node tests/maghrib_page.test.mjs   # 4.5 «قبل المغرب» on the screensaver: its line in the last ten minutes before Maghrib only
node tests/friday_place.test.mjs   # 4.5: where a photo was taken, one small line over nothing else; Friday's line in the adhkar card, from Fajr to Maghrib only
node tests/khatma_card.test.mjs   # 4.5 «ختمة البيت», the card: the counted words, the ring of thirty, names of every kind, a goal gone by never said, every look, Arabic and English
WEBFONTS="$([ ! -f assets/fonts/Thmanyah-Regular.woff2 ] || echo "$PWD/assets/fonts")" node tests/islam_look.test.mjs   # 4.4 «إسلامي» on the home: every day's ayah whole on one line, the cards of one height, after Isha comes Fajr, no city, no khatma, English, 720p
node tests/guests_doors.test.mjs   # R-813: with guests in the house the pages of the backup and of «صوري» say one kind line on a phone that is connected already
node tests/show_phone.test.mjs   # 4.4 «اعرضها على التلفزيون», the phone's page: asked once, small on the phone, the first at once, next and the end, both languages; the day of a photo and nothing else of it
node tests/khatma_phone.test.mjs   # 4.5 «ختمة البيت», the phone's page: taking, marking and undoing by one press, a part someone was faster to, the TV off, a small phone, both languages
node tests/adhan_phone.test.mjs   # its page on the phone: asked once on the TV, a change and back, a recording cut on the phone, small pieces from outside, both languages
node tests/countdown_card.test.mjs   # 4.5 «العدّ التنازلي»: the salary and «حساب المواطن» with their weekend rule, several days at once, the nearest one big with its thin line
node tests/couch_form.test.mjs   # 4.4 «كنبة»: every card in the one low form (#couch=1), nothing cut, Arabic and English
node tests/hands.test.mjs   # 4.4 «شكل الساعة: عقارب»: the dial in every minute of the day, both digits, every size and design; nothing extra on a weak TV
python3 tests/hands_test.py   # 4.4 «شكل الساعة: عقارب» on «كنبة»: HandsPlan's words, angles and gold bead, the same dial as the page's
node tests/hero_form.test.mjs   # 4.4 «tvOS»: every card in the one large form (#hero=1), its turns, nothing cut, Arabic and English
node tests/couch_row.test.mjs   # 4.4 the page: «كنبة» (#row=1, the cards in one strip above the tray) and «مربعات» (today's prayers as boxes in a row, the next one lit with its countdown)
node tests/tvos_row.test.mjs   # 4.4 beta 2 «tvOS»: the page's old glass row (a home not updated yet): two cards wide, four days, rowOverflow
node tests/card_title.test.mjs   # 4.4 the owner: a home card's title clear of its rounded corner and the rule, at the start, in every style and layout
node tests/photo_mask_page.test.mjs   # 4.4 the phone page «صوري»: a photo with its mask, checked on the phone, previewed, sent after the photo; the page's own CSP
node tests/photo_full_page.test.mjs   # report 842 (R-560): «صوري» full from the phone says the number (a count, not the space), keeps the ones that arrived, shows the list again
node tests/phone_pin_pages.test.mjs   # R-788: «صوري» and «صوتياتي» on the phone ask for the family PIN before a delete or a sound's use, Arabic and English
node tests/reminder_page.test.mjs   # the screensaver's reminder card: its time, «الآن», «تم», the snooze, the keys, the adhan, English
node tests/new_day_page.test.mjs   # R-767: the TV's date put right while the screensaver is on gives that day's prayer times at once; one retry waits, not a pile
node tests/tvports_page.test.mjs   # the packaged page with simulated webOS and Tizen keys
node tests/howto_phone.test.mjs   # «طريقة اللعب» on the phones: the small «!», its three moving steps, the whole rules, gone when the question comes or the TV has no such file
node tests/howto_pages.test.mjs   # the same panel for every game and every kind of the engine, picture by picture, ar + en: one size and place, nothing cut, no sentence mark on the wrong side
node tests/penalty_phone_page.test.mjs   # «ركلات الترجيح» on the phone: the goal card in a browser against the real room, small phones, 200% text, both languages, and an older page's plain buttons
node tests/game_phone_page.test.mjs   # The party games' phone page (assets/quiz/game.html) in a real browser against the REAL room and server (tests/
python3 tests/game_bundle_test.py   # the games' bundled data and its checks
python3 tests/game_packs_test.py   # the games' packs
python3 tests/link_rules_test.py   # «الكلمة المخفية»: rules, clues, fingers, captains, words
FONTS="$PWD/assets/fonts" node tests/link_phone_page.test.mjs   # its captain's and team's phones against the real room
python3 tests/new_games_test.py   # the new games' rules and screens
python3 tests/emoji_game_test.py   # the emoji game: levels, choices, languages, old TVs
python3 tests/pair_games_test.py   # the forms for two people
python3 tests/game_engine_test.py   # the games engine and its remote release switch (docs/GAME-ENGINE.md, docs/GAMES-RELEASE.md)
python3 tests/saver_review44_test.py   # 4.4 review fixes in the screensaver app (F12-F15)
python3 tests/saver_once_test.py   # R-790: the screensaver's page is built once at a start
python3 tests/saver_gate_test.py   # 4.4 review: a settings change during the page start is kept and looked at again (F1)
python3 tests/saver_prayerfix_test.py   # 4.4 review: the late prayer correction reaches a running dream (F2)
python3 tests/saver_kids_keep_test.py   # 4.4 review: the kids copy keeps its last real answer (F3)
#
python3 tests/keep_settle_test.py   # R-380 protected features stay on across the restarts (keep.sh marks settle.sh, keep once more after the last restart)
python3 tests/doctor_offer_test.py
python3 tests/boot_goasync_test.py
# 4.4 the PC-side setup fixes (R-363 to R-380): one test per fix
python3 tests/share_decode_test.py   # R-363 share.py reads the TV as UTF-8 (Windows)
python3 tests/sigpipe_test.py   # R-364 no exit 141 from an early reader in a pipefail pipeline
python3 tests/check_home_slow_test.py   # R-365 check-home.sh waits up to 30 s and tries once more
python3 tests/curl_5xx_test.py   # R-366 a 5xx download is tried again
python3 tests/extras_stream_retry_test.py   # R-367 SmartTube: a longer stream, once more, «not installed»
python3 tests/role_sdk_test.py   # R-368 no cmd role before Android 10
python3 tests/measure_fallback_test.py   # R-369 free RAM from /proc/meminfo, «not measured» with the cause
python3 tests/shot_empty_test.py   # R-370 an empty screenshot taken again; the small copy without Pillow
python3 tests/standby_wake_test.py   # R-371 WAKEUP after a restart, «press Power»
python3 tests/pip_wheels_test.py   # R-372 cryptography with wheels, --prefer-binary
python3 tests/home_skip_line_test.py   # R-373 the report's «Home switch: skipped» rewritten
python3 tests/home_keep_test.py          # R-560 a TV of home-keep.txt keeps its own home; R-1034 the TCL Percee OTT box is not one any more
python3 tests/dead_remote_test.py   # 4.4: the remote must never stay dead
python3 tests/home_storm_test.py
python3 tests/home_trial_test.py
python3 tests/home_trust_test.py
python3 tests/install_trust_test.py
python3 tests/tv_time_limit_test.py
python3 tests/diag_remote_test.py        # R-560 diag-remote.sh reads only (Home switched and given back), previews one problem report
python3 tests/props_retry_test.py   # R-374 empty properties read again
python3 tests/old_android_test.py   # R-376 Android older than 8 stops at the precheck
python3 tests/find_team_alias_test.py   # R-377 club nicknames and abbreviations
python3 tests/dock_order_test.py   # R-378 the favourites: the first on the right
python3 tests/tvs_doc_test.py   # R-379 TVs with no ADB in their menus
python3 tests/all_apps_home_test.py
python3 tests/boot_aware_test.py
python3 tests/boot_recheck_test.py
python3 tests/long_press_test.py
python3 tests/receiver_heal_test.py
python3 tests/side_cards_scroll_test.py   # R-510: the side cards leave with the first screen (they lay over the scrolled all-apps grid)
# «regressions» (docs/dev/REGRESSIONS.md): the gate's own tests, and any guard of the register this file does not run by name above
python3 tests/regressions/run.py --rest
python3 tests/home_caller_test.py   # R-412: each HOME start of our home logs the kind of app that asked (diagnosis for a TCL A11 settings option)
python3 tests/prefs_migration_test.py   # R-411: every preference key 4.3.6 wrote is still read by 4.4 with its type, and none is newly removed
python3 tests/boot_home_test.py   # R-410: «ابدأ بالرئيسية بعد التشغيل»: our home in front after a boot, on by default on Changhong and Skyworth only
python3 tests/wizard_home_test.py   # R-409: the setup wizard keeps Home: the add-on's Home key catch on by default, said plainly in the result and the report
python3 tests/taught_keys_test.py   # R-580: «علّم زر»: any button of any remote
python3 tests/key_filter_rule_test.py   # R-581: a key filter only on a TV of the list (KeyFilterRule, asked by every path)
python3 tests/pin_watch_test.py   # R-582: a locked app that came to the front past our home asks the family PIN; no loop
python3 tests/key_filter_switch_test.py   # R-408: «فلتر أزرار الريموت»: dock.sh key-filter off and the add-on never filters the remote's keys (a key remapper)
python3 tests/settings_low_ram_test.py   # R-407: a weak TV whose stock home is off: its Settings key opens Android's settings over other apps
python3 tests/app_keys_default_test.py   # R-406: TCL's YouTube, Netflix, Prime buttons and a Xiaomi Google TV's YouTube open their own app from the add-on
python3 tests/xiaomi_home_catch_test.py   # R-405: the Home catch back on the Xiaomi Google TVs of docs/TVS.md only; R-310 for every other Xiaomi
python3 tests/voice_keys_test.py   # R-404: SEARCH, ASSIST and VOICE_ASSIST go to Android untouched (the home after the adhan and a reminder, the add-on first)
python3 tests/problem_report_test.py   # a setup's trouble, sent after a yes (docs/PROBLEM-REPORTS.md)
python3 tests/role_boot_test.py   # R-401: the HOME role read again at boot and logged; given back once, else the home says so once
python3 tests/home_stays_test.py   # R-1440 to R-1443: Home was ours and is not: said once with one button; 4.3.8 TVs; evenings without a key; the reports
python3 tests/door_saves_test.py   # R-1402, R-1403: the last door never puts an older file over a newer one, and nobody waits longer for it
python3 tests/no_stock_home_test.py   # R-1444 to R-1446: no home but ours is left; a TV that takes Home at its start; the report's line
python3 tests/city_keep_test.py   # R-403: the city is committed and kept; a settings file without a city gets it back (a TCL A11 power cycle)
python3 tests/perf_snapshot_test.py   # 4.4 speed 1: one cold-start picture per state and 10 minutes, not one per app opened
python3 tests/perf_first_build_test.py   # 4.4 speed 2: a cold start builds the apps row once
python3 tests/perf_focus_test.py   # 4.4 speed 3: a key along the favourites starts nothing that nobody sees
python3 tests/perf_saver_snapshot_test.py   # 4.4 speed 5: the screensaver makes one picture of itself for a start
python3 tests/perf_config_once_test.py   # 4.4 speed 6: a return asks the screensaver for its settings once, and a change shows at once
python3 tests/perf_ask_once_test.py   # 4.4 speed 7: the minute tick does not ask the package manager the same things each minute
python3 tests/perf_frost_test.py   # 4.4 speed 8: an idle home does not draw the frost behind its cards every 20 seconds
python3 tests/perf_settings_test.py   # 4.4 speed 9: the settings build their list once for the late answers, and tell the home only what changed
python3 tests/measure_speed_test.py   # 4.4: measure.sh gives the home's start, return and frames, so every TV has a before and an after
node tests/quiz_answer_refused.test.mjs   # R-1483: an answer the TV did not take is not said to be saved, and can be pressed again
python3 tests/stray_keys_test.py   # R-1482: a call key nobody used ended the app on Android 12 and later; the rule and its place in every window of both apps
python3 tests/focus_loop_test.py   # 4.4 Android 8.0: a focus chain that goes round froze the home (its own FocusFinder run here); the guard in both apps
python3 tests/idle_keep_test.py   # R-400: the idle delay the person chose goes back at boot when the firmware reset it to «never» (Skyworth A11)
python3 tests/ads_test.py   # 4.4 the two ads (docs/ADS.md): who sees them, one switch each, the remote, no movement while the Quran plays, no network
python3 tests/outside_room_test.py   # «جوالات من برا البيت بعد»: off for every room, a guest from outside, never with kids mode or the lock
python3 tests/home_round_test.py
node tests/play_page.test.mjs   # urtv.tv/play in real browsers against a real party room through the relay (60 ms); SKIP without the website's folder
node tests/relay_link.test.mjs   # 4.5 the games by phone from any network (docs/LINK.md): the encrypted link against a pretend relay
python3 tests/link_door_test.py   # 4.5 the door at home for a linked phone (R-1932, R-1933): who may ask to be linked, when and how often; what is announced, only while it is switched on
node tests/linked.test.mjs   # a phone joined by the site: the real LinkedPhones on a JVM, the relay and the phone's script
node tests/support_test.mjs   # 4.5 the supporter card (docs/SUPPORT.md): off until the site is online, and only a signed yes for this TV counts
python3 tests/tv745_test.py   # 4.4 the faults seen on the real TV with build 745 (R-1160 to R-1173)
node tests/turning_height.test.mjs   # 4.4 the turning place keeps its height, nothing on the page moves
python3 tests/iftar_test.py   # 4.5 «رمضان في البيت»: when the iftar's screen is up and what it counts, the cannon's rule, and the adhan that always comes
python3 tests/one_calendar_test.py   # 4.5: the answer to «العيد بكرة؟» decides the day for the iftar's evening, its cannon, the khatma's goal and the date line, the home's rule and the page's side by side
python3 tests/over_home_test.py   # 4.5: one full page at a time over the home: the children's moon, the guests, the iftar, the school morning, the Eid's greeting; what opens by itself waits, Home from another app closes nothing
python3 tests/iftar_khatma_test.py   # 4.5: the iftar's third box: the next part of the family's khatma nobody has read, or the day's part; OK opens the right page, off the UI thread
python3 tests/page_photo_test.py   # 4.5: a photo behind every new page, clearly there, and every word on it at 4.5 to 1 over photos we ship, in every look; the khatma's page wide and calm
python3 tests/plain_words_test.py   # 4.5: lines that were read one way and meant another: the countdown in English, the way to the phone's code, a free juz, who «we» is, one name for one thing
node tests/iftar_page.test.mjs   # 4.5: the same rule and screen on the screensaver, second by second
python3 tests/phone_tv_side_test.py   # R-1895: the TV's name and home address on the page of the allowed phones: only shown, not for guests or children; no new door, no word on the network
python3 tests/videos_test.py   # 4.4 «مقترحات» (R-1890, R-1891): six videos of our own list; off until chosen, no row and no button without a list, a bad list keeps the last good one, nothing plays here and nothing is counted
python3 tests/school_rule_test.py   # 4.5 «صباح المدرسة»: when the page is up, the days without school, the words and the weather's one word; off until chosen, no wrong day, whose words they are
node tests/school_page.test.mjs   # 4.5: the same page on the screensaver, minute by minute, and its keys
python3 tests/iftar_cannon_test.py   # 4.5 «مدفع الإفطار»: the sound measured, and the service around it
python3 tests/sit_size_test.py   # 4.4 «مكان جلوسك»: one size setting by how far the person sits; «المعتاد» is the old size to the pixel, nothing is cut at the largest
node tests/our_letters.test.mjs   # R-1368: the TV's page in its rare states, what the browser really draws
node tests/sit_size.test.mjs   # 4.4 «مكان جلوسك» on the page: every design at each place, both languages, 1080 and 720
python3 tests/calm_icon_test.py   # 4.4 «ألوان الأيقونات»: each app's own mark in one calm colour, off until chosen, a person's own picture never touched
python3 tests/liquid_glass_test.py   # R-1420..R-1423 «زجاج البطاقات»: the three levels of the cards' glass, read over any photo, made once, one setting for every look
python3 tests/card_glass_test.py   # R-1387 R-1388: the glass reads its photo once, on its own worker, and trimming lets the picture go
python3 tests/tv_clean_test.py   # R-1540..R-1549 R-1680..R-1683 «تنظيف التلفزيون»: only what was read is said, what is never closed, off until chosen, no promise of speed
python3 tests/small_points45_test.py   # R-1768 R-1769: a broken answer keeps the next match, a clock that went back holds up no update check and no alarm, a slow TV's screen in «شاشتك» still comes
python3 tests/slow_net_test.py   # R-1650 R-1653..R-1656: ten minutes of a station and a surah over 26 kinds of line, by the app's own rules: wait and fill first, then steady
python3 tests/radio_join_test.py   # R-1651 R-1652: a station's cut connection made again under the player, against a real slow server on this machine, no frame lost or doubled
python3 tests/last_faults_test.py   # R-1703 R-1704 R-1706 R-1707 R-1708: a second reading on 30 Dec: the waiting reminder, a missing file, an unanswered question about the home, two small lines
