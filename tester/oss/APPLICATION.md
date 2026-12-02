# Claude for Open Source: application, UrTV (2 Dec 2026)
Personal fields (first name, last name, email): take them from the owner's signed-in Claude account (claude.ai → Settings). Repo: tshi-dev/UrTV.

## Tell us about the project's reach and impact
UrTV is a free, open-source (MIT) Arabic-first home screen and screensaver for Android TV and Google TV, made for families in Saudi Arabia, the Gulf and the wider Arab world. The stock Google TV home is ad-heavy, English-first and has nothing for daily Arab life. UrTV is the open, ad-free, Arabic-first alternative.

What a household gets on the TV, with no account and no tracking:
- Prayer times and the adhan for any city (offline city database, every calculation method), duas and reminders, and a Quran recitation and radio player that pauses other apps only during the adhan.
- Arabic football: the Saudi Pro League and 20+ leagues, live scores, full league tables and club pages, built on an open match archive of about 28,000 games that we collect and publish ourselves.
- Family games played on the TV with the remote or with phones as controllers, backed by a fact-checked Arabic question bank.
- Markets, weather, Hijri dates and a calm photo screensaver of Saudi landscapes; settings backup and restore through the phone.
- Setup with no computer: the TV configures itself, and a rescue app restores it in one step.

Reach in about six weeks (the repo was created on 2026-10-19; all public on GitHub):
- 271 stars and 97 forks.
- 32 releases and about 16,900 counted APK downloads (an undercount: rolling release assets are re-uploaded on every build, which resets GitHub's counter, and most installs come through a Downloader short code on the TV).
- 800+ anonymous setup reports from real TVs (TCL, Xiaomi, Sony, Skyworth, Changhong, Sharp and others; Android 8 to 14), analysed nightly to fix device-specific problems.
- 32 pull requests from outside contributors; contributors are credited in the product.
- About 70 issues, mostly in Arabic, answered within a day.
- «فحص تلفزيونك» (tshi-dev/urtv-doctor): a new open-source diagnosis app (under 400 KB) that people run on their TV and that, with consent, sends an anonymous report so we can fix why a launcher does not stay as the home on a given TV. Launched publicly this week.
- A public data repo (tshi-dev/urtv-data), kept fresh by GitHub Actions: the match archive, station health, prayer corrections and the Saudi school calendar, reusable by other Arabic projects.

Related work by the same author:
- UrTV Player (tshi-dev/UrTV-Player): an open IPTV and media player for Android TV, with in-app updates and a remote-first, right-to-left interface.
- Waraq / ورق (https://www.pwaraq.com/): an open-source PDF studio built for Arabic: edit, sign, organize, redact and fill Arabic and English PDFs, and OCR Arabic scans, all on the user's device.

## How will you use the subscription for your project?
UrTV is maintained by one person, with Claude agents doing most of the engineering, review and testing in parallel sessions (build, design, data, release, a reviewer that runs the full test suite on every change, and a tester agent that drives a real TV). The subscription would fund that capacity directly:
1. Reliability on real TVs: weak 2 GB TVs are the typical user; the tester agent measures memory, boot and remote responsiveness on a physical TV and the fixes ship behind tests.
2. Quality gates: a large test suite, a measured layout check (alignment, text never cut at large font sizes), a stable and a beta channel; every change is reviewed before it reaches families.
3. Listening to users: the diagnosis app, the setup reports and daily issue triage, so problems on a specific TV brand are found and fixed quickly.
4. Contributors: reviewing and crediting community pull requests, Arabic and English contributor docs.
5. Open data and content: the football archive, prayer and calendar data, a fact-checked Arabic question bank, and Quran text and tafsir from licensed sources only.

## Other info
MIT licence. No ads, no analytics, no accounts. Setup and diagnosis reports carry only an allow-listed set of technical lines, and only with consent. Arabic first, full English. Related: tshi-dev/urtv-doctor, tshi-dev/UrTV-Player, tshi-dev/urtv-data, and Waraq.
