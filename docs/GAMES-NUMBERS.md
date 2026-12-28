# «أرقام البيت»: the people of the home and their numbers

Off until the home says yes. The offer comes once, on the games page after two finished rounds, and the row «أرقام البيت» (الإعدادات ← العائلة والجوال) turns it on or off and starts it from zero. Everything stays in this TV's own preferences: no file, no address, no phone from outside gets any of it.

| Part | Where |
|---|---|
| the rules, no Android in them: people, percent, runs, evenings, rename, merge, from zero | `HomePeople` (tests/HomePeopleTest.java, tests/home_people_test.py) |
| what is kept: one preferences file, `homepeople` (on, asked, told, carried, people, rounds) | `HomeStore`; it moves with the owner's own export (`MoveExportRule.PREFS`) |
| «مين يلعب؟» in a game when the remote plays | `HomeSeats` |
| the pages «أنا» and «البيت», the offer, a new name, another character, one of two that are the same person | `NumbersActivity` |
| the phones on the home's Wi-Fi: the known people first, «شخص جديد», «ضيف» | `GamePeople.page` puts them in the page (`h`), `GamePhoneRoom` and `QuizRoom` take them (tests/home_phone_page.test.mjs) |

## The rules

- **A person is an id.** The name and the character beside it may change, the numbers stay. The names the games kept before are carried over once, with nothing counted.
- **A guest has no numbers**, and neither has a team. Answers count only when it is known whose they are: «أقرب رقم», votes, drawings and buzzers count as a played game, not as an answer.
- **Fewer than 20 answers: no percent**, only how many are left. A subject is somebody's strongest from 5 answers on.
- **Alone is played, never won.** An evening ends at five in the morning, and has a winner only with two people or more.
- **At the end of a game at most one line**: 20 answers reached, a longest run, or wins in a row.
- **Nobody is compared with another home**, and nobody is called last: on «البيت» each person stands on the dune, higher with a better share of right answers.
- **Kids mode or the family lock:** nothing is offered, switched on, changed or deleted; the pages can only be looked at (`AdGate.free`: the home app's answer; no answer counts as locked).

The photo behind «أنا» is ours already (docs/PHOTO-CREDITS.md).
