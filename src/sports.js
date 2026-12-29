// 4.4 «الرياضة»: the sports cards and the page's side of the kick-off alert (docs/mockups/sports/README.md, approved). Built into
// dist/sports.js (and sports-en.js through i18n/en/page.tsv) by src/build.py, and read by the page (loadSportsJs) only when a sports card is
// chosen or the kick-off alert is on; it runs only beside the page of its own build (the stamp below). It uses the page's own helpers
// (matchEvents, teamNext, archLoad, h2hLine…) and adds nothing to tv.html's budget.
const SP_STAMP = 'SPORTS_BUILD:__BUILD__:';
// the clubs' two colours (no crest, no photo): by TheSportsDB id; any other club a neutral pair
const SP_COL = {'136013':['#1E4FA1','#FFFFFF'], '136022':['#F7C600','#1B3A8A'], '136018':['#F2C200','#111111'], '137721':['#0A7A3A','#FFFFFF'],
  '136020':['#FFFFFF','#1A1A1A'], '136017':['#0B8A3E','#D4232B'], '136015':['#C8102E','#F2C200'], '136011':['#1D6B3A','#FFFFFF'], '136012':['#F2C200','#2B5BA8'],
  '139080':['#F2C200','#0A7A3A'], '147445':['#111111','#E2001A'], '136014':['#F28C00','#1A1A1A'], '137852':['#E30613','#111111'], '136200':['#E30613','#FFFFFF'],
  '147444':['#5B2C83','#FFFFFF'], '149112':['#C8102E','#FFFFFF'], '150638':['#1E4FA1','#F2C200'], '150637':['#111111','#2BB5A8'], '136137':['#0A7A3A','#FFFFFF']};
const SP_KSA = '136137';
const spCol = id => SP_COL[String(id)] || ['#8A8F98', '#5A5F68'];
// 4.4 beta 2 (the UI review, no decoration): a club is its real crest when the page has it (CRESTS, TheSportsDB's badge kept by club id),
// else its name alone: no colour swatch, no placeholder, no letters
const spCrestOf = id => typeof CRESTS !== 'undefined' && crestSrc(String(id)) || '';
const spCrest = (id, cls) => { const u = spCrestOf(id); return u ? `<img class="${cls}" src="${esc(u)}" alt="" onerror="this.remove()">` : ''; };
const spSw = id => spCrest(id, 'spcr');
const spBand = id => spCrest(id, 'spcrb');
const spForm = f => f ? `<span class="spfm">${[...String(f).slice(0, 5)].map(x => `<i class="${x === 'w' ? 'w' : x === 'd' ? 'd' : 'l'}"></i>`).join('')}</span>` : '';
const spName = (ev, side) => teamAr(ev['str' + side + 'Team'], ev['id' + side + 'Team']);
const spWhen = ms => (fbDayOf(ms) === cityToday() ? '' : fbDayWord(fbDayOf(ms)) + ' ') + fbClock(ms);
const SPW = {noToday:'فرقك ما تلعب اليوم', next:'القادمة: %s', startsIn:'تبدأ بعد', kick:'الانطلاقة', venue:'الملعب', channel:'القناة', ended:'انتهت',
  live:'مباشر', minute:'الدقيقة %s', goals:'أهداف %s', noLive:'لا مباريات جارية الآن', noTable:'الترتيب غير متاح الآن', noNext:'ما لفرقك مباريات جاية',
  home:'على أرضه', away:'خارج أرضه', noYesterday:'لا نتائج أمس', yours:'فرقك', noWeekend:'لا مباريات نهاية هذا الأسبوع', noCup:'لا أدوار إقصائية بعد',
  noF1:'لا بيانات للسباق القادم', race:'السباق', fp1:'التجربة الأولى', fp2:'التجربة الثانية', fp3:'التجربة الثالثة', sq:'تأهيل السبرنت', sprint:'السبرنت', q:'التأهيل',
  noNat:'ما للمنتخب مباراة جاية', lastMeet:'آخر مواجهة', place:'المركز %s، %s', top:'%s الأول بـ%s', inRound:'%s في %s', countdown:'بعد %s',
  outIn:'%s ودّع من %s', through:'تأهل', out:'ودّع', agg:'مجموع المباراتين', phase:'مرحلة الدوري', matchday:'الجولة %s من %s', placeOf:'المركز %s من %s، %s', noScorers:'المصدر لا يذكر أسماء الهدّافين لهذه المباراة'};
// ---- the look: the cards session's (centred, «مربعات», gold for the person's own), sizes in em of the card's own text
(() => {
  const st = document.createElement('style');
  st.textContent = `
.week li.spr{display:block;text-align:center}
.spsw{display:inline-block;width:.62em;height:.62em;border-radius:.14em;margin-inline-end:.35em;vertical-align:.02em;background:linear-gradient(90deg,var(--a) 50%,var(--b) 50%)}
.spband{display:block;width:3.2em;height:.28em;border-radius:.14em;margin:0 auto .3em;background:linear-gradient(90deg,var(--a) 50%,var(--b) 50%)}
.spcr{display:inline-block;width:.9em;height:.9em;object-fit:contain;vertical-align:-.12em;margin-inline-end:.35em}
.spcrb{display:block;width:1.6em;height:1.6em;object-fit:contain;margin:0 auto .3em}
.spfm{display:inline-flex;gap:.18em;vertical-align:middle}.spfm i{width:.5em;height:.5em;border-radius:.1em;display:inline-block}
.spfm .w{background:#3BB273}.spfm .d{background:#9A9A9A}.spfm .l{background:#E05A4F}
.spgame{display:flex;align-items:center;justify-content:center;gap:1.2em}
.spgame .spt{display:flex;flex-direction:column;align-items:center;gap:.15em;min-width:5em}
.spgame .spt b{font-size:1.25em;font-weight:700}
.spgame .spm{display:flex;flex-direction:column;align-items:center}
.spgame .spm b{font-size:1.9em;font-weight:700;line-height:1.25;white-space:nowrap}
.sps{font-size:.78em;opacity:.8}
.spbx{display:grid;gap:.4em;margin-top:.5em}
.spbox{border:1px solid transparent;border-radius:.55em;background:rgba(255,255,255,.1);padding:.35em .3em;text-align:center;min-width:0}
.week li .spbox .sps{display:block;white-space:normal;line-height:1.25;max-width:none;overflow:visible;padding:0;margin:0}
.spbox b{display:block;font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.spbox.on{background:#EBC77F;color:#1A1712}.spbox.on .sps{color:#4A3F2A;opacity:1}
.sprow{display:grid;grid-template-columns:1fr auto 1fr auto;align-items:center;gap:.6em;padding:.18em .5em}
.sprow .h{text-align:end}.sprow .a{text-align:start}.sprow .x{font-weight:700;white-space:nowrap}
.sprow.on,.sptr.on{background:#EBC77F;color:#1A1712;border-radius:.45em}.sprow.on .sps{color:#7A2018;opacity:1}
.sptr{display:grid;grid-template-columns:1.6em 1fr auto 2.4em;align-items:center;gap:.5em;padding:.1em .5em;text-align:start}
.sptr b:last-child{text-align:end}
.spsec{font-size:.78em;opacity:.8;text-align:start;margin-top:.2em}
.spbar{height:.28em;border-radius:.14em;background:rgba(255,255,255,.14);margin:.45em 0 .1em;overflow:hidden}.spbar i{display:block;height:100%;background:#E9C46A}
.splive{color:#FF7A6E;font-weight:700}
.splive::before{content:"";display:inline-block;width:.5em;height:.5em;border-radius:50%;background:currentColor;margin-inline-end:.35em}
.week li.spc{display:none}
html.row .week li.spf{display:none}html.row .week li.spc{display:block;text-align:center}
.spc b{display:block;font-size:1.2em;font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
html.sptake:not(.widget) .mid .clockwrap{display:none}
html.sptake:not(.widget) .mid .week.sptk{grid-column:1/-1;font-size:1.25em}
.spclk{font-weight:400;opacity:.85}
/* the notice (spKick): the top right of the screensaver, 8 s, cream text on nearly solid dark glass (nothing reads through it) */
#spkick{position:fixed;top:4.5vh;right:2.5vw;width:36vw;width:min(36vw,700px);z-index:60;border-radius:1.4vh;background:rgb(12,14,18);   /* the UI review: a flat opaque fill, no edge (even .97 let the page's date read through) */
  
  box-shadow:0 1.2vh 3.2vh rgba(0,0,0,.5);color:#F4EBD8;padding:1.3vh 1.5vw 0;font-size:2.5vh;font-size:max(2.5vh,13px);line-height:1.45;overflow:hidden;
  transition:transform .45s ease,opacity .45s ease;text-align:center}
#spkick.out{transform:translateX(calc(100% + 4vw));opacity:0}   /* the top right in both languages (the owner's corner), so it leaves to the right */
#spkick .kt{display:flex;justify-content:space-between;gap:1em;color:#F0D48E;font-weight:500}#spkick .kt i{font-style:normal;color:#E5DCC8;font-weight:400}
#spkick .km{display:flex;align-items:center;justify-content:center;gap:1.1em;margin:1vh 0 1.2vh;font-size:1.55em;font-weight:700;color:#FFF8EC}
#spkick .km .kcr{width:.9em;height:.9em;object-fit:contain;vertical-align:-.12em;margin:0 .3em}
#spkick .kb{height:2px;height:max(2px,.28vh);margin:0 -1.5vw;background:rgba(255,255,255,.35);border-radius:0;transform-origin:inline-end;animation:spkb 8s linear forwards}
@keyframes spkb{to{transform:scaleX(0)}}
/* on the home the page is only the card's own window: the goal and the final score (the kick-off is the launcher's own, at the screen's corner)
   as a band over the card's top, the card's size; in the couch strip one line, the clubs and the score */
html.widget #spkick{top:.45em;left:.45em;right:.45em;width:auto;font-size:13px;border-radius:.7em;padding:.45em .9em 0}
html.widget #spkick .km{margin:.3em 0 .45em}html.widget #spkick .kb{margin:0 -.9em;height:3px}
html.widget #spkick.out{transform:translateY(-130%)}
html.row #spkick{top:0;bottom:0;left:0;right:0;border-radius:inherit;display:flex;flex-direction:column;justify-content:center;padding:0 1em}
html.row #spkick .kt{display:none}html.row #spkick .km{margin:0}html.row #spkick .kb{position:absolute;bottom:0;left:0;right:0;margin:0}
/* a light look on the home («نظيف»، «رملي»، «شفق»: html.hlt): the boxes, the time bar and a white half of a club's colours keep an edge on white, the live minute a darker red */
html .week.dk .spbox{background:rgba(0,0,0,.06)}html .week.dk .spbox.on{background:#EBC77F}
html .week.dk .spbar{background:rgba(0,0,0,.1)}html .week.dk .splive{color:#B3261E}
html .week.dk .spband,html .week.dk .spsw,html .week.dk .spfm i{box-shadow:0 0 0 1px rgba(0,0,0,.22)}`;
  oldStyle(st);
  document.head.appendChild(st);
})();

// ---- the data: one file per league (sports/<id>.json, the archive's), the F1 file, the national team's file; at the games' pace
const SP = {lg: {}, f1: null, nat: null, told: new Set(), score: {}};
const spUses = k => CARDS.some(c => c.kind === k);
function spLeagueIds(){   // the followed leagues, then the leagues of the followed teams' games (at most 6)
  const ids = [];
  CONFIG.leagues.forEach(n => { const id = catId(n) || (LEAGUE_DATA[n] && ((LEAGUE_DATA[n].events || []).find(e => e && e.idLeague) || {}).idLeague); if(id) ids.push(String(id)); });
  matchEvents().filter(fbMine).forEach(ev => { if(ev.idLeague) ids.push(String(ev.idLeague)); });
  const ix = (ARCH_C[ARCH_BASE + 'index.json'] || {}).j, teams = ix && ix.teams || {};
  CONFIG.teamIds.forEach(id => ((teams[id] || {}).leagues || []).forEach(l => ids.push(String(l))));   // the cups a club plays in, even with no game of them next
  return [...new Set(ids)].slice(0, 6);
}
async function spLoad(){
  if(spUses('cuppath')) await archLoad('index.json').catch(() => null);
  if(CARDS.some(c => SPORT_KINDS.includes(c.kind) && c.kind !== 'formula' && c.kind !== 'national'))
    await Promise.all(spLeagueIds().map(async id => { const j = await archLoad('sports/' + id + '.json').catch(() => null); if(j) SP.lg[id] = j; }));
  if(spUses('formula')) SP.f1 = await archLoad('f1/next.json').catch(() => null) || SP.f1;
  if(spUses('national')) SP.nat = await archLoad('teams/' + SP_KSA + '.json').catch(() => null) || SP.nat;
  renderPanel(false, ...SPORT_KINDS);
  spHandOff();
  spSaverKick();
  spScoreWatch(Date.now());
}
// a game of a sports file in the page's shape (archEv), its league's names on it
const spEv = g => archEv(g);

// ---- 1 «مباراة اليوم»: before (the countdown, each club's place and form, the kick-off, the venue, the channel, the clubs' last meetings),
// live (the score, the minute, how far the game is), after (the score, the goals when the data names them, the table's top); on the
// screensaver it takes the middle from 3 hours before the kick-off to an hour after the end (the takeover), the time in its title
function spToday(now){
  const today = cityToday(now), mine = matchEvents().filter(ev => fbMine(ev) && !calledOff(ev) && fbDayOf(fbKick(ev)) === today).sort((a, b) => fbKick(a) - fbKick(b));
  return mine.find(ev => !fbDone(ev, now)) || mine[mine.length - 1] || null;
}
function spRow(ev, id){   // the club's row of its league's table in the sports file: {rank, pts, f}
  const t = SP.lg[String(ev.idLeague)], rows = (t && t.table) || [], i = rows.findIndex(r => r.id === String(id));
  return i < 0 ? null : {rank: i + 1, pts: rows[i].pts, f: rows[i].f};
}
// TheSportsDB's goal lines: «12':Salem;45+2':Fahad;» (its usual form), «Salem 12'», «Salem (OG) 70'»; each as «Salem ١٢»
const spGoal = x => {
  let m = /^(\d+(?:\+\d+)?)'?\s*:?\s*(.+)$/.exec(x);
  if(m) return `${m[2].trim()} ${ar(m[1])}`;
  m = /^(.+?)\s+(\d+(?:\+\d+)?)'?$/.exec(x);
  return m ? `${m[1].trim()} ${ar(m[2])}` : x;
};
const spGoals = s => String(s || '').split(';').map(x => x.replace(/\s+/g, ' ').trim()).filter(Boolean).map(spGoal).join('، ');
function spMatchday(card, now){
  const ev = spToday(now);
  document.documentElement.classList.toggle('sptake', false);
  card.el.classList.remove('sptk');
  if(!ev){
    const n = nextTeamGame(now);
    return {rows: [`<li class="spr spf">${SPW.noToday}${n ? `<div class="sps">${esc(fw(SPW.next, spName(n, 'Home') + ' × ' + spName(n, 'Away') + '، ' + spWhen(fbKick(n))))}</div>` : ''}</li>`,
      `<li class="spc">${SPW.noToday}</li>`]};
  }
  const k = fbKick(ev), live = fbLive(ev, now), done = fbDone(ev, now), m = markOf(ev);
  const side = s => { const id = ev['id' + s + 'Team'], r = spRow(ev, id);
    return `<div class="spt">${spBand(id)}<b>${esc(spName(ev, s))}</b>${!live && !done && r ? `<span class="sps">${fw(SPW.place, ar(r.rank), mpPts(r.pts))}</span>${spForm(r.f)}` : ''}</div>`; };
  const score = `${ar(+ev.intHomeScore || 0)} - ${ar(+ev.intAwayScore || 0)}`;
  const mid = live ? `<b>${score}</b><span class="sps splive">${esc(fbStatus(ev, now))}</span>`
    : done ? `<b>${fbScored(ev) ? score : '×'}</b><span class="sps">${SPW.ended}</span>` : `<span class="sps">${SPW.startsIn}</span><b>${esc(shortRemaining(k - now))}</b>`;
  const rows = [`<li class="spr spf"><div class="spgame">${side('Home')}<div class="spm">${mid}</div>${side('Away')}</div></li>`];
  if(live) rows.push(`<li class="spr spf"><div class="spbar"><i style="width:${Math.min(100, Math.max(2, (now - k) / FB_DUR * 100)).toFixed(0)}%"></i></div></li>`);
  if(!live && !done){
    rows.push(`<li class="spr spf"><div class="spbx" style="grid-template-columns:repeat(3,1fr)"><div class="spbox"><span class="sps">${SPW.kick}</span><b>${fbClock(k)}</b></div>`
      + `<div class="spbox"><span class="sps">${SPW.venue}</span><b>${esc(ev.strVenue ? venueName(ev.strVenue) : '—')}</b></div><div class="spbox"><span class="sps">${SPW.channel}</span><b>${esc(m ? m.mark : '—')}</b></div></div></li>`);
    const meet = h2hLine(ev);
    if(meet) rows.push(`<li class="spr spf"><span class="sps">${esc(meet)}</span></li>`);
  } else {
    const g = [['Home', ev.strHomeGoalDetails], ['Away', ev.strAwayGoalDetails]].filter(x => spGoals(x[1]));
    if(g.length) rows.push(`<li class="spr spf"><div class="spbx" style="grid-template-columns:repeat(${g.length},1fr)">${g.map(([s, d]) => `<div class="spbox"><span class="sps">${esc(fw(SPW.goals, spName(ev, s)))}</span><b>${esc(spGoals(d))}</b></div>`).join('')}</div></li>`);
    else if(+ev.intHomeScore + +ev.intAwayScore > 0) rows.push(`<li class="spr spf"><span class="sps">${SPW.noScorers}</span></li>`);   // the free source names no scorer for this game: said, not left blank
    if(!g.length && done){ const t = SP.lg[String(ev.idLeague)], r = t && t.table && t.table[0]; if(r) rows.push(`<li class="spr spf"><span class="sps">${esc(fw(SPW.top, clubNm(r.ar, r.n, r.id), mpPts(r.pts)))}</span></li>`); }
  }
  rows.push(`<li class="spc"><b>${esc(spName(ev, 'Home'))} ${live || done ? score : '×'} ${esc(spName(ev, 'Away'))}</b><span class="sps">${esc(live ? SPW.live + '، ' + fbStatus(ev, now) : done ? SPW.ended : fbClock(k) + '، ' + fw(SPW.countdown, shortRemaining(k - now)))}</span></li>`);
  // the takeover: the screensaver (not the home's cards) from 3 hours before the kick-off to an hour after the end
  const take = !CONFIG.widget && now >= k - 3 * 3600000 && now <= k + FB_DUR + 3600000;
  document.documentElement.classList.toggle('sptake', take);
  card.el.classList.toggle('sptk', take);
  return {title: take ? `<span>${esc(PANEL_TITLE.matchday)}</span><span class="spclk">${esc(fbClock(now))}</span>` : '', titleHtml: take, rows};
}

