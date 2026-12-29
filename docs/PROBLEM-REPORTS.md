# A setup's trouble, sent to us (4.4)

When «ابدأ» fails, stops or is cut, we want to know where and why, so we can fix it for everybody.

**Agreed first.** A tick box stands over «ابدأ» on the setup's first page, with one line on what is sent and what is not. It is never ticked by us. The setup starts only with the tick (the owner's
decision, 23 Dec 2026); «تراجع» and everything else of UrTV never wait for it. Taking the tick away at any time stops the sending and throws away a report that waits.

**What is sent** (`ProblemReport.text`, one `POST https://c.urtv.tv/r`): the TV's maker, model, Android and firmware; UrTV's version; the setup's steps, how long each took and which one failed, in our
own words; the remote's trial (which step it ended at); the checks at the end of the setup (docs/share has the same lines). A crash of ours: its kind and our own lines of code.

**What is not:** no name, account, city, team, network name, serial or id of the TV, and no list of the person's apps. Every line has to look like one of the report's own (`SetupReport.restrict`), and what
looks like an address, a mail or a file is taken out (`ProblemReport.clean`). What is Home and the screensaver is said as ours, a TV maker's home we know, or «another app» (`unnamed`). The request carries the TV's IP address, as every request does: our service refuses a flood with it and does not store it.

**The number:** each report has a random number of eight digits, shown on the setup's page once it arrived, so a person who writes to us can name it. It says nothing about the TV.

**When:** at the end of such a run, else at the next opening of the setup's page (no internet, our app closed in the middle). The same trouble is sent once a day. A setup that went well sends nothing.

**The service** (the same as docs/COUNTS.md): one table of (number, day, text), 200 a day at most (one more is answered 429, and the TV keeps it for the next opening of the setup's page), each thrown away after 90 days; the day's count of reports stays. It passes each line through the same allowlist and the same scrub once more before it is stored. No public address reads them; only the owner does, on a page of their own that opens to nobody else.

Code: `ProblemReport` (no Android in it), `ProblemSender`, `SetupRunner` (`Host.trouble`). Test: `tests/problem_report_test.py`.

# The reports a person sends themselves · البلاغات اللي ترسلها أنت

The QR code of «أرسل تقرير» and of the setup's last page, `optimize/share.sh`, and UrTV Player's code: the text travels in the link after the #, which no server sees, to `docs/share/`, which hands it over to
`https://urtv.tv/report` with everything behind the # kept. If urtv.tv does not answer within three seconds, the same small form stays there and sends by itself. Both are made in the website's repository
(`tools/door.mjs`), never by hand here. The person reads the text, writes what happened and presses «أرسل». Only then it goes: one `POST https://c.urtv.tv/s` with the text and a random number of eight digits. `optimize/share.sh --send` posts to the same address. Google Forms is not used any more.

**The service** takes the first lines it knows (a setup, a problem, an idea, UrTV Player's two), keeps the allowlist's lines only and scrubs everything: mails, phone numbers in any digits, network addresses, links, file paths, Wi-Fi names, serials, tokens. It
stores the number, the day, the text and what the text is about (kind, version, TV, Android, the trouble in normalised words). No address, no country, no cookie, no log. 200 a day at most, three a minute from one house, each thrown away after 180 days.

**When it does not go:** the page keeps the text on the phone (`localStorage`, one report) and sends it at the next press, when the internet is back, or at the next opening of the page; it is gone from the phone once the service has it. `share.sh` keeps
`optimize/run/share.md`; `--send` tries again, and its number is made from the text, so twice is one report. The QR codes of every older version open the same page and go the same way.

Tests: `tests/share_test.py`, `tests/report_words_test.py`.
