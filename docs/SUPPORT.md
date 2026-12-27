# The supporter card

Off: `Support.SITE` and `Support.KEY` are empty, so there is no row, no page and no request. They are filled only when the site is online, with the owner's yes.

One quiet row in the settings opens `SupportActivity`: what a supporter gets, and a QR code to pay on the phone. While the page is on the screen the TV asks the site every 3 seconds, 15 minutes at
most, whether the payment came. The yes is signed for this TV's random name (`Support.paid`). The TV never hears a name, a phone number or a card. A code works on 3 TVs. The price is on the phone's page only.
Nothing that is free becomes paid. It is a sale of a digital card, never called a donation. A supporter hides our store's line in the settings (Takka's banner stays).

Not built yet: the supporters' look and photo set, the same choice for the store's banner in the Quran page (the home app), the mark beside the title.

Tests: `tests/support_test.mjs`. The site's side: `website/relay/support.mjs`, `website/SUPPORT-PLAN.txt`.