// ---- 2 «مباشر الآن»: the games under way of the followed teams and leagues (at most 4), the person's own first and gold
function spLivenow(now, card){
  const all = matchEvents().filter(ev => fbLive(ev, now) && !calledOff(ev)).sort((a, b) => (fbMine(b) - fbMine(a)) || fbKick(a) - fbKick(b)), live = all.slice(0, 4);
  // R-1131 a strip has room for one: they take turns, with dots (liveTurn). «tvOS» has room for the others beside the first (heroPairs)
  const one = typeof DOTS !== 'undefined' && DOTS && !HERO && (COUCH || document.documentElement.classList.contains('row')), at = one && all.length ? card.page % all.length : 0;
  card.lvn = one ? all.length : 0;
  const say = ev => `<li class="spc"><b>${esc(spName(ev, 'Home'))} ${ar(+ev.intHomeScore || 0)} - ${ar(+ev.intAwayScore || 0)} ${esc(spName(ev, 'Away'))}</b><span class="sps">${esc(fbStatus(ev, now))}</span></li>`;
  if(!live.length) return {rows: [`<li class="spr spf">${SPW.noLive}</li>`, `<li class="spc">${SPW.noLive}</li>`]};
  return {turn: one ? [all.length, at] : null, rows: live.map(ev => `<li class="spr spf"><div class="sprow${fbMine(ev) ? ' on' : ''}"><b class="h">${spSw(ev.idHomeTeam)}${esc(spName(ev, 'Home'))}</b><b class="x">${ar(+ev.intHomeScore || 0)} - ${ar(+ev.intAwayScore || 0)}</b>`
    + `<b class="a">${spSw(ev.idAwayTeam)}${esc(spName(ev, 'Away'))}</b><span class="sps splive">${esc(fbStatus(ev, now))}</span></div></li>`)
    .concat(typeof DOTS !== 'undefined' && DOTS && HERO ? live.map(say) : say(all[at]))};
}

// ---- 3 the mini table: the top 4, then the followed club with its neighbours, each with its last 5 (small boxes); from the archive's table
function spTableOf(){   // the league of the first followed team that has a table, else the first followed league
  for(const id of CONFIG.teamIds) for(const t of Object.values(SP.lg)) if((t.table || []).some(r => r.id === id) && !t.cup) return {t, me: id};
  const t = Object.values(SP.lg).find(x => (x.table || []).length && !x.cup);
  return t ? {t, me: ''} : null;
}
function spMinitable(){
  const q = spTableOf();
  if(!q) return {rows: [`<li class="spr spf">${SPW.noTable}</li>`, `<li class="spc">${SPW.noTable}</li>`]};
  const rows = q.t.table, mi = rows.findIndex(r => r.id === q.me), pick = new Set([0, 1, 2, 3]);
  if(mi > 3){ [mi - 1, mi, mi + 1].forEach(i => { if(i >= 0 && i < rows.length) pick.add(i); }); } else [4, 5, 6].forEach(i => { if(i < rows.length) pick.add(i); });
  let prev = -1;
  const out = [...pick].sort((a, b) => a - b).map(i => { const r = rows[i], gap = prev >= 0 && i > prev + 1 ? '<div class="sps">…</div>' : ''; prev = i;
    return `${gap}<div class="sptr${i === mi ? ' on' : ''}"><span>${ar(i + 1)}</span><b>${spSw(r.id)}${esc(clubNm(r.ar, r.n, r.id))}</b>${spForm(r.f)}<b>${ar(r.pts)}</b></div>`; }).join('');
  const me = mi >= 0 ? rows[mi] : rows[0];
  return {title: lgNm(q.t.ar, q.t.id, q.t.en) || PANEL_TITLE.minitable,
    rows: [`<li class="spr spf">${out}</li>`, `<li class="spc" data-n="${esc(clubNm(me.ar, me.n, me.id))}" data-at="${(mi >= 0 ? mi : 0) + 1}" data-pts="${+me.pts || 0}" data-p="${+me.p || 0}"><b>${esc(clubNm(me.ar, me.n, me.id))} ${fw(SPW.place, ar((mi >= 0 ? mi : 0) + 1), mpPts(me.pts))}</b></li>`]};
}

// ---- 4 «مباريات فرقك القادمة»: a box for each followed club (at most 3): the other club, the day, the time, the competition, home or away
function spNextmatches(now){
  const games = CONFIG.teamIds.map(id => { const ev = teamNext(id).find(e => e && e.idEvent && !calledOff(e) && fbKick(e) + durMs(e) > now); return ev && {id, ev}; }).filter(Boolean).slice(0, 3);
  if(!games.length) return {rows: [`<li class="spr spf">${SPW.noNext}</li>`, `<li class="spc">${SPW.noNext}</li>`]};
  const box = ({id, ev}) => { const home = String(ev.idHomeTeam) === id, k = fbKick(ev);
    return `<div class="spbox">${spBand(id)}<b>${esc(teamAr(home ? ev.strHomeTeam : ev.strAwayTeam, id))}</b><span class="sps">× ${esc(home ? spName(ev, 'Away') : spName(ev, 'Home'))}</span>`
      + `<b>${esc(fbDayWord(fbDayOf(k)))}</b><b>${fbClock(k)}</b><span class="sps">${esc(fbRound(ev)).replace(/ (\S*[\d٠-٩]\S*)$/, '\u00a0$1')}</span><span class="sps">${home ? SPW.home : SPW.away}</span></div>`; };
  const f = games[0];
  return {rows: [`<li class="spr spf"><div class="spbx" style="grid-template-columns:repeat(${games.length},1fr)">${games.map(box).join('')}</div></li>`,
    `<li class="spc"><b>${esc(spName(f.ev, 'Home'))} × ${esc(spName(f.ev, 'Away'))}</b><span class="sps">${esc(spWhen(fbKick(f.ev)))}</span></li>`]};
}

// ---- 5 «نتائج أمس»: the followed clubs' results first, then each league's (the followed ones first), the winner in bold, at most 7
function spYesterday(now){
  const day = fbDayAdd(cityToday(now), -1), seen = new Set(), all = [];
  const take = ev => { if(ev && ev.idEvent && !seen.has(String(ev.idEvent)) && fbDayOf(fbKick(ev)) === day && fbDone(ev, now) && fbScored(ev)){ seen.add(String(ev.idEvent)); all.push(ev); } };
  matchEvents().forEach(take);
  Object.values(SP.lg).forEach(t => (t.last || []).map(spEv).forEach(take));
  if(!all.length) return {rows: [`<li class="spr spf">${SPW.noYesterday}</li>`, `<li class="spc">${SPW.noYesterday}</li>`]};
  const mine = all.filter(fbMine), rest = all.filter(ev => !fbMine(ev)), by = {};
  rest.forEach(ev => { const k = String(ev.idLeague || ''); (by[k] = by[k] || []).push(ev); });
  const groups = (mine.length ? [[SPW.yours, mine]] : []).concat(Object.entries(by).map(([k, v]) => [leagueName(v[0]) || '', v]));
  let n = 0;
  const line = ev => { const h = +ev.intHomeScore, a = +ev.intAwayScore;
    return `<div class="sprow${fbMine(ev) ? ' on' : ''}"><span class="h">${h > a ? '<b>' : ''}${spSw(ev.idHomeTeam)}${esc(spName(ev, 'Home'))}${h > a ? '</b>' : ''}</span><b class="x">${ar(h)} - ${ar(a)}</b>`
      + `<span class="a">${a > h ? '<b>' : ''}${spSw(ev.idAwayTeam)}${esc(spName(ev, 'Away'))}${a > h ? '</b>' : ''}</span><span></span></div>`; };
  const html = groups.map(([name, evs]) => { const take = evs.slice(0, Math.max(0, 7 - n)); n += take.length; return take.length ? `<div class="spsec">${esc(name)}</div>` + take.map(line).join('') : ''; }).join('');
  const f = (mine[0] || all[0]);
  return {rows: [`<li class="spr spf">${html}</li>`, `<li class="spc"><b>${esc(spName(f, 'Home'))} ${ar(+f.intHomeScore)} - ${ar(+f.intAwayScore)} ${esc(spName(f, 'Away'))}</b></li>`]};
}

// ---- 6 «نهاية الأسبوع»: the games of the coming Thursday, Friday and Saturday (this week's while it lasts) of the followed leagues, a day
// in a box, the followed clubs' gold
function spWeekend(now){
  const t = cityToday(now), wd = new Date(t + 'T12:00:00Z').getUTCDay(), start = fbDayAdd(t, wd >= 4 && wd <= 6 ? 4 - wd : (4 - wd + 7) % 7), days = [0, 1, 2].map(i => fbDayAdd(start, i));
  const seen = new Set(), by = {};
  const take = ev => { if(ev && ev.idEvent && !seen.has(String(ev.idEvent)) && !calledOff(ev) && days.includes(fbDayOf(fbKick(ev)))){ seen.add(String(ev.idEvent)); (by[fbDayOf(fbKick(ev))] = by[fbDayOf(fbKick(ev))] || []).push(ev); } };
  matchEvents().forEach(take);
  Object.values(SP.lg).forEach(x => (x.next || []).map(spEv).forEach(take));
  const total = Object.values(by).reduce((a, v) => a + v.length, 0);
  if(!total) return {rows: [`<li class="spr spf">${SPW.noWeekend}</li>`, `<li class="spc">${SPW.noWeekend}</li>`]};
  const box = d => `<div class="spbox"><b>${esc(fbDayWord(d))}</b>${(by[d] || []).sort((a, b) => (fbMine(b) - fbMine(a)) || fbKick(a) - fbKick(b)).slice(0, 3).map(ev =>
    `<div class="${fbMine(ev) ? 'spbox on' : ''}" style="margin-top:.3em"><div style="font-weight:700;font-size:.85em">${esc(spName(ev, 'Home'))} × ${esc(spName(ev, 'Away'))}</div><span class="sps">${fbClock(fbKick(ev))}</span></div>`).join('')}</div>`;
  const first = days.map(d => (by[d] || []).sort((a, b) => fbKick(a) - fbKick(b))[0]).find(Boolean);
  return {rows: [`<li class="spr spf"><div class="spbx" style="grid-template-columns:repeat(3,1fr)">${days.map(box).join('')}</div></li>`,
    `<li class="spc"><b>${esc(fw(fbCount(total)))}</b><span class="sps">${esc(spName(first, 'Home') + ' × ' + spName(first, 'Away') + '، ' + spWhen(fbKick(first)))}</span></li>`]};
}

// a cup's round by its number, in the page's language (the file's Arabic when the number is not one of SCH_KO's); the play-off as schRounds has it
const koNm = r => { const ties = r.ties || []; return (r.r === '160' && ties.length > 1) || (r.r === '32' && ties.length === 8 && ties.every(t => (t.legs || []).length === 2)) ? SCW.play : SCH_KO[r.r] || r.ar; };
// ---- 8 «طريق الكأس»: a followed cup's knockout rounds (the archive's), the round's box with the followed club gold
function spCuppath(){
  const ids = new Set(CONFIG.teamIds), mineT = t => ids.has(String(t.a)) || ids.has(String(t.b));
  const cups = Object.values(SP.lg).filter(x => x.cup && ((x.cup.rounds || []).length || x.cup.phase));
  const ko = cups.find(x => (x.cup.rounds || []).some(r => (r.ties || []).some(mineT)));
  const ph = !ko && cups.find(x => x.cup.phase && x.cup.phase.groups.some(g => g.some(r => ids.has(String(r.id)))));
  const t = ko || ph || cups[0];
  if(!t) return {rows: [`<li class="spr spf">${SPW.noCup}</li>`, `<li class="spc">${SPW.noCup}</li>`]};
  const title = lgNm(t.ar, t.id, t.en) || PANEL_TITLE.cuppath;
  const nm = (id, en) => teamAr(en, String(id));
  if(!ko && t.cup.phase && (ph || !(t.cup.rounds || []).length)){   // the league or group phase: the club's group, its place, the matchday
    const p = t.cup.phase, g = p.groups.find(x => x.some(r => ids.has(String(r.id)))) || p.groups[0], mi = g.findIndex(r => ids.has(String(r.id)));
    const pick = [...new Set([0, 1, 2, ...(mi > 2 ? [mi - 1, mi] : [3, 4])])].filter(i => i >= 0 && i < g.length).sort((a, b) => a - b);
    let prev = -1;
    const rows = pick.map(i => { const r = g[i], gap = prev >= 0 && i > prev + 1 ? '<div class="sps">…</div>' : ''; prev = i;
      return `${gap}<div class="sptr${i === mi ? ' on' : ''}"><span>${ar(i + 1)}</span><b>${spSw(r.id)}${esc(clubNm(r.ar, r.n, String(r.id)))}</b>${spForm(r.f)}<b>${ar(r.pts)}</b></div>`; }).join('');
    const me = mi >= 0 ? g[mi] : null, md = fw(SPW.matchday, ar(p.md), ar(p.of));
    return {title, rows: [`<li class="spr spf"><div class="sps">${esc(SPW.phase + '، ' + md)}</div>${rows}</li>`,
      `<li class="spc"><b>${esc(me ? clubNm(me.ar, me.n, String(me.id)) + ' ' + fw(SPW.placeOf, ar(mi + 1), ar(g.length), mpPts(me.pts)) : SPW.phase)}</b><span class="sps">${esc(md)}</span></li>`]};
  }
  // the knockout path: the club's tie in each of the last four rounds it played (the cup's latest ties when no club of yours is in it)
  const rounds = (t.cup.rounds || []).filter(r => !ko || (r.ties || []).some(mineT)).slice(-4);
  const side = tie => { const a = ids.has(String(tie.b)) ? 1 : 0, us = a ? [tie.b, tie.bn] : [tie.a, tie.an], them = a ? [tie.a, tie.an] : [tie.b, tie.bn];
    return {us, them, ag: tie.ag ? [tie.ag[a], tie.ag[1 - a]] : null}; };
  const col = r => { const tie = (r.ties || []).find(mineT) || (r.ties || [])[0];
    if(!tie) return `<div class="spbox"><span class="sps">${esc(koNm(r))}</span></div>`;
    const s = side(tie), nxt = tie.legs.find(l => l.hs == null || l.hs === ''), legs = tie.legs.length;
    const res = s.ag ? `${ar(s.ag[0])} - ${ar(s.ag[1])}` : nxt ? esc(spWhen(Date.parse(nxt.t))) : '×';
    const verdict = !ko || !s.ag ? '' : s.ag[0] > s.ag[1] ? SPW.through : s.ag[0] < s.ag[1] ? SPW.out : '';
    return `<div class="spbox${ko ? ' on' : ''}"><span class="sps">${esc(koNm(r))}</span><b>× ${esc(nm(s.them[0], s.them[1]))}</b><b>${res}</b>`
      + `<span class="sps">${esc([legs > 1 && s.ag ? SPW.agg : '', verdict].filter(Boolean).join('، '))}</span></div>`; };
  const last = rounds[rounds.length - 1], lt = last && ((last.ties || []).find(mineT) || null), club = lt && side(lt).us;
  const lost = lt && lt.ag && side(lt).ag[0] < side(lt).ag[1];
  return {title, rows: [`<li class="spr spf"><div class="spbx" style="grid-template-columns:repeat(${rounds.length || 1},1fr);align-items:start">${rounds.map(col).join('')}</div></li>`,
    `<li class="spc"><b>${esc(club ? fw(lost ? SPW.outIn : SPW.inRound, nm(club[0], club[1]), koNm(last)) : title)}</b></li>`]};
}

// ---- 10a «فورمولا ١»: the next race and its sessions in the city's time, the next session gold, the time left
function spF1(now){
  const f = SP.f1;
  if(!f || !Array.isArray(f.sessions) || !f.sessions.length) return {rows: [`<li class="spr spf">${SPW.noF1}</li>`, `<li class="spc">${SPW.noF1}</li>`]};
  const ss = f.sessions.map(s => ({k: s.k, t: Date.parse(s.t)})).filter(s => !isNaN(s.t)), race = ss.find(s => s.k === 'race') || ss[ss.length - 1];
  const show = ss.filter(s => ['q', 'sprint', 'race'].includes(s.k) || ss.length <= 3).slice(-3), nxt = ss.find(s => s.t + 2 * 3600000 > now) || race;
  const name = plNm({ar: f.ar, en: f.name});
  return {title: PANEL_TITLE.formula, rows: [`<li class="spr spf"><b style="font-size:1.2em">${esc(name)}</b><div class="sps">${esc(f.circuit || '')}</div>`
      + `<div class="spbx" style="grid-template-columns:repeat(${show.length + 1},1fr)">${show.map(s => `<div class="spbox${s === nxt ? ' on' : ''}"><span class="sps">${esc(SPW[s.k] || s.k)}</span><b>${esc(fbDayWord(fbDayOf(s.t)))}</b><b>${fbClock(s.t)}</b></div>`).join('')}`
      + `<div class="spbox"><span class="sps">${esc(SPW.race)}</span><b>${race.t > now ? esc(fw(SPW.countdown, shortRemaining(race.t - now).split(' و ')[0])) : SPW.ended}</b></div></div></li>`,
    `<li class="spc"><b>${esc(name)}</b><span class="sps">${esc(SPW.race + ' ' + spWhen(race.t))}</span></li>`]};
}

// ---- 10c «المنتخب»: the Saudi national team's next game (followed or not: its archive file), the other side, the day and the time, the
// competition, their last meeting and the two forms
function spNational(now){
  const own = teamNext(SP_KSA).find(e => e && e.idEvent && !calledOff(e) && fbKick(e) + durMs(e) > now);
  const arch = SP.nat && (SP.nat.next || []).map(g => archEv(g, SP.nat)).find(e => e && fbKick(e) + durMs(e) > now);
  const ev = own || arch;
  if(!ev) return {rows: [`<li class="spr spf">${SPW.noNat}</li>`, `<li class="spc">${SPW.noNat}</li>`]};
  const k = fbKick(ev), other = String(ev.idHomeTeam) === SP_KSA ? 'Away' : 'Home', r = h2hOf(SP_KSA, ev['id' + other + 'Team']);
  const side = s => `<div class="spt">${spBand(ev['id' + s + 'Team'])}<b>${esc(spName(ev, s))}</b>${spForm(formOf(ev['id' + s + 'Team']).join(''))}</div>`;
  const boxes = (leagueName(ev) ? [`<div class="spbox"><span class="sps">${esc(leagueName(ev))}</span><b>${esc(fbRoundNo(ev) || leagueName(ev))}</b></div>`] : [])
    .concat(r ? [`<div class="spbox"><span class="sps">${SPW.lastMeet}</span><b>${esc(h2hLine(ev).split(': ').pop())}</b></div>`] : []);
  return {rows: [`<li class="spr spf"><div class="spgame">${side('Home')}<div class="spm"><b style="font-size:1.4em">${esc(fbDayWord(fbDayOf(k)))}</b><span class="sps">${fbClock(k)}</span></div>${side('Away')}</div></li>`]
    .concat(boxes.length ? [`<li class="spr spf"><div class="spbx" style="grid-template-columns:repeat(${boxes.length},1fr)">${boxes.join('')}</div></li>`] : []).concat([
    `<li class="spc"><b>${esc(spName(ev, 'Home'))} × ${esc(spName(ev, 'Away'))}</b><span class="sps">${esc(spWhen(k))}</span></li>`])};
}

