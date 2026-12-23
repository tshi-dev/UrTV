# A setup's trouble, sent to us (4.4)

When «جهّز كل شي» fails, stops or is cut, we want to know where and why, so we can fix it for everybody.

**Agreed first.** A tick box stands over «جهّز كل شي» on the setup's first page, with one line on what is sent and what is not. It is never ticked by us. The setup starts only with the tick (the owner's
decision, 23 Dec 2026); «تراجع» and everything else of UrTV never wait for it. Taking the tick away at any time stops the sending and throws away a report that waits.

**What is sent** (`ProblemReport.text`, one `POST https://c.zadhm.com/r`): the TV's maker, model, Android and firmware; UrTV's version; the setup's steps, how long each took and which one failed, in our
own words; the remote's trial (which step it ended at); the checks at the end of the setup (docs/share has the same lines). A crash of ours: its kind and our own lines of code.

**What is not:** no name, account, city, team, network name, serial or id of the TV, and no list of the person's apps. Every line has to look like one of the report's own (`SetupReport.restrict`), and what
looks like an address, a mail or a file is taken out (`ProblemReport.clean`). What is Home and the screensaver is said as ours, a TV maker's home we know, or «another app» (`unnamed`). The request carries the TV's IP address, as every request does: our service refuses a flood with it and does not store it.

**The number:** each report has a random number of eight digits, shown on the setup's page once it arrived, so a person who writes to us can name it. It says nothing about the TV.

**When:** at the end of such a run, else at the next opening of the setup's page (no internet, our app closed in the middle). The same trouble is sent once a day. A setup that went well sends nothing.

**The service** (the same as docs/COUNTS.md): one table of (number, day, text), 200 a day at most (one more is answered 429, and the TV keeps it for the next opening of the setup's page), each thrown away after 90 days. No address reads them; only the owner does, in their own account.

Code: `ProblemReport` (no Android in it), `ProblemSender`, `SetupRunner` (`Host.trouble`). Test: `tests/problem_report_test.py`.
