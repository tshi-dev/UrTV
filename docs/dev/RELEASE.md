# The release checklist

The owner's rule (17 Nov 2026, after 4.3.4): **every new update is validated so nothing comes back.** Nothing reaches `master` (and so
`apk-latest`, which every installed TV updates from) until all six steps hold, **in this order, on the exact commit that will be merged**.
The release branch is `test/<version>-…` (a push to `work/**` also starts `stations-check` and `league-catalogue`, which write live data);
its tip sha is «the sha» below. A change after a step starts the steps again from step 1 (step 3
only for the changed files, see «A fix after the review»). The review file and the games' lines of step 5 are commits too: the last run of
steps 1 and 2 is on the sha that holds them, and **both are green on exactly that sha before master moves**.

**Why before, not after:** the page does not wait for the APKs. A TV with 4.3.8 (and any later one with «التحديث التلقائي» on) fetches
`master/dist/tv.html` or `tv-en.html` by itself (`Updater.URL_PAGE`, `PhotoCache.REPO`), so the new page reaches it the moment master moves,
also when a gate then fails and no APK comes out. So the page of a release must work inside the app of the release before it: what that app has
no switch for is not shown there (`APP44` in src/template.html; `tests/sports_cards.test.mjs`). The apps follow about 90 minutes later, when
the checks on master are through; push nothing else to master in that time.