// ---- the kick-off alert, the page's side. The launcher keeps the times and decides (the sound, the rules, over another app): the page
// hands it the followed clubs' coming games each time its games load, and draws the corner notice when the launcher asks (spKick)
// the launcher asks for them (spKickList) with evaluateJavascript: the page is given no JavaScript interface
let spHanded = '';
function spHandOff(){
  if(!CONFIG.widget || _Q.get('ko') === '0') return;
  const now = Date.now(), seen = new Set();
  const list = matchEvents().filter(ev => fbMine(ev) && !calledOff(ev) && fbKick(ev) > now && fbKick(ev) - now < 8 * 86400000 && /^\d+$/.test(String(ev.idEvent)) && !seen.has(ev.idEvent) && seen.add(ev.idEvent))
    .slice(0, 12).map(ev => ({id: String(ev.idEvent), t: String(fbKick(ev)), h: spName(ev, 'Home'), a: spName(ev, 'Away'), hc: spCol(ev.idHomeTeam), ac: spCol(ev.idAwayTeam),
      lg: fbRound(ev)}));
  spHanded = JSON.stringify(list);
}
function spKickList(){ return spHanded; }
// the notice: {kind: 'start'|'goal'|'end', h, a, hid, aid (the clubs' ids: their crests when the page has them), lg, hs, as, min} for 8 s, then it slides away (the screensaver's kick-off; a goal or the final score on the home and the screensaver)
function spKick(json){
  let d; try{ d = typeof json === 'string' ? JSON.parse(json) : json; }catch(e){ return false; }
  if(!d || !d.h || !d.a) return false;
  const old = document.getElementById('spkick'); if(old) old.remove();
  const sw = id => id ? spCrest(id, 'kcr') : '';   // the UI review: a club's real crest when the page has it, else its name alone (no colour square)
  const top = d.kind === 'goal' ? (d.min ? fw(SPW.minute, ar(d.min)) : SPW.live) : d.kind === 'end' ? SPW.ended : SPW.kickoff;
  const mid = d.kind === 'start' || !d.kind ? '×' : `${ar(+d.hs || 0)} - ${ar(+d.as || 0)}`;
  document.body.insertAdjacentHTML('beforeend', `<div id="spkick" class="out${d.kind === 'goal' ? ' goal' : ''}"><div class="kt"><span>${esc(top)}</span><i>${esc(d.lg || '')}</i></div>`
    + `<div class="km"><span>${sw(d.hid)}${esc(d.h)}</span><span>${mid}</span><span>${esc(d.a)}${sw(d.aid)}</span></div><div class="kb"></div></div>`);
  const el = document.getElementById('spkick');
  requestAnimationFrame(() => el.classList.remove('out'));
  setTimeout(() => { el.classList.add('out'); setTimeout(() => el.remove(), 600); }, 8000);
  return true;
}
SPW.kickoff = 'بدأت المباراة';

// the screensaver's own notice at a followed club's kick-off (the home app has no hand-off there: it plays the whistle itself);
// one timer for the next kick-off within the hour, checked again at its time: not called off, the network up; else nothing
let spSaverT = 0;
function spSaverKick(){
  if(CONFIG.widget || _Q.get('ko') === '0' || !APP44 || _Q.get('kids') === '1' || _Q.get('matchpage') === '1') return;   // kids mode: the home's notice only
  clearTimeout(spSaverT);
  const now = Date.now();
  const ev = matchEvents().filter(e => fbMine(e) && !calledOff(e) && !timeTbd(e) && fbKick(e) > now - 30000 && fbKick(e) - now < 3600000).sort((a, b) => fbKick(a) - fbKick(b))[0];
  if(!ev) return;
  const id = String(ev.idEvent);
  spSaverT = setTimeout(() => {
    const now2 = Date.now(), e2 = matchEvents().find(e => String(e.idEvent) === id) || ev;
    if(SP.told.has('s' + id) || calledOff(e2) || navigator.onLine === false || Math.abs(fbKick(e2) - now2) > 900000) return;
    SP.told.add('s' + id);
    spKick({kind: 'start', h: spName(e2, 'Home'), a: spName(e2, 'Away'), hid: String(e2.idHomeTeam), aid: String(e2.idAwayTeam), lg: fbRound(e2)});
  }, Math.max(0, fbKick(ev) - now));
}
// a goal and the final whistle of a followed club (&kogoal=1, &koend=1): from the scores the page already reloads; never on the first look
function spScoreWatch(now){
  const goal = _Q.get('kogoal') === '1', end = _Q.get('koend') === '1';
  if(!goal && !end || _Q.get('ko') === '0' || (!CONFIG.widget && _Q.get('kids') === '1')) return;
  matchEvents().filter(fbMine).forEach(ev => {
    const id = String(ev.idEvent), hs = +ev.intHomeScore || 0, as = +ev.intAwayScore || 0, live = fbLive(ev, now), done = fbDone(ev, now) && ev.intHomeScore != null && ev.intHomeScore !== '';
    const was = SP.score[id];
    SP.score[id] = {hs, as, live, done};
    if(!was || calledOff(ev)) return;
    const base = {h: spName(ev, 'Home'), a: spName(ev, 'Away'), hid: String(ev.idHomeTeam), aid: String(ev.idAwayTeam), lg: fbRound(ev), hs, as};
    if(end && done && !was.done && was.live) spKick(Object.assign({}, base, {kind: 'end'}));
    else if(goal && live && (hs + as) > (was.hs + was.as)) spKick(Object.assign({}, base, {kind: 'goal', min: String(ev.strProgress || '').replace(/\D/g, '')}));
  });
}

// ---- 4.5 the honours (docs/HONOURS-STUDY.md), the part of «المباريات» the league and club pages call (SPORTS.hon.league, SPORTS.hon.club): a league's past seasons from the archive (sports/<id>/<season>.json: the final table, every result, the champion it is sure of),
// its champions season by season and its top scorers from the weekly files (data-honours, urtv-data first: champions/ cross-checked, scorers/
// CC BY-SA 4.0, their source said under them). A club's count of titles only when its league's list is complete; else its latest title only.
const HW = {words:'الرئيسية|المباريات|الترتيب|الأندية|المواسم', season:'موسم %s', roundOf:'الجولة %s من %s', after:'الترتيب بعد الجولة %s', nowS:'هذا الموسم', leader:'المتصدر %s، %s', champIs:'البطل %s', champMark:'البطل',
  ptsGap:'%s، بفارق %s عن %s', ptsLevel:'%s، بالتساوي مع %s', finalWon:'النهائي %s على %s', scorer:'الهداف %s، %s', scorers2:'الهدافين', goalsW:'هدف واحد|هدفين|%s أهداف|%s هدفًا',
  srcChamps:'المصدر: نتائج المباريات وويكي بيانات', srcChampsWp:'المصدر: نتائج المباريات وويكي بيانات وويكيبيديا (CC BY-SA 4.0)', srcScorers:'المصدر: ويكيبيديا وويكي بيانات (CC BY-SA 4.0)',
  seasonsSub:'كل موسم وبطله وهدافه، اختر موسم وتشوف مبارياته وترتيبه', liveNow:'مباشر الآن', champs3:'آخر الأبطال', champ1:'آخر بطل', versus:'%s ضد %s', lastGame:'آخر مباراة',
  titlesW:'لقب واحد|لقبين|%s ألقاب|%s لقبًا', titlesLast:'%s منذ %s، آخرها %s', lastTitle:'آخرها %s',
  nextIn:'المباراة الجاية، %s', winsW:'فوز من %s|انتصارات من %s', nums:'نقطة|نقاط|هدف له|أهداف له|هدف عليه|أهداف عليه', wdl:'فاز|تعادل|خسر', gamesOf:'مباريات موسم %s', nth:'المباراة %s من %s',
  wonBy:'فاز %s', meets:'المواجهات', meetsN:'%s بينهم', lastMeets:'آخر ما لعبوا مع بعض', pen:'(ج)', own:'(عكسي)'};
const HON_BASE = DATA_OLD + 'data-honours/';   // the weekly job's branch (.github/workflows/honours.yml); a move to urtv-data adds it to DATA_MAP and the apps' DataHost together
const honWant = (kind, id) => archWant(HON_BASE + kind + '/' + id + '.json');
const honSeasonName = x => ar(String(x));
const honOk = x => /^\d{4}(-\d{4})?$/.test(String(x || ''));
const honGoals = n => mpN(n, HW.goalsW);
const honTitles = n => mpN(n, HW.titlesW);
const honSeasons = sp => ((sp && Array.isArray(sp.seasons) && sp.seasons) || []).filter(honOk).map(String).slice(0, 8);
// a league's champions, newest first: the weekly file's (cross-checked), and the archive's own for a season it does not have yet (one it
// left out for a disagreement stays out)
function honChampList(id, sp){
  const h = honWant('champions', id), list = ((h && Array.isArray(h.seasons) && h.seasons) || []).filter(c => c && honOk(c.s));
  const have = new Set(list.map(c => String(c.s)).concat((h && h.held) || []));
  const own = ((sp && sp.champs) || []).filter(c => c && honOk(c.s) && !have.has(String(c.s))).map(c => Object.assign({src: 'archive'}, c, {en: c.n}));
  return {list: own.concat(list).sort((a, b) => String(b.s).localeCompare(String(a.s))), file: h};
}
// how it was won, when the files say: the points and the gap, or the final's score
function honHow(c){
  const them = c.vs || c.vn ? clubNm(c.var, c.vn, String(c.vs || '')) : '';
  return c.pts != null && them ? fw(c.gap ? HW.ptsGap : HW.ptsLevel, mpPts(c.pts), ...(c.gap ? [ar(c.gap), them] : [them])) : Array.isArray(c.score) && them ? fw(HW.finalWon, ar(c.score[0]) + '-' + ar(c.score[1]), them) : '';
}
// the seasons «الهدّافون» can show: the scorers file's and the archive's, newest first, 8
function honScorerSeasons(sc, sp){
  const all = new Set(honSeasons(sp).concat(Object.keys((sc && sc.seasons) || {}).filter(honOk)));
  return [...all].sort((a, b) => b.localeCompare(a)).slice(0, 8);
}
const honTop = (sc, x) => ((sc && sc.seasons && sc.seasons[x] && sc.seasons[x].top) || []).filter(t => t && (t.ar || t.en) && +t.goals > 0);
// 4.4 beta 5 the club page's header: its latest title of any competition the archive or the weekly file names ({lg, s}), null when none
// R-957 every competition the club is in: its last and next games', and the index's (the King's Cup it won in spring is in neither)
function clubLgs(id, j){
  const ix = archWant('index.json'), t = ix && ix.teams && ix.teams[id], lgs = new Set(((t && t.leagues) || []).map(String));
  ((j && j.last) || []).concat((j && j.next) || []).forEach(g => g && g.lg && lgs.add(String(g.lg)));
  fbGames().forEach(ev => { if(String(ev.idHomeTeam) === id || String(ev.idAwayTeam) === id) lgs.add(String(ev.idLeague || '')); });
  return [...lgs].filter(x => /^\d+$/.test(x));
}
function honLastTitle(id, j){
  let best = null;
  clubLgs(id, j).forEach(lg => {
    const w = honChampList(lg, archWant('sports/' + lg + '.json')).list.find(c => String(c.id || '') === id);
    if(w && (!best || String(w.s) > best.s)) best = {lg, s: String(w.s)};
  });
  return best;
}

// ---- 4.4 the season's schedule (docs/research/LEAGUE-DESIGN-STUDY.md on work/45-league-design, phase (c), mockup 2 «شريط الجولات»): every game
// the archive has of a league's season, one round at a time, the rounds in one strip under the tabs (◀ ▶ a round before and after); a club's
// season across all its competitions, one month at a time; the clubs of a league's season, each opening its page. The seasons stay in the side.
// From the archive's own season files (store/<league>/<season>.json, ~65 kB), one per competition, asked only when a person opens the schedule.
const SCW = {qual:'التصفيات', play:'الملحق', rest:'أدوار أخرى', stage:'المرحلة الثانية، %s', group:'مجموعة %s', phase:'مرحلة الدوري', west:'غرب آسيا', east:'شرق آسيا',
  ptsAt:'المركز %s، %s'};
const SCH_GAP = 14 * DAY_MS;
const SCH_KEEP = 8;   // season files kept in memory (a club is in at most 6 competitions here)
function schStore(id, season){   // the season's games in the page's own shape: undefined while asked, null when the archive has no such file
  const path = 'store/' + id + '/' + season + '.json', u = archUrl(path);
  if(!ARCH_C[u]){
    const old = Object.keys(ARCH_C).filter(k => /\/store\//.test(k) && !ARCH_C[k].p).sort((a, b) => ARCH_C[a].at - ARCH_C[b].at);
    old.slice(0, Math.max(0, old.length - SCH_KEEP + 1)).forEach(k => delete ARCH_C[k]);
  }
  const j = archWant(path);
  if(!j || !j.events) return j === undefined ? undefined : null;
  if(!j.evs) j.evs = Object.keys(j.events).map(k => { const g = j.events[k], ev = archEv(Object.assign({}, g, {id: g.id || k})); if(ev){ if(g.sp) ev.strSport = g.sp; if(g.pp) ev.strPostponed = 'yes'; } return ev; }).filter(Boolean);
  if(!j.far){ j.far = 1; const by = {};   // R-958 a far round whose games all stand at one moment has no hours yet (the source's «21:00» for ten rounds of the Saudi league): its days alone
    j.evs.forEach(ev => { if(+ev.intRound > 0 && fbKick(ev) > Date.now() + 21 * DAY_MS) (by[ev.intRound] = by[ev.intRound] || []).push(ev); });
    Object.values(by).filter(g => g.length > 4 && g.every(ev => fbKick(ev) === fbKick(g[0]))).forEach(g => g.forEach(ev => { if(!calledOff(ev)) ev.strStatus = 'TBD'; })); }
  const own = new Map(fbGames().map(ev => [String(ev.idEvent), ev]));   // the page's own copy of a game is the newer one (a live minute, a score just in)
  const one = new Map();   // a game the source lists twice on its day: one row, the finished copy
  j.evs.forEach(e => { const ev = own.get(e.idEvent) || e, k = evKey(ev), o = one.get(k); if(!o || !fbScored(o) || fbScored(ev)) one.set(k, ev); });
  return [...one.values()].sort((a, b) => fbKick(a) - fbKick(b));
}
const schNo = ev => /^\d+$/.test(String(ev.intRound || '')) ? +ev.intRound : -1;
const schMid = evs => fbKick(evs[evs.length >> 1]);
// a cup's matchday without the qualifying games TheSportsDB gives the same number weeks before it: the round is cut where two games are more
// than 14 days apart, and the last part that is a real part of it (a fifth of its games) starts it; one game put off for weeks stays in it
function schCut(evs){
  let i = evs.length, end = evs.length;
  while(--i > 0) if(fbKick(evs[i]) - fbKick(evs[i - 1]) > SCH_GAP){ if(end - i >= evs.length / 5) return i; end = i; }
  return 0;
}
const schMonth = gregFmt({timeZone:CONFIG.timezone, month:'long'});
function schMonths(evs){
  const by = new Map();
  evs.forEach(ev => { const k = fbDayOf(fbKick(ev)).slice(0, 7); if(!by.has(k)) by.set(k, []); by.get(k).push(ev); });
  return [...by.entries()].sort((a, b) => a[0].localeCompare(b[0])).map(([k, games]) => { const t = schMonth.format(new Date(k + '-15T12:00:00Z')); return {k, t, name: t, games}; });
}
// a season in its rounds: [{k, t (the strip's), name (the heading), games}]. A league's matchdays by number, then its play-off; a cup's
// qualifying, matchdays and knockout rounds as they are played; a season whose games have no rounds (the NBA's), its months
function schRounds(evs){
  const known = evs.filter(ev => { const n = schNo(ev); return n > 0 && (n <= 60 || SCH_KO[n]); }).length;
  if(!evs.length || known < evs.length / 2) return schMonths(evs);
  const league = evs.some(ev => { const n = schNo(ev); return n > 8 && n <= 60 && !SCH_KO[n]; }), by = new Map(), qual = [], rest = [], out = [];
  const day = ev => fbDayOf(fbKick(ev)), last = Math.max(...evs.map(schNo).filter(n => n <= 60)), end = evs.filter(ev => schNo(ev) === last).map(day).sort().pop();
  const late = league ? evs.filter(ev => schNo(ev) > 0 && schNo(ev) < last && day(ev) > end) : [], usa = new Set(), two = new Map();
  // after the last matchday: MLS's play-offs have numbers a matchday has too (1, 16, 32), and Egypt's second stage starts again at round 1
  if(late.length && String(late[0].idLeague) === '4346') late.forEach(ev => [1, 16, 32].indexOf(schNo(ev)) >= 0 && usa.add(ev));
  else if([1, 2].every(n => late.filter(ev => schNo(ev) === n).length > 3)) late.forEach(ev => two.has(schNo(ev)) ? two.get(schNo(ev)).push(ev) : two.set(schNo(ev), [ev]));
  const second = new Set([].concat(...two.values()));
  two.forEach((games, n) => out.push({k: 's' + n, t: ar(n), name: fw(SCW.stage, fw(FB_W.round, ar(n))), games, no: last + n}));
  evs.forEach(ev => { const n = usa.has(ev) ? -1 : schNo(ev); if(second.has(ev)) return; (league ? n > 0 && n <= 60 : n > 0 && (n <= 8 || SCH_KO[n])) ? by.has(n) ? by.get(n).push(ev) : by.set(n, [ev]) : league && SCH_KO[n] && n > 60 ? by.has(n) ? by.get(n).push(ev) : by.set(n, [ev]) : rest.push(ev); });
  by.forEach((games, n) => {
    const cut = !league && n <= 8 ? schCut(games) : 0;
    if(cut) qual.push(...games.splice(0, cut));
    const round = league ? n <= 60 : n <= 8, ties = new Set(games.map(ev => [ev.idHomeTeam, ev.idAwayTeam].sort().join())).size;
    const name = round ? fw(FB_W.round, ar(n)) : (n === 160 && (league || ties > 1)) || (n === 32 && !league && ties === 8 && games.length === 16) ? SCW.play : SCH_KO[n];
    out.push({k: 'r' + n, t: round ? ar(n) : name, name, games, no: round && league ? n : 0});
  });
  const first = Math.min(...out.map(p => schMid(p.games)));
  rest.forEach(ev => { if(!league && fbKick(ev) < first) qual.push(ev); });
  let left = rest.filter(ev => qual.indexOf(ev) < 0);
  // the last rounds of a cup without their numbers: 4, 2 and 1 games, each part weeks after the other, after a round of 8 games: what they are is certain
  const parts = []; left.forEach((ev, i) => { if(!i || fbKick(ev) - fbKick(left[i - 1]) > SCH_GAP) parts.push([]); parts[parts.length - 1].push(ev); });
  if(!league && parts.map(x => x.length).join() === '4,2,1' && by.has(16) && by.get(16).length === 8){
    parts.forEach((games, i) => out.push({k: 'k' + i, t: SCH_KO[[125, 150, 200][i]], name: SCH_KO[[125, 150, 200][i]], games})); left = [];
  }
  const po = out.find(p => p.name === SCW.play);
  if(left.length && league && po){ po.games = po.games.concat(left).sort((a, b) => fbKick(a) - fbKick(b)); left = []; }   // R-971 one play-off, not two of the same name side by side
  if(left.length) out.push({k: 'rest', t: league ? SCW.play : SCW.rest, name: league ? SCW.play : SCW.rest, games: left});
  if(qual.length) out.push({k: 'qual', t: SCW.qual, name: SCW.qual, games: qual.sort((a, b) => fbKick(a) - fbKick(b))});
  out.sort((a, b) => a.no && b.no ? a.no - b.no : a.no && !b.no && league ? -1 : b.no && !a.no && league ? 1 : schMid(a.games) - schMid(b.games));
  // R-971 a knockout's rounds in their own order (Asia 2022: the east's semi-final was played months before the west's last sixteen)
  const ko = p => league ? -1 : ['r128', 'r64', 'r32', 'r16', 'r125', 'k0', 'r150', 'k1', 'r200', 'k2'].indexOf(p.k), kos = out.filter(p => ko(p) >= 0).sort((a, b) => ko(a) - ko(b));
  return out.map(p => ko(p) >= 0 ? kos.shift() : p);
}
// the part to open on: the one being played or the next one (by the middle of its games: one put off to spring does not hold it back); a finished season, its last
function schNow(parts, now){
  const i = parts.findIndex(p => schMid(p.games) + DAY_MS >= now && p.games.some(ev => !fbDone(ev, now)));
  return i < 0 ? parts.length - 1 : i;
}
// the wheel of a season's parts and the chosen one's games: v.part remembers the part, for this season only. mode 3 a club's months, 4 a league's rounds
function schView(v, season, parts, mode){
  const now = Date.now(), cur = schNow(parts, now), kept = v.part && v.part.s === season ? parts.findIndex(p => p.k === v.part.k) : -1, at = kept < 0 ? cur : kept, p = parts[at], left = x => Math.max(0, x.games.findIndex(ev => !fbDone(ev, Date.now())));
  const open = parts.some(x => x.games.some(ev => !fbDone(ev, now)));
  const btns = parts.map((x, i) => ({t: x.t, n: x.name, cls: open && i === cur ? 'nw' : '', act: () => { v.part = {s: season, k: x.k}; MP.r = left(x); mpRender(); }}));
  const groups = [{key: 'sch0', name: '', games: p.games, how: mode === 3 ? 3 : 2}];
  // a cup's last rounds are a game or two: the rounds before them follow, so its road to the final is read on one page
  if(mode === 4 && /^[rk]/.test(p.k) && !parts.some(x => x.no)) for(let i = at - 1, n = p.games.length; i >= 0 && n < 7 && parts[i].k !== 'qual'; i--){ groups.push({key: 'sch' + groups.length, name: parts[i].name, games: parts[i].games, how: 2}); n += parts[i].games.length; }
  return {focus: left(p), groups, btns, strip: at, cls: p.games.length > 9 && p.games.length < 13 ? 'low' : '', part: p};
}
const schWait = () => ({groups: [{key: 'sch', games: [], none: FB_W.loading}]});
function schLeague(v, id, season){
  const evs = schStore(id, season), ix = archWant('index.json');   // the index: the names of the clubs the page does not carry
  return evs === undefined || ix === undefined ? schWait() : evs && evs.length ? schView(v, season, schRounds(evs), 4) : null;
}
// the clubs of a season, by name; a league's current table gives each its place
function schClubs(id, season, sp){
  const evs = schStore(id, season), ix = archWant('index.json');
  if(evs === undefined || ix === undefined) return schWait();
  if(!evs) return null;
  const rows = sp && !sp.cup && String(sp.season) === season && Array.isArray(sp.table) ? sp.table.map(x => String(x.id)) : [], seen = new Map();
  evs.forEach(ev => ['Home', 'Away'].forEach(s => { const t = String(ev['id' + s + 'Team']); if(/^\d+$/.test(t) && !seen.has(t)) seen.set(t, fbNm(ev, s)); }));
  const list = [...seen.entries()].sort((a, b) => a[1].localeCompare(b[1], FB_EN ? 'en' : 'ar'));
  return {cls: 'clb', groups: [{key: 'clubs', games: list.map(([t, n]) => { const i = rows.indexOf(t);
    return mpItem(n, i < 0 ? '' : fw(SCW.ptsAt, ar(i + 1), mpPts(sp.table[i].pts)), () => mpGo({k: 'club', id: t}), t); }), none: FB_W.noData}]};
}
// a club's season: every competition it is in, by month. «2026» of a competition named by one year is the season that starts in it (AFC's 2022),
// except for a club that only plays in such (MLS)
function schClub(v, id){
  const ix = archWant('index.json'), t = ix && ix.teams && ix.teams[id];
  if(ix === undefined) return schWait();
  const lgs = ((t && t.leagues) || []).map(String).filter(x => /^\d+$/.test(x)).slice(0, 6), sps = lgs.map(lg => archWant('sports/' + lg + '.json'));
  if(!lgs.length || sps.every(x => x === null)) return null;
  if(sps.some(x => x === undefined)) return schWait();
  const split = sps.some(sp => honSeasons(sp).some(s => s.length > 4)), of = s => split && s.length === 4 ? s + '-' + (+s + 1) : s, all = new Map();
  sps.forEach((sp, i) => honSeasons(sp).forEach(s => { const k = of(s); if(!all.has(k)) all.set(k, []); all.get(k).push([lgs[i], s]); }));
  const list = [...all.keys()].sort((a, b) => b.localeCompare(a)).slice(v.skip || 0, 8 + (v.skip || 0));   // v.skip: the newest seasons it had no game in (R-962)
  if(!list.length) return null;
  const chosen = list.includes(v.season) ? v.season : list[0], files = all.get(chosen).map(([lg, s]) => schStore(lg, s)), i = list.indexOf(chosen), sub = fw(HW.gamesOf, honSeasonName(chosen));
  const go = (x, end) => ({t: honSeasonName(x), act: () => { v.season = x; v.part = null; v.end = end; MP.r = 0; mpRender(); }});   // the wheel goes on into the season before and after
  if(files.some(x => x === undefined)) return Object.assign(schWait(), {sub});
  const evs = [].concat(...files.filter(Boolean)).filter(ev => String(ev.idHomeTeam) === id || String(ev.idAwayTeam) === id).sort((a, b) => fbKick(a) - fbKick(b)), parts = schMonths(evs);
  if(!evs.length && !v.season && list[1]){ v.skip = (v.skip || 0) + 1; return schClub(v, id); }   // R-962 a club that is in none of our leagues this season opens on its last one here, not on an empty page
  if(v.end && parts.length){ v.part = {s: chosen, k: parts[v.end > 0 ? 0 : parts.length - 1].k}; v.end = 0; }   // from the year after: its last month; from the one before: its first
  const V = parts.length ? schView(v, chosen, parts, 3) : {groups: [{key: 'sch', games: [], none: FB_W.noData}], btns: [], strip: -1};
  if(list[i + 1]){ V.btns.unshift(go(list[i + 1], -1)); V.strip++; }
  if(list[i - 1]) V.btns.push(go(list[i - 1], 1));
  if(!parts.length){ V.btns.splice(list[i + 1] ? 1 : 0, 0, {t: honSeasonName(chosen), act: () => {}}); V.strip = list[i + 1] ? 1 : 0; }
  return Object.assign(V, {sub, chosen});
}
// a cup's phase when the archive has it whole: groups of three clubs or more, and nearly every club with every game of the matchdays before the
// one under way; a cup it holds only some games of (the Europa League of the followed clubs) has no table, never a wrong one
function schGroups(c){
  const p = c && c.phase, gs = ((p && p.groups) || []).filter(g => Array.isArray(g) && g.length), all = [].concat(...gs), want = Math.max(1, (+(p && p.md) || 0) - 1);
  return gs.length && gs.every(g => g.length > 2) && all.reduce((n, x) => n + Math.min(+x.p || 0, want), 0) >= .95 * all.length * want ? gs : [];
}
// a cup's league or group phase as its tables: AFC's two halves by the Gulf's clubs, the groups of a many-group phase by the club on top (the feed names no group)
function schPhase(id, c){
  const gs = schGroups(c), gulf = ['136013', '136022', '137721', '136015', '136016', '138050', '138029'];
  return gs.map((rows, i) => { const west = rows.some(x => gulf.includes(String(x.id)));
    const name = gs.length === 1 ? SCW.phase : id === '4719' && gs.length === 2 ? west ? SCW.west : SCW.east : fw(SCW.group, clubNm(rows[0].ar, rows[0].n, String(rows[0].id)));
    return Object.assign(mptGroup({id, rows, past: 1, name}), {key: 'g' + i}); });
}

// ---- R-952 «المباريات» in its own face: a league (its home, its rounds, its table, its clubs, its seasons), a club and a game. The page (src/template.html)
// has the words on top, the wheel, the keys and the plain cards; this part says what is in them and draws what is not a plain card.
(() => {
  const st = document.createElement('style');
  st.textContent = `
.pg-h{display:flex;height:100%}
.pg-h > div{display:flex;flex-direction:column;min-width:0}
.pg-a{flex:1}
.pg-t{flex:none;width:5.6rem;margin-inline-start:.32rem;background:var(--fbg);border-radius:.3rem;padding:.24rem .16rem .16rem}
#mp-list .pg-t h2{margin:0 .22rem .08rem}
#mp-list .pg-t ul{flex:1;flex-direction:column;flex-wrap:nowrap;margin:0}
.pg-t li{flex:1 1 0;max-height:.74rem;display:flex;align-items:center;padding:0 .22rem;border-radius:.2rem;font-size:.3rem;line-height:1.15}
.pg-t li.gp{margin-top:.16rem}
.pg-t i{font-style:normal;width:.46rem;color:var(--fl)}
.pg-t .cr{width:.44rem;height:.44rem;margin-inline-end:.18rem}
.pg-t span{flex:1;min-width:0}
.pg-t b{font-size:.34rem;font-weight:500;margin-inline-start:.14rem}
.pg-t .mine span{font-weight:500}
.pg-b{flex:1 1 0;min-height:2.4rem;display:flex;align-items:center;justify-content:space-between;background:var(--fbg);border-radius:.3rem;padding:0 .48rem}
.pg-b .tm{flex:0 1 3.3rem;min-width:2rem;text-align:center;font-size:.42rem;line-height:1.15}
.pg-b .tm.ln{font-size:.32rem}
#mp .pg-b .cr{display:block;width:1.5rem;height:1.5rem;margin:0 auto .18rem}
.pg-m{flex:1;white-space:nowrap;text-align:center;font-size:.3rem;color:var(--fs)}
.pg-m b{display:block;font:700 .92rem/1.2 'ThmanyahDisplay','Thmanyah',serif;color:var(--fi)}
.pg-m .mpl b{display:inline;font:inherit;font-weight:500;color:inherit}
#mp-list .pg-a h2{margin:.26rem 0 .14rem}
#mp-list ul.pg-s{flex:none;flex-wrap:nowrap}
.pg-s .mpg{flex:1 1 0;width:auto;margin-bottom:0;padding:.17rem .26rem;border-radius:.24rem}
.pg-s .mpw{font-size:.24rem}
.pg-s .mtm{min-height:.44rem;margin-top:.06rem;font-size:.29rem}
.pg-s .mtm.ln .nm{font-size:.26rem}
.pg-s .mtm .cr,.pg-s .mtm .crgap{width:.44rem;height:.44rem;margin-inline-end:.16rem}
.pg-s .mtm em{font-size:.34rem}
.pg-s .mpi{min-height:1.04rem;flex-direction:row}
.pg-s .mpi b{font-size:.3rem;font-weight:500}
.pg-s .mpi i{font-size:.24rem}
.pg-r{display:flex;flex:none}
.pg-r > div{flex:1;min-width:0;display:flex;flex-direction:column}
.pg-r > div + div{flex:2;margin-inline-start:.2rem}
.pg-r ul,.pg-r .mpg{flex:1}
.pg-g{background:var(--fbg);border-radius:.24rem;padding:.1rem .3rem;flex:1}
.pg-g p{display:flex;align-items:baseline;font-size:.29rem;line-height:1.45}
.pg-g i{font-style:normal;width:.4rem;color:var(--fl)}
.pg-g small{flex:1;font-size:.24rem;color:var(--fs);margin-inline-start:.16rem}
.pg-g b{font-weight:500;font-size:.32rem}
/* the seasons; a club's titles */
.pg-y ul .mpg{width:calc(20% - .2rem);min-height:1.2rem;text-align:center}
.pg-y .mpi i{font-size:.24rem;line-height:1.2}
#mp.pgs .mpi{min-height:2.26rem;padding:0 .36rem;border-radius:.3rem}
#mp.pgs .mpi .cr{width:1.1rem;height:1.1rem;margin-inline-end:.32rem}
#mp.clb .mpi{min-height:1.86rem}
#mp.clb .mpi .cr{width:1rem;height:1rem;margin-inline-end:.3rem}
#mp.clb .mpi b{font-size:.42rem;font-weight:500}
#mp.clb .mpi i{font-size:.3rem}
#mp.pgs .mpi b{font-size:.42rem;font-weight:500}
#mp.pgs .mpi b.ln{font-size:.34rem}
#mp.pgs .mpi p{font-size:.28rem;color:var(--fs)}
#mp.pgs .mpi i{font-size:.25rem}
/* a club */
#mp.pgc header{min-height:1.9rem}
#mp.pgc #mp-cr .cr{width:1.9rem;height:1.9rem;margin-inline-end:.44rem}
#mp.pgc #mp-h{font-size:1.04rem;line-height:1.1}
#mp.pgc #mp-h.ln{font-size:.7rem}
#mp.pgc #mp-age{font-size:.31rem}
#mp.pgc #mp-days{margin-top:.16rem}
#mp.pgc #mp-btns{position:absolute;top:1.66rem;left:.96rem;margin:0}
html[dir=ltr] #mp.pgc #mp-btns{left:auto;right:.96rem}
#mp.pgc #mp-btns button{margin:0;margin-inline-start:.2rem;padding:.13rem .34rem;font-size:.28rem}
.pg-c{display:flex;flex-direction:column;height:100%}
.pg-n{display:flex;flex:0 1 3.1rem;min-height:2.4rem}
.pg-n > *{background:var(--fbg);border-radius:.3rem}
.pg-x{flex:1 1 7.6rem;display:flex;align-items:center;justify-content:space-between;padding:0 .48rem;color:var(--fs);font-size:.29rem}
.pg-x b{display:block;font:700 .78rem/1.2 'ThmanyahDisplay','Thmanyah',serif;color:var(--fi);white-space:nowrap}
.pg-x .o{text-align:center;color:var(--fi);font-size:.34rem;max-width:3rem;line-height:1.15}
#mp .pg-x .cr{display:block;width:1.5rem;height:1.5rem;margin:0 auto .12rem}
.pg-x .mpl b{display:inline;font:inherit;font-weight:500;color:inherit}
.pg-u{flex:1 1 2.2rem;margin-inline-start:.2rem;display:flex;flex-direction:column;align-items:center;justify-content:center;color:var(--fs);font-size:.28rem}
.pg-u b{font:700 .92rem/1.15 'ThmanyahDisplay','Thmanyah',serif;color:var(--fi)}
#mp-list .pg-c h2{margin:.32rem 0 .16rem}
.pg-5{display:flex;flex:0 1 3.4rem;min-height:2.5rem;margin:0 -.1rem}
.pg-5 > div{flex:1 1 0;min-width:0;margin:0 .1rem;padding:.1rem;background:var(--fbg);border-radius:.3rem;display:flex;flex-direction:column;align-items:center;justify-content:center;text-align:center;font-size:.27rem;color:var(--fs);line-height:1.2}
.pg-5 .cr{width:1.04rem;height:1.04rem;margin-bottom:.1rem}
.pg-5 b{font-size:.44rem;font-weight:500;color:var(--fi);white-space:nowrap}
.mpr{font-size:.26rem}
/* a club's month: tall cards, five at a time */
.pg-k{display:flex;justify-content:center;height:6.4rem;max-height:calc(100% - .5rem);margin:0 -.12rem}
.pg-k > div{flex:1 1 0;min-width:0;max-width:5.6rem;margin:0 .12rem;padding:.24rem .2rem;background:var(--fbg);border-radius:.34rem;display:flex;flex-direction:column;align-items:center;text-align:center;font-size:.27rem;color:var(--fs)}
.pg-k .d{font-size:.3rem;line-height:1.2}
.pg-k .d b{display:block;font:700 .88rem/1.1 'ThmanyahDisplay','Thmanyah',serif;color:var(--fi)}
#mp .pg-k .cr{width:1.5rem;height:1.5rem;min-height:.7rem;flex:0 1 auto;margin:.2rem 0 .14rem}
.pg-k strong{font-size:.4rem;font-weight:500;color:var(--fi);line-height:1.15}
.pg-k strong.ln{font-size:.31rem}
.pg-k .t{margin-top:auto;font-size:.44rem;font-weight:500;color:var(--fi);white-space:nowrap}
.pg-k .t .mpl{font-size:.28rem}
.pg-k .l{font-size:.24rem;color:var(--fl);line-height:1.25}
.pg-w{text-align:center;color:var(--fs);font-size:.26rem;margin-top:.18rem}
/* head to head, and a game's lower blocks and goals */
.pg-v{display:flex;text-align:center;background:var(--fbg);border-radius:.3rem;padding:.2rem .4rem;margin-bottom:.24rem}
.pg-v .n,.pg-l .n{flex:1;font-size:.27rem;color:var(--fs)}
.pg-v .n b,.pg-l .n b{display:block;font:700 .84rem/1.15 'ThmanyahDisplay','Thmanyah',serif;color:var(--fi)}
.pg-l .nn{display:flex;text-align:center;margin-top:.14rem}
.pg-l .nn.sm .n b{font-size:.56rem}
.pg-l .nn.sm{margin:.02rem 0 .08rem}
.pg-s.ov .mpw i{display:none}   /* the heading says «last results»: the day has the line to itself */
.pg-b .pg-m{padding:0 .2rem}
.pg-l p{display:flex;align-items:center;font-size:.28rem;line-height:1.7}
.pg-l p i{font-style:normal;color:var(--fl);width:2.5rem;font-size:.26rem;white-space:nowrap}
.pg-l p span{flex:1;min-width:0;line-height:1.15;padding:0 .06rem}
.pg-l p b{width:1.2rem;text-align:center;font-size:.32rem;font-weight:500;white-space:nowrap}
.pg-l p span:last-child{text-align:end}
.pg-o{display:flex;margin-top:.12rem;font-size:.26rem;line-height:1.4}
.pg-o div{flex:1;min-width:0;text-align:start;padding:0 .16rem}
.pg-o div + div{text-align:end}
.pg-o p b{display:inline;font:inherit;font-weight:500;color:var(--fi);white-space:normal}`;
  oldStyle(st);
  document.head.appendChild(st);
})();
// which of the league's honours have data; knock: a cup of knockout rounds alone (no table to show)
function honHas(id){
  const sp = archWant('sports/' + id + '.json'), {list} = honChampList(id, sp), sc = honWant('scorers', id);
  return {knock: !!(sp && (sp.cup ? !schGroups(sp.cup).length : Array.isArray(sp.table) && !sp.table.length)), clubs: honSeasons(sp).length > 0, champs: list.length > 0, scorers: Object.keys((sc && sc.seasons) || {}).some(x => honTop(sc, x).length)};
}
const pgRows = sp => sp && !sp.cup && Array.isArray(sp.table) ? sp.table.filter(x => x && /^\d+$/.test(String(x.id)) && x.p > 0) : [];
const pgPlace = n => FB_W.places.split('|')[n - 1] || fw(FB_W.placeN, ar(n));
const pgAct = (act, more) => Object.assign({it: 1, idEvent: '', act}, more);   // a block that is not a plain card
const pgLn = n => n.length > 13 ? ' ln' : '';
const pgScore = ev => ar(+ev.intHomeScore) + ' - ' + ar(+ev.intAwayScore);
const pgOver = (ev, now) => fbDone(ev, now) && fbScored(ev);
const pgWdl = w => HW.wdl.split('|')['wdl'.indexOf(w)];
const pgNum = (k, n) => HW.nums.split('|')[k + (n > 1 && n < 11 ? 1 : 0)];   // the word a number takes: ٤٣ نقطة, ٥ نقاط
const pgName = (c, sp) => { const id = c.id ? String(c.id) : '', x = pgRows(sp).find(x => String(x.id) === id); return x ? clubNm(x.ar, x.n, id) : clubNm(c.ar, c.en || c.n, id); };   // a champion's name as the table has it, one name for a club everywhere
const pgWord = k => HW.words.split('|')[k];
// ---- the goals (goals/<league>/<season>.json, a file the archive may have): asked only for a finished game or a league's home; anything odd in it is as if there were none
function pgGoals(lg, season){
  const j = /^\d+$/.test(String(lg)) && honOk(season) ? archWant('goals/' + lg + '/' + season + '.json') : null;
  return j && j.players && typeof j.players === 'object' && (!j.lg || String(j.lg) === String(lg)) ? j : null;
}
const pgMan = (j, id) => { const p = j.players[id]; return p && (typeof p.ar === 'string' || typeof p.en === 'string') ? nbName(plNm(p)) : ''; };
function pgGoalHtml(ev){   // under the score, home at its side and away at the other: the scorer and his minutes
  const j = pgGoals(ev.idLeague, String(ev.strSeason || '')), list = j && j.ev && Array.isArray(j.ev[ev.idEvent]) ? j.ev[ev.idEvent] : [], by = {h: [], a: []};
  list.forEach(g => {
    if(!Array.isArray(g) || !by[g[1]] || !/^(1?\d)?\d(\+\d{1,2})?$/.test(String(g[0])) || !parseInt(g[0], 10)) return;   // 12, or «45+2» in added time
    const n = pgMan(j, String(g[2])), k = g[3] === 'o' ? HW.own : g[3] === 'p' ? HW.pen : '', at = ar(String(g[0])) + (k ? '\u00a0' + k : ''), was = by[g[1]].find(x => x.id === String(g[2]) && k !== HW.own && !x.own);
    if(!n) return;
    if(was) was.at.push(at); else by[g[1]].push({id: String(g[2]), n, at: [at], own: k === HW.own});
  });
  const side = k => `<div>${by[k].map(x => `<p><b>${esc(x.n)}</b> ${esc(x.at.join('، '))}</p>`).join('')}</div>`;
  return by.h.length + by.a.length ? `<div class="pg-o">${side('h')}${side('a')}</div>` : '';
}
// a league's top scorers of the season under way, while the goals are up to date with its last finished game (4 days)
function pgTop(id, season, lastMs){
  const j = pgGoals(id, season), to = j && Date.parse(j.through + 'T23:59:59Z');
  if(!j || !Array.isArray(j.top) || !(to >= lastMs - 4 * DAY_MS)) return [];
  return j.top.filter(t => Array.isArray(t) && +t[2] > 0 && pgMan(j, String(t[0]))).slice(0, 3).map(t => ({n: pgMan(j, String(t[0])), club: /^\d+$/.test(String(t[1])) ? teamNameOf(t[1]) : '', g: +t[2]}));
}
// ---- a league
// its views: 6 its home, 2 its games by round, 0 its table, 5 its clubs, 7 its seasons (1 the last results, when the archive has no schedule of it); with
// v.season a past season: 0 its table, 2 its games, 4 its scorers. Old 3 and 4 (the champions, the scorers) are the seasons
function pgLeague(v){
  const id = String(v.id), sp = archWant('sports/' + id + '.json'), cur = sp && honOk(sp.season) ? String(sp.season) : '', name = lgName(id), cr = mpBadge(id);
  if(v.season === cur) v.season = undefined;
  if(v.season) return Object.assign({title: name, cr}, pgPast(v, id, sp));
  const evs = cur ? schStore(id, cur) : sp === undefined ? undefined : null, has = honHas(id), seasons = pgSeasons(id, sp);
  const keys = [6, 2].concat(evs === null ? [1] : [], has.knock ? [] : [0], has.clubs ? [5] : [], seasons.length > 1 ? [7] : []);
  let tab = v.tab == null ? 6 : v.tab === 3 || v.tab === 4 ? 7 : v.tab;
  if(!keys.includes(tab)) tab = 6;
  const words = {6: pgWord(0), 2: pgWord(1), 1: FB_W.results, 0: pgWord(2), 5: pgWord(3), 7: pgWord(4)};
  const V = {title: name, cr, sub: cur ? esc(fw(HW.season, honSeasonName(cur))) : '', tabs: keys.map(k => ({t: words[k], k, on: k === tab, act: () => { v.tab = k; v.fseen = 0; MP.r = 0; mpRender(); }}))};
  if(tab === 6) return Object.assign(V, pgHome(v, id, sp, cur, evs));
  if(tab === 2){ const q = cur && schLeague(v, id, cur);
    if(q && q.part){ const m = q.part.games.some(ev => !fbDone(ev, Date.now())) && markOf(q.part.games[0]); if(m) q.sub = V.sub + SEP + esc(fw(FB_W.allOn, m.mark)); }
    return Object.assign(V, q || mpLeagueBase(v, id, 2)); }
  if(tab === 5) return Object.assign(V, cur && schClubs(id, cur, sp) || mpLeagueBase(v, id, 0));
  if(tab === 7) return Object.assign(V, {cls: 'pgs', sub: esc(HW.seasonsSub)}, pgSeasonsView(v, id, sp, seasons));
  if(tab === 0){
    const gs = sp && sp.cup ? schPhase(id, sp.cup) : [], rows = pgRows(sp), even = rows.length && rows.every(x => x.p === rows[0].p);
    if(gs.length) return Object.assign(V, pgGroups(v, gs));
    if(even) V.sub = esc(fw(HW.after, ar(rows[0].p)));
  }
  return Object.assign(V, mpLeagueBase(v, id, tab));
}
// a cup's groups as tables: two or three are words on top, more of them one under the other
function pgGroups(v, gs){
  if(gs.length === 1 || gs.length > 3) return {cls: 'tb', groups: gs.map(g => Object.assign(g, {name: gs.length > 1 ? g.name : ''})), focus: gs.length === 1 ? gs[0].focus : 0};
  const at = Math.min(v.g || 0, gs.length - 1);
  return {cls: 'tb', seg: 1, strip: at, btns: gs.map((g, i) => ({t: g.name, act: () => { v.g = i; MP.r = 0; mpRender(); }})), groups: [Object.assign(gs[at], {name: ''})], focus: gs[at].focus};
}
// the league's home: the game that matters now, the last results (or what is on now), the last champions, ten rows of the table with his club among them
function pgHome(v, id, sp, cur, evs){
  const now = Date.now(), of = ev => String(ev.idLeague) === id, own = fbGames().filter(of), res = evs ? null : archWant('results/' + id + '.json');
  let all = evs || own.concat(archNew(own, ((sp && sp.next) || []).concat((res && res.results) || []).map(g => archEv(g)).filter(Boolean)));
  if(evs){ const old = evs; all = old.concat(archNew(old, own.filter(ev => !cur || !ev.strSeason || String(ev.strSeason) === cur))); }
  all = all.filter(ev => !calledOff(ev)).sort((a, b) => fbKick(a) - fbKick(b));
  const T = pgRows(sp).length ? pgRows(sp) : (g => g.length === 1 ? g[0] : [])(schGroups(sp && sp.cup)), place = t => T.findIndex(x => String(x.id) === String(t)) + 1, rank = ev => (place(ev.idHomeTeam) || 40) + (place(ev.idAwayTeam) || 40);
  const best = list => list.slice().sort((a, b) => (fbMine(b) - fbMine(a)) || rank(a) - rank(b) || fbKick(a) - fbKick(b));
  const live = best(all.filter(ev => fbLive(ev, now))), soon = all.filter(ev => fbKick(ev) > now), done = all.filter(ev => pgOver(ev, now)).reverse(), parts = evs && evs.length ? schRounds(evs) : [], part = parts.length ? parts[schNow(parts, now)] : null;
  const near = soon.length ? soon.filter(ev => part && part.games.includes(ev) || (ev.intRound === soon[0].intRound && fbKick(ev) < fbKick(soon[0]) + 7 * DAY_MS)) : [];
  const hero = live[0] || soon.find(fbMine) || best(near)[0] || soon[0] || done[0], rows = [], draw = [];
  const put = x => rows.push(x) - 1;
  // the results of the newest round, his clubs' and the top ones first; games on now take their place
  const on = live.filter(ev => ev !== hero).slice(0, 3), newest = done.filter(ev => ev.intRound === done[0].intRound && fbKick(ev) > fbKick(done[0]) - 14 * DAY_MS);
  let three = on.length ? on : best(newest).slice(0, 3); if(!on.length && three.length < 3) three = three.concat(done.filter(ev => !three.includes(ev)).slice(0, 3 - three.length));
  three = three.filter(ev => ev !== hero);
  if(!on.length) three.sort((a, b) => fbKick(a) - fbKick(b));
  const champs = honChampList(id, sp).list, top = done.length ? pgTop(id, cur, fbKick(done[0])) : [], mine = T.findIndex(x => fbFollowed(x.id));
  const sameRound = three.length && three.every(ev => ev.intRound === three[0].intRound) ? fbRoundNo(three[0]) : '';
  if(hero) draw.push(put(hero));
  three.forEach(ev => put(ev));
  const seasons = honSeasons(sp), cards = (top.length ? champs.slice(0, 1) : champs.slice(0, 3)).map(c => put(mpItem(pgName(c, sp), honSeasonName(c.s), pgChampAct(id, c, seasons), c.id ? String(c.id) : '')));
  // ten rows: the first ten, or the first ones, a gap, and his club with its two neighbours
  let idx = T.slice(0, 10).map((x, i) => i);
  if(mine > 9){ const at = Math.min(mine, T.length - 2); idx = [0, 1, 2, 3, 4, 5, 6, at - 1, at, at + 1]; }
  const tr = idx.map(i => put(pgAct(() => mpGo({k: 'club', id: String(T[i].id)}))));
  const no = part && part.no, last = Math.max(0, ...parts.map(p => p.no || 0));
  const V = {rows, focus: 0, sub: [no ? last > no && last < 61 ? fw(HW.roundOf, ar(no), ar(last)) : fw(FB_W.round, ar(no)) : part && !/^m|^\d/.test(part.k) ? part.name : '', cur ? fw(HW.season, honSeasonName(cur)) : ''].filter(Boolean).map(esc).join(SEP)};
  if(!rows.length) return Object.assign(V, {rows: null, groups: [{key: 'h', games: [], none: sp === undefined || evs === undefined || !MATCHES_LOADED ? FB_W.loading : FB_W.noData}]});
  V.draw = () => {
    let n = hero ? 1 : 0;
    const a = (hero ? pgHero(hero, now, place) : '')
      + (three.length ? `<h2>${on.length ? HW.liveNow : FB_W.last}${sameRound && !on.length ? ` <small>${esc(sameRound)}</small>` : ''}</h2><ul class="pg-s${on.length ? '' : ' ov'}">${three.map(ev => mpRow(ev, now, n++, 2)).join('')}</ul>` : '');
    const c = cards.length ? `<h2>${top.length ? HW.champ1 : HW.champs3}</h2><ul class="pg-s">${cards.map(i => mpItemRow(rows[i], i)).join('')}</ul>` : '';
    const s = top.length ? `<h2>${HW.scorers2}</h2><div class="pg-g">${top.map((x, i) => `<p><i>${ar(i + 1)}</i>${esc(x.n)}<small>${esc(x.club)}</small><b>${ar(x.g)}</b></p>`).join('')}</div>` : '';
    return `<div class="pg-h"><div class="pg-a" data-c="a">${a}${top.length ? `<div class="pg-r">${c ? `<div>${c}</div>` : ''}<div>${s}</div></div>` : c}</div>`
      + (tr.length ? `<div class="pg-t" data-c="b"><h2>${pgWord(2)}</h2><ul>${tr.map((i, k) => { const x = T[idx[k]], t = String(x.id);
        return `<li class="${k && idx[k] > idx[k - 1] + 1 ? 'gp ' : ''}${fbFollowed(t) ? 'mine' : ''}${mpSel(i)}" data-r="${i}"><i>${ar(idx[k] + 1)}</i>${mpCr(t)}<span>${esc(clubNm(x.ar, x.n, t))}</span><b>${ar(+x.pts || 0)}</b></li>`; }).join('')}</ul></div>` : '') + '</div>';
  };
  return V;
}
const pgChampAct = (lg, c, seasons) => () => seasons.includes(String(c.s)) ? mpGo({k: 'league', id: lg, season: String(c.s)}) : c.id && mpGo({k: 'club', id: String(c.id)});
function pgHero(ev, now, place){
  const side = s => { const t = String(ev['id' + s + 'Team']), n = nbName(fbNm(ev, s)); return `<div class="tm${pgLn(n)}">${mpCr(t, 1)}${esc(n)}</div>`; };
  const live = fbLive(ev, now), over = fbDone(ev, now), k = fbKick(ev), h = place(ev.idHomeTeam), a = place(ev.idAwayTeam), m = !over && markOf(ev);
  return `<div class="pg-b${mpSel(0)}" data-r="0">${side('Home')}<div class="pg-m">${live ? mpLive(ev, now) : over ? HW.lastGame + SEP + esc(mpDMY(k)) : esc(mpDM(k))}`
    + `<b class="mpk">${(live || over) && fbScored(ev) ? pgScore(ev) : over ? FB_W.ended : timeTbd(ev) ? esc(mpDW(fbDayOf(k))) : mpClk(k)}</b>`
    + `${[live || over ? '' : mpLeft(k), h && a && h < 21 && a < 21 ? fw(HW.versus, pgPlace(h), pgPlace(a)) : ''].filter(Boolean).map(esc).join(SEP)}${m ? `<div>${esc(m.mark)}</div>` : ''}</div>${side('Away')}</div>`;
}
// ---- the seasons: every one the archive, the champions' list or the scorers' list knows, newest first: its champion, its top scorer
function pgSeasons(id, sp){
  const {list} = honChampList(id, sp), sc = honWant('scorers', id), all = new Set(honSeasons(sp).concat(list.map(c => String(c.s)), Object.keys((sc && sc.seasons) || {}).filter(x => honOk(x) && honTop(sc, x).length)));
  return [...all].sort((a, b) => b.localeCompare(a));
}
function pgScorer(sc, x){ const t = honTop(sc, x); return t.length === 1 ? fw(HW.scorer, plNm(t[0]), ar(+t[0].goals)).replace(/ (?=\S+$)/, '\u00a0') : ''; }
function pgSeasonsView(v, id, sp, seasons){
  const {list} = honChampList(id, sp), sc = honWant('scorers', id), arch = honSeasons(sp), cur = sp ? String(sp.season) : '', T = pgRows(sp), rows = [];
  seasons.forEach(x => {
    const c = list.find(c => String(c.s) === x), now = x === cur && !c && Date.now() < Date.UTC(+x.slice(-4), x.length > 4 ? 7 : 12, 1), lead = now && T[0], goals = pgScorer(sc, x), tops = honTop(sc, x).length > 1;
    const t = c ? pgName(c, sp) : now ? HW.nowS : honSeasonName(x);
    const act = x === cur ? () => { v.tab = 6; v.fseen = 0; MP.r = 0; mpRender(); } : arch.includes(x) || tops ? () => mpGo({k: 'league', id, season: x, tab: arch.includes(x) ? undefined : 4}) : () => c && c.id && mpGo({k: 'club', id: String(c.id)});
    rows.push(pgAct(act, {p: c || now ? honSeasonName(x) : '', t, cr: c && c.id ? String(c.id) : lead ? String(lead.id) : '', sub: lead ? fw(HW.leader, clubNm(lead.ar, lead.n, String(lead.id)), mpPts(lead.pts)) : goals || (c ? honHow(c) : '')}));
  });
  const src = [list.length ? list.some(c => /wikipedia/.test(String(c.src || ''))) ? HW.srcChampsWp : HW.srcChamps : '', rows.some((x, i) => honTop(sc, seasons[i]).length) ? HW.srcScorers : ''].filter(Boolean);
  return {rows, draw: () => `<section><ul>${rows.map((x, i) => `<li class="mpg mpi${mpSel(i)}" data-r="${i}">${mpCr(x.cr, 1)}<div>${x.p ? `<p>${esc(x.p)}</p>` : ''}<b class="${x.t.length > 16 ? 'ln' : ''}">${esc(x.t)}</b>${x.sub ? `<i>${esc(x.sub)}</i>` : ''}</div></li>`).join('')}</ul>${src.map(x => `<div class="mpsrc">${esc(x)}</div>`).join('')}</section>`};
}
// a past season on its own page: its table (home and away counted from its games), its games by round, its scorers
function pgPast(v, id, sp){
  const s = v.season, f = archWant('sports/' + id + '/' + s + '.json'), sc = honWant('scorers', id), ch = honChampList(id, sp).list.find(c => String(c.s) === s) || (f && f.champ), rows = pgRows(f), gs = schGroups(f && f.cup), top = honTop(sc, s), known = honSeasons(sp).includes(s);
  const keys = (rows.length || gs.length || (f === undefined && known) ? [0] : []).concat(known ? [2] : [], top.length > 1 ? [4] : []), tab = keys.includes(v.tab) ? v.tab : keys[0], how = honHow(f && f.champ || ch || {}), best = pgScorer(sc, s);
  const V = {sub: [fw(HW.season, honSeasonName(s)), ch ? fw(HW.champIs, pgName(ch, sp)) : '', how, best].filter(Boolean).map(esc).join(SEP),
    tabs: keys.map(k => ({t: k === 0 ? pgWord(2) : k === 2 ? pgWord(1) : FB_W.scorers, k, on: k === tab, act: () => { v.tab = k; v.fseen = 0; MP.r = 0; mpRender(); }}))};
  const results = () => ((f && f.results) || []).map(g => archEv(g)).filter(Boolean).sort((a, b) => fbKick(a) - fbKick(b)), none = [{key: 't', games: [], none: f === undefined ? FB_W.loading : FB_W.noData}];
  if(tab === 4) return Object.assign(V, {groups: [{key: 's', games: top.map((t, i) => mpItem(plNm(t), honGoals(+t.goals), t.team ? () => mpGo({k: 'club', id: String(t.team)}) : null, t.team ? String(t.team) : '')), foot: HW.srcScorers}]});
  if(tab === 2){ const q = schLeague(v, id, s), r = q ? [] : results(); return Object.assign(V, q || (r.length ? schView(v, s, schRounds(r), 4) : {groups: none})); }
  if(gs.length) return Object.assign(V, pgGroups(v, schPhase(id, f.cup)));
  if(!rows.length) return Object.assign(V, {groups: none});
  const T = pgSplit(rows, results()), g = mptGroup({id, rows: T, past: 1, champ: ch && ch.id, champW: HW.champMark, view: v.tv});
  return Object.assign(V, {cls: 'tb', groups: [g], focus: g.focus}, mptWords(g, k => { v.tv = k; mpRender(); }));
}
// each club's home and away counts [played, w, d, l, gf, ga, pts] from the season's games, only when they are all there
function pgSplit(rows, games){
  const by = {}, add = (t, k, a, b) => { const c = (by[t] = by[t] || {hm: [0, 0, 0, 0, 0, 0, 0], aw: [0, 0, 0, 0, 0, 0, 0]})[k]; c[0]++; c[a > b ? 1 : a === b ? 2 : 3]++; c[4] += a; c[5] += b; c[6] += a > b ? 3 : a === b ? 1 : 0; };
  games.filter(fbScored).forEach(ev => { const h = +ev.intHomeScore, a = +ev.intAwayScore; add(ev.idHomeTeam, 'hm', h, a); add(ev.idAwayTeam, 'aw', a, h); });
  return rows.every(x => { const c = by[x.id]; return c && c.hm[0] + c.aw[0] === +x.p; }) ? rows.map(x => Object.assign({}, x, by[x.id])) : rows;
}
// ---- a club: 0 its home, 1 its games by month, 2 its last results (when the archive has no schedule of it), 3 its titles, 4 its meetings with another club
function pgClub(v){
  const id = String(v.id), j = archWant('teams/' + id + '.json'), name = teamNameOf(id, j), now = Date.now(), {coming, last} = mpClubGames(id, j, now), other = ev => String(ev.idHomeTeam) === id ? 'Away' : 'Home';
  // «المواجهات» is with the club it was opened from, else with the first of its next and last opponents the archive has meetings with (R-962: the next one alone had none for 127 clubs)
  const met = t => { const h = archWant('h2h/' + [id, t].sort((a, b) => a - b).join('-') + '.json'); return h === undefined ? undefined : !!(h && (h.meetings || []).length); };
  const opp = [coming[0], last[0]].concat(coming.slice(1, 4), last.slice(1, 4)).filter(Boolean).map(ev => String(ev['id' + other(ev) + 'Team'])).filter((t, i, a) => /^\d+$/.test(t) && a.indexOf(t) === i);
  const vs = String(v.vs || (v.tab === 4 ? opp.find(t => met(t) !== false) : '') || opp[0] || ''), wait = j === undefined ? FB_W.loading : FB_W.noData;
  const sch = schClub(v, id), titles = honClub(id, j), keys = [0, 1].concat(sch ? [] : [2], titles.length ? [3] : [], /^\d+$/.test(vs) ? [4] : []), tab = keys.includes(v.tab) ? v.tab : 0;
  const L = pgClubLeague(id, j), won = honLastTitle(id, j), btns = [mpClubBtn(id, j)], see = {t: fw(FB_W.see, teamNameOf(vs)), act: () => mpGo({k: 'club', id: vs, vs: id})};
  const V = {title: name, cr: mpCr(id, 1), tabs: keys.map(k => ({t: FB_W.cTabs.split('|')[k], k, on: k === tab, act: () => { v.tab = k; v.fseen = 0; MP.r = 0; mpRender(); }})),
    sub: [L ? fw(FB_W.inLg, pgPlace(L.i + 1), lgName(L.lg)) : '', won ? fw(FB_W.lastTitle, lgName(won.lg), ar(won.s)) : ''].filter(Boolean).map(esc).join(SEP)};
  if(tab === 1) return Object.assign(V, sch ? pgMonth(v, id, sch, now) : {groups: [{key: 'n', games: coming, how: 3, none: wait}]});
  if(tab === 2) return Object.assign(V, {groups: [{key: 'last', games: last, how: 3, none: wait}]});
  if(tab === 3) return Object.assign(V, {groups: titles});
  if(tab === 4){
    const h = archWant('h2h/' + [id, vs].sort((a, b) => a - b).join('-') + '.json'), ms = ((h && h.meetings) || []).map(g => archEv(g)).filter(Boolean), r = h2hAll(id, vs);
    return Object.assign(V, {btns: [see], groups: [{key: 'h2h', name: fw(FB_W.h2h, teamNameOf(vs)), html: r ? `<div class="pg-v">${pgNums(r, name, teamNameOf(vs))}</div>` : '', games: ms, how: 2, none: h === undefined ? FB_W.loading : FB_W.noData}]});
  }
  if(v.vs) btns.push(see);
  // its home: the next game, four numbers of its league, the last five
  const nx = coming[0], five = last.slice(0, 5), rows = [], n = L && L.rows[L.i], num = n ? [[+n.pts, pgNum(0, n.pts)], [+n.w, fw(HW.winsW.split('|')[n.w > 1 && n.w < 11 ? 1 : 0], ar(+n.p || 0))], [+n.gf, pgNum(2, n.gf)], [+n.ga, pgNum(4, n.ga)]] : [];
  if(nx) rows.push(nx);
  num.forEach(() => rows.push(pgAct(() => mpGo({k: 'league', id: L.lg, tab: 0}))));
  rows.push(...five);
  if(!rows.length) return Object.assign(V, {btns, groups: [{key: 'n', games: [], none: wait}]});
  return Object.assign(V, {cls: 'pgc', btns, rows, draw: () => {
    let i = 0;
    const next = ev => { const s = other(ev), k = fbKick(ev), live = fbLive(ev, now), t = fbNm(ev, s);
      return `<div class="pg-x${mpSel(i)}" data-r="${i++}"><div><div>${live ? mpLive(ev, now) : esc(fw(HW.nextIn, mpLeft(k)))}</div><b class="mpk">${live && fbScored(ev) ? pgScore(ev) : timeTbd(ev) ? esc(mpDW(fbDayOf(k))) : mpClk(k)}</b>`
        + `<div>${esc(mpDM(k) + SEP + (s === 'Away' ? FB_W.tHome : FB_W.tAway))}</div></div><div class="o">${mpCr(String(ev['id' + s + 'Team']), 1)}${esc(nbName(t))}</div></div>`; };
    const top = (nx ? next(nx) : '') + num.map(([x, w]) => `<div class="pg-u${mpSel(i)}" data-r="${i++}"><b>${ar(x || 0)}</b>${esc(w)}</div>`).join('');
    const gap = five.some(ev => mpCr(String(ev['id' + other(ev) + 'Team']))) ? '<span class="cr"></span>' : '', one = ev => { const s = other(ev), a = +ev['int' + (s === 'Away' ? 'Home' : 'Away') + 'Score'], b = +ev['int' + s + 'Score'];
      return `<div class="${mpSel(i)}" data-r="${i++}">${mpCr(String(ev['id' + s + 'Team']), 1) || gap}<span>${esc(nbName(fbNm(ev, s)))}</span><b>${ar(a)} - ${ar(b)}</b><span class="mpr ${a > b ? 'w' : a < b ? 'l' : 'd'}">${pgWdl(a > b ? 'w' : a < b ? 'l' : 'd')}</span></div>`; };
    return `<div class="pg-c">${top ? `<div class="pg-n">${top}</div>` : ''}${five.length ? `<h2>${five.length === 5 ? FB_W.last5 : FB_W.last}</h2><div class="pg-5">${five.map(one).join('')}</div>` : ''}</div>`;
  }});
}
function pgClubLeague(id, j){   // the league whose table (the archive's) has the club: {lg, rows, i}; the one with the most games played
  let best = null;
  clubLgs(id, j).forEach(lg => {
    const rows = pgRows(archWant('sports/' + lg + '.json')), i = rows.findIndex(x => String(x.id) === id);
    if(i >= 0 && (!best || +rows[i].p > +best.rows[best.i].p)) best = {lg, rows, i};
  });
  return best;
}
// the months: tall cards side by side; with more than five the row moves by whole cards, and says which of them it is on
function pgMonth(v, id, q, now){
  if(!q.part) return q;
  const games = q.part.games;
  return Object.assign(q, {cls: '', groups: null, rows: games, line: 1, draw: () => {
    const lo = v.lo = Math.max(0, Math.min(games.length - 5, Math.max(MP.r - 4, Math.min(MP.r, v.lo || 0))));
    return `<div class="pg-k">${games.slice(lo, lo + 5).map((ev, k) => {
      const i = lo + k, home = String(ev.idHomeTeam) === id, s = home ? 'Away' : 'Home', ms = fbKick(ev), n = nbName(fbNm(ev, s)), sc = (fbDone(ev, now) || fbLive(ev, now)) && fbScored(ev), a = +ev['int' + (home ? 'Home' : 'Away') + 'Score'], b = +ev['int' + s + 'Score'], w = a > b ? 'w' : a < b ? 'l' : 'd';
      const gap = games.some(ev => mpCr(String(ev.idHomeTeam) === id ? ev.idAwayTeam : ev.idHomeTeam)) ? '<span class="cr"></span>' : '';
      return `<div class="${mpSel(i)}" data-r="${i}"><div class="d"><b>${ar(+fbDayOf(ms).slice(8))}</b>${esc(FMT_WEEKDAY.format(new Date(ms)))}</div>${mpCr(String(ev['id' + s + 'Team']), 1) || gap}<strong class="${pgLn(n)}">${esc(n)}</strong><div>${home ? FB_W.tHome : FB_W.tAway}</div>`
        + `<div class="t mpk">${sc ? ar(a) + ' - ' + ar(b) : timeTbd(ev) ? `<small>${FB_W.tbd}</small>` : mpState(ev, now)}</div>${fbLive(ev, now) && sc ? `<div>${mpLive(ev, now)}</div>` : sc ? `<div class="mpr ${w}">${pgWdl(w)}</div>` : ''}<div class="l">${fbRoundHtml(ev).replace(' <small class="rd">', '<br><small>')}</div></div>`;
    }).join('')}</div>${games.length > 5 ? `<div class="pg-w">${esc(fw(HW.nth, ar(MP.r + 1), ar(games.length)))}</div>` : ''}`;
  }});
}
// its titles, a group for each competition: the season and how it was won; the count only when that competition's list is whole, and with the year the list starts at (R-973: a club's own count may go further back). Then the seasons the league's top scorer was its own
function honClub(id, j){
  const out = [], best = [];
  clubLgs(id, j).forEach(lg => {
    const sp = archWant('sports/' + lg + '.json'), {list, file} = honChampList(lg, sp), won = list.filter(c => String(c.id || '') === id), sc = honWant('scorers', lg), has = honSeasons(sp);
    const n = file && file.complete && file.titles && +file.titles[id];
    if(won.length) out.push({key: 'hon' + lg, cls: 'pg-y', nameHtml: esc(lgName(lg)) + ` <small>${esc(n > 0 && file.first ? fw(HW.titlesLast, honTitles(n), ar(+String(file.first).slice(0, 4)), honSeasonName(won[0].s)) : fw(HW.lastTitle, honSeasonName(won[0].s)))}</small>`,
      games: won.map(c => mpItem(honSeasonName(c.s), honHow(c), pgChampAct(lg, has.includes(String(c.s)) ? c : {}, has))), foot: won.some(c => /wikipedia/.test(String(c.src || ''))) ? HW.srcChampsWp : HW.srcChamps});
    // «هدّاف الدوري»: the seasons whose lone top scorer the scorers file gives this club
    Object.keys((sc && sc.seasons) || {}).filter(honOk).sort().reverse().forEach(x => { const t = honTop(sc, x); if(t.length === 1 && String(t[0].team || '') === id) best.push(mpItem(plNm(t[0]), [honSeasonName(x), honGoals(+t[0].goals), lgName(lg)].join(SEP), () => mpGo({k: 'league', id: lg, season: x, tab: 4}))); });
  });
  return out.concat(best.length ? [{key: 'top', name: FB_W.scorers, games: best, foot: HW.srcScorers}] : []);
}
const pgNums = (r, a, b) => [[r.a, fw(HW.wonBy, a)], [r.d, pgWdl('d')], [r.b, fw(HW.wonBy, b)]].map(([n, t]) => `<div class="n"><b>${ar(n)}</b>${esc(t)}</div>`).join('');
// ---- a game: {goals, low}: the goals under its score; the two clubs' meetings in numbers and the last ones, one block beside «مع الصلاة» or two when it is over
function pgGame(ev, now){
  const h = String(ev.idHomeTeam), a = String(ev.idAwayTeam), over = pgOver(ev, now), r = h2hAll(h, a), out = {goals: over ? pgGoalHtml(ev) : '', low: ''};
  if(!r) return out;
  const j = archWant('h2h/' + [h, a].sort((x, y) => x - y).join('-') + '.json'), ms = j.meetings.map(g => archEv(g)).filter(g => g && fbScored(g) && g.idEvent !== String(ev.idEvent)).slice(0, over ? 4 : 3);
  const list = ms.map(g => `<p><i>${esc(FMT_DM.format(new Date(fbKick(g))) + ' ' + ar(+fbDayOf(fbKick(g)).slice(0, 4)))}</i><span>${esc(nbName(fbNm(g, 'Home')))}</span><b>${pgScore(g)}</b><span>${esc(nbName(fbNm(g, 'Away')))}</span></p>`).join('');
  const head = `<h2>${HW.meets} <small>${esc(fw(HW.meetsN, qty(r.n, UNIT.game)))}</small></h2>`, nums = sm => `<div class="nn${sm}">${pgNums(r, fbNm(ev, 'Home'), fbNm(ev, 'Away'))}</div>`;
  out.low = over ? `<div class="pg-l">${head}${nums('')}</div>` + (list ? `<div class="pg-l"><h2>${HW.lastMeets}</h2>${list}</div>` : '') : `<div class="pg-l">${head}${nums(' sm')}${list}</div>`;
  return out;
}

// ---- 4.4 beta 2 «رياضي»: the top of every league the person follows, from the files the TV already has: the archive's sports/<id>.json
// (a league's table, computed from its games), else TheSportsDB's table of the season the page's games say. Never invented: a league with
// neither is left out; a cup has no table. {ready, leagues: [{id, name, season, round, asOf, src, rows: [{rank, id, name, pts, p, crest?}]}]};
// ready is false while a file is still asked (the card is drawn again when it answers: archDrawn)
const spWithCrest = r => { const c = spCrestOf(r.id); return c ? Object.assign(r, {crest: c}) : r; };   // the real crest when the page has it, else no field
function spTops(n){
  n = Math.max(1, Math.min(+n || 3, 10));
  let ready = true;
  const ids = [...new Set(CONFIG.leagues.map(x => catId(x) || (LEAGUE_DATA[x] && ((LEAGUE_DATA[x].events || []).find(e => e && e.idLeague) || {}).idLeague)).filter(Boolean).map(String))];
  const leagues = [];
  ids.forEach(id => {
    const sp = archWant('sports/' + id + '.json');
    if(sp === undefined){ ready = false; return; }
    const own = sp && !sp.cup && Array.isArray(sp.table) ? sp.table.filter(r => r && /^\d+$/.test(String(r.id)) && +r.p > 0) : [];
    if(own.length){
      const last = ((sp.last || []).map(g => g && g.t).filter(Boolean).sort().pop()) || sp.updated || '';
      leagues.push({id, name: lgName(id), season: String(sp.season || ''), round: Math.max(...own.map(r => +r.p || 0)), asOf: last, src: 'archive',
        rows: own.slice(0, n).map((r, i) => spWithCrest({rank: i + 1, id: String(r.id), name: clubNm(r.ar, r.n, String(r.id)), pts: +r.pts || 0, p: +r.p || 0}))});
      return;
    }
    if(sp && sp.cup) return;
    const g = fbGames().find(ev => String(ev.idLeague) === id && ev.strSeason), u = g ? tableUrl(id, String(g.strSeason)) : '';
    const t = u ? archWant(u) : null;
    if(t === undefined){ ready = false; return; }
    const rows = ((t && Array.isArray(t.table) && t.table) || []).filter(x => x && /^\d+$/.test(String(x.idTeam)) && +x.intRank > 0 && +x.intPlayed > 0)
      .sort((a, b) => +a.intRank - +b.intRank);
    if(rows.length) leagues.push({id, name: lgName(id), season: String(g.strSeason), round: Math.max(...rows.map(x => +x.intPlayed || 0)), asOf: String(rows[0].dateUpdated || ''),
      src: 'thesportsdb', rows: rows.slice(0, n).map(x => spWithCrest({rank: +x.intRank, id: String(x.idTeam), name: teamAr(x.strTeam, String(x.idTeam)), pts: +x.intPoints || 0, p: +x.intPlayed || 0}))});
  });
  return {ready, leagues};
}

// ---- «الملعب»: the football home of 4.4 (#football=1&sport=1), the owner's picture of 26 Dec. The home before it (above) stays whole: a TV with 4.3 opens this page too (HomePage) and asks for that one.
// The team's own game large (before, live, just after), beside it what is live now and the table. Nothing is asked for that the page's games do not ask for already, at their own pace: the
// table is the archive's file of one league (fsLoad, called by loadMatches). The launcher draws the top line, and has the focus, the keys and what OK opens (FootballFocus).
(() => {
  const st = document.createElement('style');
  st.textContent = `
/* ---- «الملعب» (#sport=1): the approved picture (26 Dec): the team's game large, what is live and the table beside it; 1080p lengths × --u, --b the TV's letters, --c the same for what is large already */
#fs{position:fixed;top:0;right:0;bottom:0;left:0;color:var(--fi);font-weight:400;--b:1;--c:1;--fi:#FBF7EF;--fs:rgba(251,247,239,.78);--sc:rgba(30,29,33,.9);--sg:rgba(12,10,14,.12);--st:rgba(12,10,14,.42);--sm:rgba(251,247,239,.13)}
html.fb-light #fs{--fi:#14161A;--fs:#3A3E46;--sc:rgba(247,246,244,.92);--sg:rgba(244,243,241,.12);--st:rgba(244,243,241,.42);--sm:rgba(20,22,26,.1)}
/* #glass=1 (the home of 4.4): the launcher draws the cards' ground, soft glass over its own photo, and the shade (SportGlass): here only the words, and the card with the focus. They come together (fsBox) */
html.fsgl #fs{opacity:0}html.fsgl #fs.on{opacity:1;transition:opacity .2s}html.fsgl.lowram #fs.on{transition:none}
html.fsgl .fscd:not(.f){background:none;--fi:#fff;--fs:rgba(255,255,255,.9);text-shadow:0 1px calc(var(--u)*10) rgba(20,16,40,.35)}html.fsgl.lowram .fscd{text-shadow:none}html.fsgl #fs-sh{display:none}
#fs-sh{position:absolute;top:0;right:0;left:0;height:calc(var(--u)*832);background:linear-gradient(var(--st),var(--sg) 45%,var(--sg) 76%,transparent)}
.fscd{position:absolute;box-sizing:border-box;background:var(--sc);border-radius:calc(var(--u)*36);overflow:hidden;transition:transform .2s cubic-bezier(.2,.8,.2,1);font-size:calc(var(--u)*33*var(--b))}
html.lowram .fscd{transition:none}
.fscd.f{transform:scale(1.03);color:var(--fi);background:#F3EFE6;box-shadow:0 22px 44px rgba(0,0,0,.42);--fi:#1D1A16;--fs:rgba(29,26,22,.74);--sm:rgba(29,26,22,.12)}   /* the house's focus: a solid soft white block, dark letters; in the light look the other way round */
html.fb-light .fscd.f{background:#1B1D21;--fi:#F6F4EE;--fs:rgba(246,244,238,.76);--sm:rgba(246,244,238,.16)}
#fs-mt{padding:calc(var(--u)*32) calc(var(--u)*48) calc(var(--u)*30);display:flex;flex-direction:column;justify-content:space-between;text-align:center}
.fsk,.fso{font-size:calc(var(--u)*32*var(--b));line-height:1.3;color:var(--fs)}
.fsv{display:grid;grid-template-columns:minmax(0,1fr) minmax(calc(var(--u)*300),auto) minmax(0,1fr);align-items:center}
.fst{display:flex;flex-direction:column;align-items:center;justify-content:center;min-width:0}
#fs .fst .cr{width:calc(var(--u)*var(--cr));height:calc(var(--u)*var(--cr));object-fit:contain;margin-bottom:calc(var(--u)*14)}
#fs .nm{overflow:hidden;box-sizing:border-box;padding-bottom:.3em;margin-bottom:-.3em;line-height:1.2;word-break:normal;overflow-wrap:normal;hyphens:none}
.fst .nm{max-width:100%;font-weight:500;font-size:calc(var(--u)*50*var(--c))}
#fs .fst .nm{margin-bottom:-.22em}
.fst.no .nm{font-size:calc(var(--u)*66*var(--c))}
.fsx{padding:0 calc(var(--u)*20);color:var(--fs);font-size:calc(var(--u)*32*var(--b));line-height:1.3;white-space:nowrap}
.fsx b{display:block;color:var(--fi);font-weight:700;font-size:calc(var(--u)*118*var(--c));line-height:1.22;direction:ltr}
.fsz{height:0;visibility:hidden}
.fsz,.fsx .fsz b{line-height:0}
.fsx b.w{font-size:calc(var(--u)*84*var(--c));direction:inherit}
.fsx b i,.fsr b i{font-style:normal;margin:0 .22em}
#fs .fss{direction:inherit;display:flex;justify-content:center}
.fsg{color:var(--fi)}
.fsx .fsg{font-size:calc(var(--u)*46*var(--c));font-weight:500}
#fs-pk{align-self:center;box-sizing:border-box;border-radius:calc(var(--u)*22);background:var(--sm);padding:calc(var(--u)*9) calc(var(--u)*44) calc(var(--u)*13);font-size:calc(var(--u)*32*var(--b));font-weight:500;line-height:1.3}
#fs-pk.f{background:#F3EFE6;color:#1D1A16}html.fb-light #fs-pk.f{background:#1B1D21;color:#F6F4EE}
.fsq{flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;font-size:calc(var(--u)*46*var(--c));font-weight:500;line-height:1.35}
.fsq small{font-size:calc(var(--u)*32*var(--b));font-weight:400;color:var(--fs);margin-top:calc(var(--u)*10)}
#fs .fsq .cr{width:calc(var(--u)*150);height:calc(var(--u)*150);object-fit:contain;margin-bottom:calc(var(--u)*22)}
#fs-mt .srcl{position:absolute;bottom:calc(var(--u)*14);left:calc(var(--u)*30);font-size:calc(var(--u)*16);opacity:.86}
html[dir=ltr] #fs-mt .srcl{left:auto;right:calc(var(--u)*30)}
.fsb{padding:calc(var(--u)*20) calc(var(--u)*18) 0}
.fsb h3{display:flex;align-items:baseline;justify-content:space-between;margin:0;padding:0 calc(var(--u)*14);height:calc(var(--u)*var(--hd));font-size:calc(var(--u)*32*var(--b));font-weight:500;line-height:1.3;white-space:nowrap}
.fsb h3 span{font-weight:400;font-size:.86em;color:var(--fs);overflow:hidden;text-overflow:ellipsis;margin-inline-start:calc(var(--u)*16)}
.fsb h3 .fsg{color:var(--fi)}
.fsr,.fsw{display:grid;align-items:center;height:calc(var(--u)*var(--rh,62));padding:0 calc(var(--u)*14);border-radius:calc(var(--u)*18)}
.fsr{grid-template-columns:minmax(0,1fr) auto minmax(0,1fr)}
.fsr>span{display:flex;align-items:center;min-width:0}.fsr>span:last-child{justify-content:flex-end;text-align:end}
.fsr b{font-weight:500;white-space:nowrap;padding:0 calc(var(--u)*12);text-align:center;font-size:1.1em;line-height:1.05}
.fsr b.t{font-size:.86em;font-weight:400;color:var(--fs)}
.fsr b small{display:block;font-size:.56em;font-weight:400;color:var(--fi)}
#fs .fsb .cr{width:calc(var(--u)*44);height:calc(var(--u)*44);object-fit:contain;flex:none}
.fsr .cr{margin-inline-end:calc(var(--u)*12)}.fsr>span:last-child .cr{margin-inline-end:0;margin-inline-start:calc(var(--u)*12)}
.fsw{grid-template-columns:calc(var(--u)*56) calc(var(--u)*60) minmax(0,1fr) auto}
.fsw.nc{grid-template-columns:calc(var(--u)*56) minmax(0,1fr) auto}
.fsw i{font-style:normal;color:var(--fs)}
.fsw.me{background:var(--sm);font-weight:500}.fsw.me i{color:inherit}
`;
  st.textContent += '#fs-lv-in.in{animation:fslv .3s ease-out}@keyframes fslv{from{opacity:0}to{opacity:1}}#fs-lv .dots{bottom:calc(var(--u)*20)}.fsn{padding:calc(var(--u)*24) calc(var(--u)*14);text-align:center;color:var(--fs)}';
  oldStyle(st);
  document.head.appendChild(st);
})();
const FS_W = {
  mine:'مباراة فريقك', nat:'مباراة المنتخب', big:'أكبر مباراة اليوم', next:'المباراة الجاية', now:'الحين', tonight:'الليلة', starts:'تبدأ بعد', soon:'تبدأ الحين', hm:'ساعات ودقائق', min:'دقيقة', mins:'دقايق',
  day:'يوم', day1:'يوم واحد', day2:'يومين', days:'أيام', live:'مباشر الحين', result:'النتيجة', wait:'ننتظر النتيجة', table:document.documentElement.lang === 'en' ? 'Table' : 'الترتيب', rest:'باقي مباريات اليوم', yours:'مباريات فرقك',
  noMine:'ما فيه مباراة قريبة لفريقك', noAny:'ما فيه مباريات قريبة', last:'آخر نتيجة: %s', pick:'اختر فريقك', rank:'%s، المركز %s، %s',
};
const fsGame = ev => [ev.idHomeTeam, ev.idAwayTeam].map(String);
const fsTeamAt = ev => Math.min(...fsGame(ev).map(x => CONFIG.teamIds.indexOf(x)).map(i => i < 0 ? 99 : i));
const fsRank = ev => fsGame(ev).reduce((n, id) => { const i = FS.tab ? FS.tab.rows.findIndex(r => r.id === id) : -1; return n + (i < 0 ? 50 : i); }, 0);
const fsTurn = (a, b) => fbKick(a) - fbKick(b);
// the large card's game: the team's live one, its result for 6 hours after the kick-off (unless its next game is 3 hours away), else its next; no team: the best placed two clubs of the first day that has games
function fsPick(now){
  const all = fbGames(), ahead = ev => !fbDone(ev, now) && (fbKick(ev) > now || timeTbd(ev)), mine = all.filter(fbMine);
  if(CONFIG.teamIds.length){
    const live = mine.filter(ev => fbLive(ev, now)).sort((a, b) => fsTeamAt(a) - fsTeamAt(b) || fsTurn(a, b))[0], next = mine.filter(ahead).sort(fsTurn)[0];
    const done = CONFIG.fbHide ? null : mine.filter(ev => fbDone(ev, now) && fbKick(ev) <= now && now - fbKick(ev) < 6 * 3600000).sort(fsTurn).pop();
    const ev = live || (done && !(next && fbKick(next) - now < 3 * 3600000) ? done : next);
    return ev ? {ev, mine: true} : {mine: true, last: mine.filter(e => fbDone(e, now) && fbScored(e) && fbKick(e) <= now && now - fbKick(e) < 30 * DAY_MS).sort(fsTurn).pop()};
  }
  const open = all.filter(ev => fbLive(ev, now) || ahead(ev)).sort(fsTurn), day = open.length && fbDayOf(fbKick(open[0]));
  return {ev: open.filter(ev => fbDayOf(fbKick(ev)) === day).sort((a, b) => fsRank(a) - fsRank(b) || fsTurn(a, b))[0] || null};
}
// «تبدأ بعد» and what is left: hours and minutes within a day, the minutes in the last hour, else the city's days
function fsLeft(ev, now){
  const m = Math.ceil((fbKick(ev) - now) / 60000), few = n => n > 2 && n < 11;
  if(timeTbd(ev)) return ['', FB_W.vs, FB_W.tbd];
  if(m < 1) return ['', FB_W.vs, FS_W.soon];
  if(m < 60) return [FS_W.starts, ar(m), m > 1 ? FS_W.mins : FS_W.min];
  if(m < 1440) return [FS_W.starts, ar(Math.floor(m / 60)) + ':' + ar(pad(m % 60)), FS_W.hm];
  const d = Math.round((Date.parse(fbDayOf(fbKick(ev))) - Date.parse(cityToday(now))) / DAY_MS);
  return d < 3 ? [FS_W.starts, d < 2 ? FS_W.day1 : FS_W.day2, '', 'w'] : [FS_W.starts, ar(d), few(d) ? FS_W.days : FS_W.day];
}
const fsScore = ev => `<span>${ar(+ev.intHomeScore)}</span><i>-</i><span>${ar(+ev.intAwayScore)}</span>`;
function fsWhen(ev, now){   // «الليلة ٨:٠٠ م»، «بكرة ٨:٠٠ م»، «الخميس ١٥ يناير ٨:٠٠ م»
  const k = fbKick(ev), day = fbDayOf(k), t = cityToday(now), hour = +hmParts(new Date(k)).hour % 24;
  const word = day === t ? (hour >= 18 ? FS_W.tonight : FB_W.tday) : day === fbDayAdd(t, 1) ? FB_W.bukra : k - now < 6 * DAY_MS ? fbDayWord(day) : mpDM(k);
  return word + (timeTbd(ev) ? '' : ' ' + fbClock(k));
}
// a crest only where both clubs have one: a game with one of them alone has the two names, larger
const fsCrests = ev => { const a = crestImg(ev, 'Home'), b = crestImg(ev, 'Away'); return a && b ? [a, b] : ['', '']; };
function fsMain(P, now){
  const ev = P.ev, pick = CONFIG.teamIds.length ? '' : `<div id="fs-pk">${FS_W.pick}</div>`;
  if(!ev){
    const id = CONFIG.teamIds[0], l = P.last, line = !MATCHES_LOADED && !l ? matchesEmptyText() : P.mine ? FS_W.noMine : FS_W.noAny;
    const was = l ? fw(FS_W.last, `${fbNm(l, 'Home')} ${ar(+l.intHomeScore)} - ${ar(+l.intAwayScore)} ${fbNm(l, 'Away')}`) : '';
    FS.say.mt = [line, was].filter(Boolean).join(SEP);
    return `<div class="fsq">${id && CRESTS_ON && crestSrc(id) ? `<img class="cr" data-t="${esc(id)}" data-b="1" alt="">` : ''}<div>${esc(line)}</div>${was ? `<small>${esc(was)}</small>` : ''}</div>${pick}`;
  }
  const live = fbLive(ev, now), done = !live && fbDone(ev, now), today = fbDayOf(fbKick(ev)) === cityToday(now), cr = fsCrests(ev), L = fsLeft(ev, now);
  const who = P.mine ? (fsGame(ev).includes('136137') && CONFIG.teamIds.includes('136137') ? FS_W.nat : FS_W.mine) : today ? FS_W.big : FS_W.next;
  const title = live ? who + ' ' + FS_W.now : done ? who : who + SEP + (P.mine || !today ? fsWhen(ev, now) : timeTbd(ev) ? FB_W.tbd : fbClock(fbKick(ev)));
  const round = [leagueName(ev), fbRoundNo(ev)].filter(Boolean).map(fbIso).join(SEP), st = live ? fbStatus(ev, now) : '';
  const mid = live || done ? `${done ? FS_W.result : ''}<b class="fss">${fbScored(ev) ? fsScore(ev) : FB_W.vs}</b>` + (live ? `<span class="fsg">${esc(st)}</span>` : fbScored(ev) ? FB_W.ended : FS_W.wait)
    : `${L[0]}<b${L[3] ? ' class="w"' : ''}>${L[1]}</b>${L[2]}<div class="fsz"><b>${ar('00:00')}</b>${FS_W.hm}</div>`;   // .fsz: the room of the widest hour, so nothing moves when it counts down
  const side = (s, c) => `<div class="fst${c ? '' : ' no'}">${c}<span class="nm">${esc(nbName(fbNm(ev, s)))}</span></div>`;
  FS.say.mt = [title, fbNm(ev, 'Home') + ' ' + ((live || done) && fbScored(ev) ? ar(+ev.intHomeScore) + ' - ' + ar(+ev.intAwayScore) : FB_W.vs) + ' ' + fbNm(ev, 'Away'), st || (done ? FB_W.ended : ''), round].filter(Boolean).join(SEP);
  return `<div class="fsk">${esc(title)}</div><div class="fsv">${side('Home', cr[0])}<div class="fsx">${mid}</div>${side('Away', cr[1])}</div><div class="fso">${esc(round)}</div>${pick}<span class="srcl">TheSportsDB</span>`;
}
// a game in one line of the side: the score with its minute (two of them), the hour today, the day further on
function fsRow(ev, now, alone){
  const live = fbLive(ev, now), today = fbDayOf(fbKick(ev)) === cityToday(now), cr = fsCrests(ev), nm = s => `<span class="nm">${esc(nbName(fbNm(ev, s)))}</span>`;
  const mid = live ? `<b><span class="fss">${fbScored(ev) ? fsScore(ev) : FB_W.vs}</span>${alone ? '' : `<small>${esc(fbStatus(ev, now))}</small>`}</b>` : `<b class="t">${esc(today && !timeTbd(ev) ? fbClock(fbKick(ev)) : fbKick(ev) - now < 6 * DAY_MS ? mpDW(fbDayOf(fbKick(ev))) : FMT_DM.format(new Date(fbKick(ev))))}</b>`;
  return `<div class="fsr"><span>${cr[0]}${nm('Home')}</span>${mid}<span>${nm('Away')}${cr[1]}</span></div>`;
}
// R-1132 «مباشر الحين» with more games under way than it has room for: they take turns, the own clubs' first, 8 seconds each, and stay while the card has the focus. From the first
// turn on the page is kept by its first game, so a game that begins or ends in the meantime does not change what is read; until then it is the first in the order (the table may still come)
const FS_TURN = 8000, FS_DOTS = 30;   // FS_DOTS: the dots' room under the row, 1080p px
const fsDots = () => FS.glass && typeof setDots === 'function';
function fsLive(live, many){
  if(!fsDots()) return live.slice(0, many);
  const n = Math.ceil(live.length / many), at = FS.lvId ? live.findIndex(x => x.idEvent === FS.lvId) : 0;
  FS.lvN = n; FS.lvI = n ? (at < 0 ? FS.lvI || 0 : Math.floor(at / many)) % n : 0;
  const l = live.slice(FS.lvI * many, FS.lvI * many + many);
  FS.lvNext = n > 1 ? live[(FS.lvI + 1) % n * many].idEvent : '';
  FS.lvOn = l.length ? l[0].idEvent : '';
  FS.lvId = FS.lvId && FS.lvOn;
  return l;
}
function fsTurnOn(again){
  if(again || !FS.lvNext || FS.focus === 'lv'){ clearTimeout(FS.lvT); FS.lvT = 0; }
  if(FS.lvNext && FS.focus !== 'lv' && !FS.lvT) FS.lvT = setTimeout(() => { FS.lvT = 0; if(document.hidden) return fsTurnOn(); FS.lvId = FS.lvNext; fsRender(); }, FS_TURN);
}
function fsBlock(key, title, note, rows, evs, now){
  FS.say[key] = [title, ...evs.map(ev => fbNm(ev, 'Home') + ' ' + (fbLive(ev, now) && fbScored(ev) ? ar(+ev.intHomeScore) + ' - ' + ar(+ev.intAwayScore) : FB_W.vs) + ' ' + fbNm(ev, 'Away'))].join(SEP);
  FS.open[key] = evs.length === 1 ? 'event:' + evs[0].idEvent : '';
  return {h: 26 + FS.hd + 62 * rows.length, html: `<h3>${esc(title)}${note}</h3>${rows.join('')}`};
}
function fsTable(n, lg){
  const T = FS.tab, mi = T.rows.findIndex(r => fbFollowed(r.id)), seen = T.rows.map((r, i) => i).filter(i => i < n);
  if(mi >= n) seen.splice(n - 1, 1, mi);   // the leaders in order, and the own club last: a gap in the middle of the list looks like a mistake
  const cr = CRESTS_ON && seen.some(i => crestSrc(T.rows[i].id)), me = T.rows[mi];
  FS.say.tb = [FS_W.table, T.id !== lg ? lgName(T.id) : '', me ? fw(FS_W.rank, clubNm(me.ar, me.n, me.id), ar(mi + 1), mpPts(me.pts)) : ''].filter(Boolean).join(SEP);
  FS.open.tb = 'league:' + T.id;
  const ix = ARCH_C[archUrl('index.json')];   // R-1210: a club none of the kept games shows has its crest's address there; asked for once, and the table is drawn again when it came
  if(CRESTS_ON && seen.some(i => !crestSrc(T.rows[i].id)) && (!ix || !ix.j && !ix.p && Date.now() - ix.at >= 15 * 60000)) archLoad('index.json').then(j => j && fsRender());
  if(!T.rows.length){ FS.say.tb = [FS_W.table, lgName(T.id), FB_W.noTable].join(SEP); return `<h3>${FS_W.table}<span>${esc(lgName(T.id))}</span></h3><div class="fsn">${FB_W.noTable}</div>`; }
  return `<h3>${FS_W.table}${T.id !== lg ? `<span>${esc(lgName(T.id))}</span>` : ''}</h3>` + seen.map(i => { const r = T.rows[i], c = cr && crestSrc(r.id);
    return `<div class="fsw${i === mi ? ' me' : ''}${cr ? '' : ' nc'}"><i>${ar(i + 1)}</i>${!cr ? '' : c ? `<img class="cr" data-t="${esc(r.id)}" alt="">` : '<i></i>'}<span class="nm">${esc(nbName(clubNm(r.ar, r.n, r.id)))}</span><span>${ar(r.pts)}</span></div>`; }).join('');
}
function fsRender(){
  const root = document.getElementById('fs');
  if(!root) return;
  const now = Date.now(), P = fsPick(now), ev = P.ev, H = FS.end - FS.top, E = id => document.getElementById(id), used = new Set(ev ? [ev.idEvent] : []);
  FS.ev = ev; FS.say = {}; FS.open = {mt: ev ? 'event:' + ev.idEvent : '', pk: 'pick'}; FS.hd = FS.b > 1.1 ? 62 : 52;
  const no = k => FS.hide.split(',').includes(k), many = no('tb') ? Math.max(2, Math.floor((H - 26 - FS.hd) / 76)) : 2;   // hidden by the person (OK held): the other one has its room
  if(FS.tab && ev && FS.tab.id !== fsChosen() && !fsLeagues(ev).includes(FS.tab.id)) FS.tab = null;   // (with no game known yet the kept table stays)
  const all = fbGames().filter(x => !used.has(x.idEvent)), take = l => { l.forEach(x => used.add(x.idEvent)); return l; }, ahead = x => !fbDone(x, now) && (fbKick(x) > now || timeTbd(x));
  const live = all.filter(x => fbLive(x, now)).sort((a, b) => (fbMine(b) - fbMine(a)) || fsRank(a) - fsRank(b) || fsTurn(a, b));
  // beside it: live now; none: the next game of each other followed club, else what is left of today
  if(no('lv') || !live.length) FS.lvN = 0, FS.lvNext = FS.lvId = FS.lvWas = FS.lvOn = '';
  let lv = null, l = no('lv') || !live.length ? [] : fsLive(live, fsDots() && !no('tb') ? 1 : many);
  take(live);
  if(no('lv')) lv = null;
  else if(l.length) lv = fsBlock('lv', FS_W.live, l.length === 1 ? `<span class="fsg">${esc(fbStatus(l[0], now))}</span>` : live.length > many && !fsDots() ? `<span>${esc(fbCount(live.length))}</span>` : '', l.map(x => fsRow(x, now, l.length === 1)), l, now);
  if(lv && FS.lvN > 1) lv.h += FS_DOTS;
  if(lv || no('lv')){}
  else if((l = CONFIG.teamIds.filter(id => !ev || !fsGame(ev).includes(id)).map(id => all.filter(x => fsGame(x).includes(id) && ahead(x)).sort(fsTurn)[0]).filter((x, i, a) => x && a.indexOf(x) === i).sort(fsTurn).slice(0, many)).length)
    lv = fsBlock('lv', FS_W.yours, '', take(l).map(x => fsRow(x, now)), l, now);
  else if((l = all.filter(x => ahead(x) && fbDayOf(fbKick(x)) === cityToday(now)).sort(fsTurn).slice(0, many)).length) lv = fsBlock('lv', FS_W.rest, '', take(l).map(x => fsRow(x, now)), l, now);
  // under it the table; a league without one: the coming games
  const room = H - (lv ? lv.h + 24 : 0), n = Math.max(1, Math.floor((room - 26 - FS.hd) / 62));
  let tb = no('tb') ? '' : FS.tab ? fsTable(n, ev ? String(ev.idLeague || '') : FS.tab.id) : '';
  if(!tb && !no('tb')){ l = all.filter(x => !used.has(x.idEvent) && ahead(x)).sort((a, b) => fbDayOf(fbKick(a)) < fbDayOf(fbKick(b)) ? -1 : fbDayOf(fbKick(a)) > fbDayOf(fbKick(b)) ? 1 : (fbMine(b) - fbMine(a)) || fsTurn(a, b)).slice(0, n); if(l.length){ tb = fsBlock('tb', FB_W.coming, '', l.map(x => fsRow(x, now)), l, now).html; FS.open.tb = ''; } }
  // the places: the side at the start (558), the game after it (1094), or the whole width when nothing stands beside it
  const box = (id, on, side, w, top, h) => { const b = E('fs-' + id), k = Dir_rtl() === side ? 'right' : 'left'; b.hidden = !on; Object.assign(b.style, {left: '', right: '', width: `calc(var(--u)*${w})`, top: `calc(var(--u)*${top})`, height: `calc(var(--u)*${h})`}); b.style[k] = 'calc(var(--u)*122)'; };
  const main = fsMain(P, now), wide = !lv && !tb, lh = lv && !tb ? H : lv ? lv.h : 0;
  box('mt', true, false, wide ? 1676 : 1094, FS.top, H);
  box('lv', !!lv, true, 558, FS.top, lh);
  box('tb', !!tb, true, 558, FS.top + (lv ? lh + 24 : 0), H - (lv ? lh + 24 : 0));
  root.style.setProperty('--hd', FS.hd);
  E('fs-lv').style.setProperty('--rh', no('tb') ? 76 : 62);
  E('fs-tb').style.setProperty('--rh', Math.min(72, Math.floor((H - (lv ? lh + 24 : 0) - 38 - FS.hd) / Math.max(1, (tb.match(/class="fs[rw][ "]/g) || []).length))));   // the rows share the room under the title
  let side = E('fs-lv'), turned = false;
  if(fsDots()){   // its words in a box of their own: the dots under them stay, and slide
    if(!side.firstElementChild || side.firstElementChild.id !== 'fs-lv-in') side.innerHTML = '<div id="fs-lv-in"></div>';
    setDots(side, FS.lvN || 0, FS.lvI || 0);
    side = side.firstElementChild;
    turned = FS.lvN > 1 && !!FS.lvId && FS.lvWas !== FS.lvId; FS.lvWas = FS.lvId;
  }
  const made = [fsPut(E('fs-mt'), main), fsPut(side, lv ? lv.html : ''), fsPut(E('fs-tb'), tb)], fit = [FS.b, H, wide, innerWidth, lh].join('|');
  if(made[0]) fsMark();
  if(made.some(x => x)) fillCrests(root);
  fsLarge(E('fs-mt'));
  if(fit !== FS.fit || made.some(x => x !== false)){
    FS.fit = fit;
    root.style.setProperty('--cr', (ev && !CONFIG.teamIds.length ? 150 : 200) - (FS.b > 1.1 ? 24 : 0));
    fsFit(root);
  }
  if(turned && !CONFIG.lowram){ side.classList.remove('in'); void side.offsetWidth; side.classList.add('in'); }
  fsTurnOn();
  if(FS.glass){ const at = fsRects().split(';').map(x => x.split(',', 4).join()).join(';') + (FS.lvN > 1 ? FS.say.lv : ''); if(at !== FS.at){ FS.at = at; console.log('UrTVRects sport'); } }   // the launcher's glass follows at once (CardFrost.SAID)
}
// R-1097: a minute that passed changes a few letters: only they are written, and the card with its crests stays (the crests were made again, small and then sharp, each minute). true: made anew, 0: letters only, false: as it was
const fsWords = el => { const w = document.createTreeWalker(el, NodeFilter.SHOW_TEXT), l = []; while(w.nextNode()) l.push(w.currentNode); return l; };
const fsBones = h => h.replace(/>[^<]*/g, '>');
function fsPut(el, h){
  const was = el.__h;
  if(was === h) return false;
  if(was && h && fsBones(was) === fsBones(h)){
    const t = document.createElement('div');
    t.innerHTML = h;
    const a = fsWords(el), b = fsWords(t);
    if(a.length === b.length){ a.forEach((x, i) => { if(x.nodeValue !== b[i].nodeValue) x.nodeValue = b[i].nodeValue; }); el.__h = h; return 0; }
  }
  return setHTML(el, h);
}
// every name whole: one line, then two lines, a step smaller each time, inside its own box
function fsFit(root){
  root.querySelectorAll('.nm').forEach(x => {
    const big = x.parentElement.classList.contains('fst'), row = x.closest('.fsr,.fsw'), max = big ? 2.5 * parseFloat(getComputedStyle(x).fontSize) : row.clientHeight;
    x.style.fontSize = '';
    const at = parseFloat(getComputedStyle(x).fontSize);
    [1, .9, .8, .72, .64, .56, .5].some(k => { x.style.fontSize = at * k + 'px'; const tall = x.scrollHeight - .3 * at * k;   // without the room for the dots (R-1205)
      return x.scrollWidth <= x.clientWidth + 1 && tall <= max && (k < .8 || big || tall < at * k * 1.9); });
  });
  root.querySelectorAll('.fsr,.fsv').forEach(r => { const n = [...r.querySelectorAll('.nm')], k = Math.min(...n.map(x => parseFloat(x.style.fontSize))); n.forEach(x => { const s = parseFloat(x.style.fontSize); x.style.fontSize = Math.min(s, r.className === 'fsv' ? k : Math.max(k, .72 * s)) + 'px'; }); });   // R-1424 two clubs, one size: their names stand on one line (in a small row, beside a very long name, the short one stays large enough to read)
  const m = root.querySelector('#fs-mt'), two = [...m.querySelectorAll('.fst .nm')];   // the two names one height, so the two crests stand level
  two.forEach(x => { x.style.minHeight = x.style.marginBottom = ''; });
  const high = Math.max(0, ...two.map(x => x.offsetHeight));
  const low = .22 * Math.min(...two.map(x => parseFloat(getComputedStyle(x).fontSize)));   // the room for the dots (R-1205) as large under both, though one name is smaller
  two.forEach(x => { x.style.minHeight = high + 'px'; if(two.length > 1) x.style.marginBottom = -low + 'px'; });
  // the whole card: the crests give way first
  for(let c = parseFloat(root.style.getPropertyValue('--cr')); m.scrollHeight > m.clientHeight + 1 && c > 80; c -= 20) root.style.setProperty('--cr', c);
}
// the crests kept on the TV are 48 px: the two (or one) large ones take TheSportsDB's 250 px picture of the same address when it comes
function fsLarge(m){
  m.querySelectorAll('img.cr').forEach(i => {
    const c = CRESTS[i.dataset.t], u = c && c.u;
    if(!u || i.dataset.l || /^data:/.test(u)) return;
    i.dataset.l = 1;
    const big = FS.big[u];
    if(big && big.naturalWidth && !big.isConnected){ big.className = i.className; big.alt = ''; i.parentNode.replaceChild(big, i); return; }   // it came before: the same picture stands at once, nothing is asked again
    const b = FS.big[u] = new Image();
    b.dataset.l = 1;
    b.dataset.c = i.dataset.t;   // R-1421: whose it is, for its light (data-t would have it filled with the small copy)
    b.decoding = 'sync';
    b.onload = () => { if(i.isConnected){ b.className = i.className; b.alt = ''; i.parentNode.replaceChild(b, i); } };
    b.onerror = () => { delete FS.big[u]; setTimeout(() => { delete i.dataset.l; }, 60000); };   // R-1137: it did not come (the TV started with no network): asked for again a minute later
    b.src = /\/(tiny|small|medium|preview)$/.test(u) ? u : u + '/small';
  });
}
const fsLeagues = ev => [...new Set([ev && ev.idLeague, ...matchEvents().filter(fbMine).map(x => x.idLeague), ...CONFIG.leagues.map(n => catId(n) || ((LEAGUE_DATA[n] && LEAGUE_DATA[n].events || []).find(x => x && x.idLeague) || {}).idLeague)].filter(Boolean).map(String))];
// the leagues whose table the person may put there (OK held on it): the followed ones and their clubs', of those the archive has
function fsOffer(){
  const ix = archWant('index.json'), has = ix && ix.leagues;
  return [...new Set(fsLeagues(FS.ev).concat(mpLeagueIds().map(String)))].filter(id => lgName(id) && (!has || has[id]) && !/^(4387|4391)$/.test(id));   // R-1136: the NBA's and the NFL's tables are never shown (R-964)
}
const fsChosen = () => FS.lg && fsOffer().includes(FS.lg) ? FS.lg : '';   // one that is not followed any more: as if none was chosen
const fsMenu = () => fsOffer().map(id => id + ',' + encodeURIComponent(lgName(id))).join(';');
// the table: the archive's file of the league the person chose, else of the game's league, else of the club's other leagues (three at most), kept for a start with no network
async function fsLoad(){
  let got = null;
  clearTimeout(FS.lostT);
  const ask = FS.ask = (FS.ask || 0) + 1;   // R-1135: a league chosen while another one's file is still on its way: the late answer is not for it any more
  if(FS.hide.split(',').includes('tb')) return fsRender();   // hidden: nothing is asked for it
  const own = fsChosen();
  for(const id of [...new Set([own].concat(fsLeagues(fsPick(Date.now()).ev)))].filter(Boolean).slice(0, 3)){
    const j = await archLoad('sports/' + id + '.json').catch(() => null), mine = r => fbFollowed(r.id), groups = j && j.cup && j.cup.phase && j.cup.phase.groups || [];
    const rows = ((j && j.table && j.table.length ? j.table : groups.find(g => g.some(mine))) || []).filter(r => r && /^\d+$/.test(String(r.id)));
    if(ask !== FS.ask) return;
    const lost = !j && (ARCH_C[archUrl('sports/' + id + '.json')] || {}).lost;
    if(lost){ clearTimeout(FS.lostT); FS.lostT = setTimeout(fsAgain, 61000); }   // R-1140: the file did not come at all (the network): asked for again after a minute (archLoad lets it), and nothing is said of its table
    if(!rows.some(r => +r.p > 0)){   // R-1136: the league the person chose has no table: said there; the one kept of it stays
      if(id !== own || lost && !(FS.tab && FS.tab.id === own)) continue;
      if(!FS.tab || FS.tab.id !== own) FS.tab = {id, at: Date.now(), rows: []};
      return fsRender();
    }
    const t = {id, at: Date.now(), rows: rows.slice(0, 40).map(r => ({id: String(r.id), n: String(r.n || ''), ar: String(r.ar || ''), pts: +r.pts || 0}))};
    if(!got || t.rows.some(mine)) got = t;
    if(id === own || !CONFIG.teamIds.length || rows.some(mine)) break;
  }
  if(got){ FS.tab = got; try{ localStorage.setItem('fsTab', JSON.stringify(got)); }catch(e){} }
  fsRender();
}
const fsAgain = () => { if(document.hidden) FS.lostT = setTimeout(fsAgain, 61000); else fsLoad(); };
function fsMark(){ ['mt', 'lv', 'tb', 'pk'].forEach(k => { const b = document.getElementById('fs-' + k); if(b) b.classList.toggle('f', FS.focus === k); }); }
// called by the launcher: the cards' room (px of 1080), the card with the focus, each card's place and its words for the screen reader, what OK on it opens
function fsBox(top, end, hide, lg){
  const was = FS.hide + '|' + FS.lg;
  if(hide !== undefined){ FS.hide = String(hide || ''); FS.lg = String(lg || ''); }
  if(was !== FS.hide + '|' + FS.lg){ try{ localStorage.setItem('fsSet', JSON.stringify({h: FS.hide, l: FS.lg})); }catch(e){} if(MATCHES_LOADED) fsLoad(); }
  document.getElementById('fs').classList.add('on');
  FS.top = Math.max(160, Math.min(260, +top || 176)); FS.end = Math.max(FS.top + 420, Math.min(740, +end || 716)); fsRender(); return fsRects(); }