| # | Step | Who | Evidence | Stops the release when |
|---|---|---|---|---|
| 1 | **Checks green on the sha** | CI | `checks.yml` on the release branch: `tests/run.sh` (about 90 min on GitHub) | any failure |
| 2 | **Regressions group green** | CI, or `bash tests/run.sh regressions` | `regressions.yml` run by hand on the branch (Actions → «Regressions gate» → ref = the sha; GitHub offers it only once the file is on master, so for 4.4 it is `ATTRIBUTION_STRICT=1 GAMES_RELEASE_STRICT=1 bash tests/run.sh regressions`, `python3 .github/tools/review_gate.py` and `python3 .github/tools/api_surface_diff.py` on a computer; **«release» ticked**: also `review_gate.py` and no ready game «pending», as the publish asks; these two stay red until steps 3 and 5 are in the sha): every guard of `docs/dev/REGRESSIONS.md`, the gate's rules, the API surface diff in the run's summary | a failed guard; a new UI-thread path to a cross-process call |
| 3 | **Independent review, no blocker/high open** | a fresh reviewer (below) | `docs/dev/reviews/<version>.md`, `python3 .github/tools/review_gate.py` PASS | a blocker or high finding open, or accepted without the owner |
| 4 | **Tester: RELEASE-SMOKE PASS** | the supervisor, through the tester | `tester/RELEASE-SMOKE.md` on the `apk-next` build of the sha, the report's S-01…S-19 lines | any FAIL |
| 5 | **Owner OK** | the owner | their «OK» on the summary (steps 1–4, the API diff's new lines, the review's counts), and per new game: its line in `tests/regressions/games_released.txt` moves from «pending» to the version | no OK; a ready game «pending» and not held back (GameRegistry.HELD, the release switch) stops the publish (`games_release_test.py`) |
| 6 | **master** | the supervisor | 1 and 2 (with «release») green on this exact sha, the services it needs are up (below); then merge the sha, nothing else; android.yml runs checks and the gate (with step 3's check) again before it publishes | the publish stops by itself if 1–3 fail on master |

CI enforces 1–3 on master by itself: `android.yml`'s `apk` job needs `checks` and `regressions` (with `release: true`, which runs
`review_gate.py`); `promote-beta.yml` runs the gate (without the review) on the commit the promoted build came from. Steps 4 and 5 are
people; they are what CI cannot see (a remote's latency on a TCL, a word cut on a 720p panel).

## Before master moves: the services the release talks to

- 4.4: `c.urtv.tv` (`/c`, `/a`, `/r`, `/s`: `urtv-counts/worker.js` with its `reports` table and `REPORT_LIMIT`) answers **before** the
  release and before `docs/share/` goes to GitHub Pages, with the owner's OK for that deploy. Until it answers 204 a TV keeps its report and tries again only when the setup's page is
  opened again, so nothing is lost, but nobody hears of a setup that failed.

## A gate fails after master moved

No APK is published, but the TVs already fetch the new page (above). Do not leave it so:

1. A flake (network, a runner): run the failed jobs of that same run again. Nothing else changes.
2. A real failure that cannot touch the page inside the old app: fix it on the release branch, steps 1 to 5 for the fix, merge again.
   A fix that touches none of `android.yml`'s paths (only `tests/`, `docs/`, `optimize/`, `.github/tools`) starts no build: then run «Build APKs»
   (`android.yml`) by hand on master.
3. The page itself is wrong, or the fix takes more than a few hours: tell the owner, and with their OK put the page of the last release back on
   master **with a stamp of now**. The old files as they were do not do: an app refuses a page whose stamp is older than its own
   (`PageStamp`; 4.3.8's page on its tag is older than the one in its APK), so the wrong page would stay on the TV. In a worktree of the last
   `v*` tag: `URTV_BUILD=$(date -u +%Y%m%d%H%M%S) python3 src/build.py`, then commit only its `dist/tv.html` and `dist/tv-en.html` and the parts of
   its code beside them (`dist/*.js`: an app from 4.5 on takes a page only together with its parts, all of one stamp, R-820) on master
   (`dist/` alone starts no APK build). TVs take it at their next check, within 6 hours of use. The fixed release needs a commit in `src/`
   later than that stamp, and its own `dist/` built after it, or the old page wins in the new app too.

Never move or delete `apk-latest`, a tag or a published file for this.

## The release is out and it is bad

Android never goes back to a lower build, so a TV that has the new apps is helped only by a higher one. In this order, each with the owner's OK:

1. **Stop new installs:** put the four assets of `apk-latest` back to the release before (`gh release upload apk-latest --clobber` with the APKs of
   its `v*` release and a `version.txt` with its build). TVs that have not updated stay where they are; nothing is deleted.
2. **The page, if it is the page:** the old one again with a stamp of now (above, point 3).
3. **A hotfix as a higher build:** steps 1 to 6 for the fix alone; about 90 minutes of checks on the branch and 90 on master.
4. **A TV that is stuck:** the rescue app by the code 8042301 in Downloader (docs/RESCUE.md).

## After the publish: the beta channel

A TV on «النسخ التجريبية» reads `apk-beta`. When `apk-latest` holds the release, the owner runs `promote-beta.yml` with source = `apk-latest`
and the build number of its `version.txt`, so those TVs get the same files and none stays on an older beta.

## Step 2 in detail: what the gate checks

- `tests/regressions/run.py`: every test file named in `docs/dev/REGRESSIONS.md` (one row per bug ever fixed) and the gate's own rules:
  - `ui_thread_ipc_test.py`: no new UI-thread path (a key, a click, onResume/onStart, a screen's receiver such as the minute tick) to a
    cross-process call or the disk, against `ui_thread_baseline.txt`;
  - `key_handlers_test.py`: every key handler can say «not mine»; one that takes every key is listed with a reason;
  - `keep_list_test.py`: no list we turn packages off with names a package of `optimize/lists/keep.txt`;
  - `no_bundled_packs_test.py`, `legacy_guards_test.py`, `tester_guards_test.py`, `release_gate_ci_test.py`, `regressions_index_test.py`.
- `.github/tools/api_surface_diff.py` against the previous `v*` tag: new permissions, providers, exported components, key handlers, the
  work in onResume/onStart, and the UI-thread paths. **It fails on a new UI-thread path to a cross-process call**; the rest is for the
  reviewer and the owner to read (step 5 quotes its new lines).

A new UI-thread path that is really needed gets a line in `ui_thread_baseline.txt` **with a reason written by the reviewer**, in the
release's review, never a bare copy of the printed line. The right answer is almost always to move the work off the UI thread.

## Step 3 in detail: the independent review

Before each release (and again for any fix made after it), a **fresh** reviewer reads the full diff since the last release tag. Fresh
means a new Claude Code session or a subagent that did not write the release: it gets the diff and this prompt, not the authors' summary.

Start it from the release branch with the prompt below (replace `<version>`, `<tag>` and `<sha>`): `<tag>` is the newest `v*` tag on
master (`git tag --merged origin/master --sort=-v:refname --list 'v*' | head -1`), `<sha>` the release branch's tip.

```
You review UrTV release <version> before it reaches every installed TV. Read AGENTS.md first. Do not edit the code, do not push, do not
comment on GitHub. Read the FULL diff: git diff <tag>..<sha> (all of it, file by file; git log <tag>..<sha> for the intent), and the
code around each change. Also run: python3 .github/tools/api_surface_diff.py --base <tag> and bash tests/run.sh regressions.
Look for: anything on the UI thread that can wait (a provider query, IPC, disk, network) on a key, onResume or the minute tick; a key
handler that takes keys it does not use; a setting whose default changed; a list that turns packages off; anything that can break a
setup in progress or an installed TV on update (signatures, providers, permissions, stored data read by the new code); updates (the
channel, version.txt, promote-beta); the guards in docs/dev/REGRESSIONS.md that the diff weakens or removes; tests skipped or loosened.
Write docs/dev/reviews/<version>.md from docs/dev/reviews/TEMPLATE.md: one heading per finding,
"### F<n> [blocker|high|medium|low] [open] <title>", with the file:line, the concrete failure (what a person sees, on which TV), and the
smallest fix. blocker = a TV can be bricked, lose its setup or its updates; high = a feature most people use breaks or the remote
freezes; medium = wrong on some TVs or some settings; low = polish. No finding is «No findings.». Report the counts.
```

Then `python3 .github/tools/review_gate.py <version>`. Findings are fixed on the release branch by its authors (not the reviewer); each
fixed finding becomes `[fixed]` with the commit, a finding the owner decides to ship becomes `[accepted]` with «accepted by the owner»
and their reason. A blocker or high finding is never accepted silently.

**A fix after the review:** the reviewer reads `git diff <reviewed sha>..<new sha>`, adds what it finds, and moves the `Range:` line's
end to the new sha. `review_gate.py` fails while app code changed after the reviewed sha.

## Step 4 in detail: the smoke test

`tester/RELEASE-SMOKE.md`: 15 minutes on a TCL with the `apk-next` build of the sha; every row of the register a person can see is under
one of its 19 checks. The supervisor sends it to the tester session and keeps the report with the review.

## The LESSONS rules (R1–R25)

The supervisor's LESSONS.md: 77 problems, 25 rules. A machine checks these, in the regressions group:

| Rule | Checked by |
|---|---|
| R1 nothing that waits on the UI thread (onCreate, onResume, the tick, keys; subprocesses too) | `ui_thread_ipc_test.py` |
| R3 a key handler gives back keys it does not use | `key_handlers_test.py`, `tests/edit_keys_test.py` |
| R4 no focus listener scrolls by itself | `lessons_test.py` |
| R5 menus fit (partly: the app options box, dialogs) | `tests/options_fit_test.py`, `tests/dialog_fit_test.py`; the rest is smoke S-03/S-06 at 720p |
| R9 target API 34; no accessibility service in the home | `lessons_test.py` |
| R10 every WebView 66 risk in the page's CSS has its fallback; ES2017; no letter-spacing on Arabic | `tests/webview66_test.py` (kept by `lessons_test.py`), `tests/check.py`, `tests/arabic_spacing_test.py` |
| R11 a missing beta falls back; the newer of beta and latest | `tests/beta_channel_test.py`, `tests/beta_newest_test.py` |
| R12 no clean-up list touches keep.txt or the core | `keep_list_test.py`, `lessons_test.py` |
| R14 no content pack in an APK | `no_bundled_packs_test.py` |
| R15 apk-latest keeps Latest and its stable names, rescue included | `lessons_test.py` |
| R16 only master and next publish; a local build is versionCode 1 | `lessons_test.py` |
| R17 pinned runners, actions, npm and pip | `lessons_test.py` |
| R18 tv.html under its budget; market names generated | `tests/check.py`, `tests/market_names_test.py` |
| R21 no Wi-Fi name, MAC, IP, serial or e-mail in tester/ and docs/ | `privacy_test.py` (a PIN or a recovery code cannot be told from a number: AGENTS.md) |

The rest are this checklist; the reviewer (step 3) and the supervisor confirm each in the review file under «Rules»:

- [ ] **R2** no silent no-op: a feature that needs something missing says so on screen and offers the fix; a failed read keeps the last real answer.
- [ ] **R5** every hidden or special item keeps a reachable way in; every new menu checked at 720p and the large font (5 % safe area, 8 px scale).
- [ ] **R6** Google TV home: the add-on's HOME_KEY catch and the window watch; one bring per press; never a stock home over another app (4.4).
- [ ] **R7** never without a home: a rescue path, a warning before uninstall, a journal outside the app's data.
- [ ] **R8** the setup never turns off the stock home or the wizard that holds the Wi-Fi or cast credentials; protected packages stay on; a skip with a note, not `!!`.
- [ ] **R13** Checks ran on every head that reaches next or master (a green «Build APKs» only means it compiled).
- [ ] **R19** parallel branches merged in one integration worktree, both sides kept in shared registries (run.sh, the register, keep.txt); check.py with the real fonts and every test before a push to next.
- [ ] **R20** no push to master, branch delete or GitHub reply without the owner (signed «— فريق UrTV»). Who a commit is by is checked by
  `tests/regressions/attribution_test.py` for every commit since the last release tag: no AI identity (Claude, Anthropic, a bot other than
  github-actions) as author or committer and no «Co-Authored-By: Claude», «Claude-Session:» or «Generated with» line; our own commits by
  tshi-dev, author and committer; a contributor keeps their own name, through a «Merge PR #N» commit by tshi-dev (honest credit). What
  came before the rules is in its ALLOW with a reason; history is never rewritten.
- [ ] **R22** no tester or person names in branch names; merged branches deleted.
- [ ] **R23** a session stopped by its usage limit left one line of state in STEP.md.
- [ ] **R24** spend: Sonnet workers, one fix round per batch, no polling.
- [ ] **R25** tester: the TV muted; never the owner's PIN or accounts; no reboot or factory step while the owner uses the TV.

## When a bug is fixed (any time, not only at release)

In the same commit as the fix: a row in `docs/dev/REGRESSIONS.md` with the test that fails when the fix is reverted (revert it once and
see it fail), and, when a person can see it, its row id under a check of `tester/RELEASE-SMOKE.md`.

## After the merge to master: data that the release needs (4.4)

A page or an app that reads files from the `data-archive` branch needs the job that writes them to run from the release's code. The scheduled
workflows run from master, so a generator that arrived with a release writes nothing until that release is on master. 4.4's league tables
(`sports/<leagueId>.json`, `.github/tools/sports_files.py`) are the case: until they exist the page shows TheSportsDB's 5-row table.
Right after the merge to master: dispatch «League fixtures» (archive) by hand, then check that `sports/4328.json` and the Saudi league's file are
on `data-archive` (`git ls-tree --name-only origin/data-archive sports/`), and only then say the release is done.