function fsFocus(k){ const was = FS.focus; FS.focus = String(k || ''); fsMark();
  if(FS.focus === 'lv' && was !== 'lv' && FS.lvOn) FS.lvId = FS.lvWas = FS.lvOn;   // R-1141: the game that is seen stays under the focus, also before the first turn
  if(was !== FS.focus && [was, FS.focus].includes('lv')) fsTurnOn(true); return fsRects(); }
function fsRects(){
  const m = document.getElementById('fs-mt');
  return ['mt', 'lv', 'tb', 'pk'].map(k => { const b = document.getElementById('fs-' + k);
    if(!b || b.hidden) return '';
    let r = b.getBoundingClientRect(), l = r.left, t = r.top, w = r.width, h = r.height;
    if(k !== 'pk'){ const s = getComputedStyle(b), W = parseFloat(s.width) || w, H = parseFloat(s.height) || h; l += (w - W) / 2; t += (h - H) / 2; w = W; h = H; }   // the card at rest, not the grown one
    return k + ':' + [l, t, w, h].map(v => v.toFixed(2)).join(',') + ',' + encodeURIComponent(k === 'pk' ? FS_W.pick : FS.say[k] || '');
  }).filter(Boolean).join(';');
}
const fsOpen = k => FS.open[k] || '';

SPORTS = {
  stamp: SP_STAMP,
  tops: spTops,
  hon: {has: honHas, champList: honChampList, top: honTop, scorerSeasons: honScorerSeasons, lastTitle: honLastTitle, want: honWant},   // the honours' data
  sch: {rounds: schRounds, months: schMonths},   // 4.4 a season in its parts
  pg: {league: pgLeague, club: pgClub, game: pgGame},   // R-952 «المباريات»: a league, a club, a game
  load: spLoad,
  card(card, P){
    const now = Date.now();
    const q = P === 'matchday' ? spMatchday(card, now) : P === 'livenow' ? spLivenow(now, card) : P === 'minitable' ? spMinitable() : P === 'nextmatches' ? spNextmatches(now)
      : P === 'yesterday' ? spYesterday(now) : P === 'weekend' ? spWeekend(now) : P === 'cuppath' ? spCuppath() : P === 'formula' ? spF1(now) : spNational(now);
    return q;
  },
};
// R-1187: one letter (or a number) alone in a box stands by its INK, its dots too, in the middle of the box, both ways: not by the font's line box. Measured once for each letter,
// font and size on a small canvas, and kept; the same text in assets/quiz/play.html, assets/quiz/game.html and src/sports.js (tests/letters.test.mjs)
var INKS = {};
function ink(e) {
  var s = getComputedStyle(e), z = parseFloat(s.fontSize), t = e.textContent, k = [t, z, s.fontWeight, s.lineHeight] + '', o = INKS[k];
  if (!t) return;
  if (!o) {
    var p = e.cloneNode(true), m = document.createElement('i'), c = document.createElement('canvas'), g = c.getContext('2d'), S = Math.ceil(z * 3), W = S * (2 + t.length), l = W, r = 0, u = W, v = 0, i, d, x, y;
    p.style.cssText = 'position:fixed;visibility:hidden;white-space:nowrap;font:' + s.fontWeight + ' ' + z + 'px/' + s.lineHeight + ' ' + s.fontFamily; m.style.display = 'inline-block';
    p.appendChild(m); document.body.appendChild(p); d = p.getBoundingClientRect(); y = m.getBoundingClientRect().bottom - d.top - d.height / 2; document.body.removeChild(p);
    c.width = W; c.height = S * 3; g.font = s.fontWeight + ' ' + z * 3 + 'px ' + s.fontFamily; g.textAlign = 'left'; g.fillText(t, S, S * 2); x = g.measureText(t).width / 2; d = g.getImageData(0, 0, W, S * 3).data;
    for (i = 3; i < d.length; i += 4) if (d[i] > 99) { m = (i >> 2) % W; p = i / 4 / W | 0; l = Math.min(l, m); r = Math.max(r, m); u = Math.min(u, p); v = Math.max(v, p); }
    o = INKS[k] = [(x + S - (l + r + 1) / 2) / 3 / z, ((S * 2 - (u + v + 1) / 2) / 3 - y) / z];
  }
  e.style.left = o[0] + 'em'; e.style.top = o[1] + 'em';
}
// the last results' boxes (formMarks: ف ت خ, W D L) are written as text in many places: their six places (three letters, in the table and outside it) stand in one
// sheet, worked out when the letters' font is in and when the window changes; no work when a list is drawn again
function inkForm(){
  const h = document.createElement('div'); let st = document.getElementById('ink-form');
  if(!st){ st = document.createElement('style'); st.id = 'ink-form'; document.head.append(st); }
  INKS = {}; h.style.cssText = 'position:fixed;visibility:hidden'; h.innerHTML = `<p>${formMarks('wdl')}</p><p class="mpt">${formMarks('wdl')}</p>`; st.textContent = ''; document.body.append(h);
  st.textContent = [...h.querySelectorAll('.fbl span')].map((b, i) => {
    b.style.position = 'relative'; ink(b); const m = document.createElement('i'), k = devicePixelRatio || 1; m.style.display = 'inline-block'; b.append(m);
    const q = (m.getBoundingClientRect().bottom - b.parentNode.getBoundingClientRect().top) * k; m.remove();   // the line the letter stands on, whole points under its box's top: the two are rounded together in every row
    return `${i > 2 ? '.mpt ' : ''}.fbl.${'wdl'[i % 3]} span{position:relative;left:${b.style.left};top:calc(${b.style.top} + ${(Math.round(q) - q) / k}px)}`; }).join('');
  h.remove();
}
if(document.getElementById('mp')){
  inkForm(); addEventListener('resize', inkForm);
  if(document.fonts) document.fonts.addEventListener('loadingdone', inkForm);
}
