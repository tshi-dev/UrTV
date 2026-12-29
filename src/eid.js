// 4.5 «تهنئة العيد» on the screensaver (docs/FEATURES.md; the home has the same one, EidScreen): the eve and the days of both Eids, over the whole page. Built into dist/eid.js (and
// eid-en.js through i18n/en/page.tsv) by src/build.py, and read by the page (eidTick, besideJs) only in the days an Eid can be in: it adds nothing to tv.html's budget. It runs only beside
// the page of its own build. The home has the same rule in Java (EidRule.java; tests/eid_rule_test.py runs the two side by side); which day it is in this house is the page's own houseHijri.
// #eid=1: on, off without it; #eidoff=1448-10: turned off for that Eid; #eidsaid=YYYY-MM-DD: what they answered to «العيد بكرة؟», the first of Shawwal in this house; #takbeer=1: «تكبير العيد» (below).
const EID_STAMP = 'EID_BUILD:__BUILD__:';
const EID_ON = _Q.get('eid') === '1', EID_OFF = _Q.get('eidoff') || '';
// ---- the look: the photos wide and clear, a Najdi parapet (Fitr) or a Sadu weave (Adha) under them, and the words on plain ground. A layer of its own over the whole page, made when it
// first comes; what may come over the page (the adhan's bar, a reminder, the dua, the dimming) stays over it. (theirs at 35%: a head is in the upper half)
(() => {
  const st = document.createElement('style');
  st.textContent = `
    .eid{position:fixed;top:0;right:0;bottom:0;left:0;z-index:8;background:var(--eg);color:var(--ew);opacity:0;transition:opacity .8s ease}
    .eid.on{opacity:1}
    html.lowram .eid{transition:none}
    html.eidup body>*{visibility:hidden!important}
    html.eidup body>.eid,html.eidup body>.adbar,html.eidup body>.rm,html.eidup body>.dimmer,html.eidup body>#spkick{visibility:visible!important}
    html.eidup .adbar,html.eidup .rm{z-index:9}
    .eid-band{position:absolute;top:0;left:0;right:0;height:58.9vh;display:flex;direction:ltr;background:var(--eg)}
    .eid-band i{display:block;flex:1 1 0;height:100%;background:50% 35%/cover no-repeat}
    .eid-band i + i{margin-left:.55vh}
    .eid-ground{position:absolute;top:58.5vh;left:0;right:0;bottom:0;background:var(--eg)}
    .eid svg{position:absolute;left:0;top:52.2vh;width:100%;height:6.4vh;display:block}
    .eid-in{position:absolute;top:0;right:0;bottom:0;left:0}
    .eid-say,.eid-now{position:absolute;white-space:nowrap}
    .eid-say{top:61.6vh;right:10.2vh;text-align:right;max-width:112vh}
    .eid-now{bottom:7.2vh;left:10.2vh;text-align:left}
    .eid-over{font-size:3.9vh;font-weight:500;line-height:1.5;color:var(--ek)}
    .eid-title{font-family:'ThmanyahDisplay','Thmanyah',sans-serif;font-weight:700;font-size:18.1vh;line-height:1.26}
    html[lang=en] .eid-title{font-size:12.8vh;line-height:1.5}
    .eid-under,.eid-date,.eid-next{font-size:3.35vh;line-height:1.5;color:var(--es)}
    .eid-under,.eid-over{overflow:hidden;text-overflow:ellipsis}
    .eid-clock{font-family:'ThmanyahDisplay','Thmanyah',sans-serif;font-weight:700;font-size:13.9vh;line-height:1.2}
    .eid-clock small{font-family:'Thmanyah',sans-serif;font-weight:400;font-size:3.7vh;margin-right:1.6vh;color:var(--es)}
    .eid-next b{font-weight:500;color:var(--ek)}
    .eid-next .pt{display:inline-block;margin-right:.35em}
    html[lang=en] .eid-say{right:auto;left:10.2vh;text-align:left}
    html[lang=en] .eid-now{left:auto;right:10.2vh;text-align:right}
    html[lang=en] .eid-clock small{margin-right:0;margin-left:1.6vh}
    html .eid-clock small:empty{margin:0}
    html[lang=en] .eid-next .pt{margin-right:0;margin-left:.35em}
    .tk .eid-band{height:44vh}
    .tk .eid-ground{top:43.5vh}
    .tk svg{top:37.2vh}
    .tk-say{position:absolute;top:46.3vh;left:0;right:0;text-align:center;white-space:nowrap}
    .tk-foot{position:absolute;bottom:5.9vh;left:10.2vh;right:10.2vh;display:flex;justify-content:space-between;align-items:baseline;font-size:3.35vh;color:var(--es)}
    .tk-words{font-family:'ThmanyahDisplay','Thmanyah',sans-serif;font-weight:700;white-space:pre}
    .tk-say .tk-words{font-size:11.1vh;line-height:1.36;margin-top:2vh}
    .tk-now{direction:ltr;display:flex;align-items:baseline}
    .tk-now b{font-family:'ThmanyahDisplay','Thmanyah',sans-serif;font-weight:700;font-size:7.8vh;line-height:1;color:var(--ew);margin-right:1.3vh}
    .rm.tk-card{border:0;background:rgb(30,33,39);color:#FFFDF6;border-radius:3.7vh;padding:3.5vh 5.2vh;gap:4.6vh}
    .tk-card>div{flex:1}
    .tk-card .tk-words{display:inline-block;text-align:right;font-size:5.9vh;line-height:1.45;margin-top:1.3vh}
    .tk-name{font-size:3.15vh;color:#EBC77F}
    .tk-card button{flex:0 0 auto;width:27.8vh;padding:3.7vh 0;border:0;border-radius:2.4vh;background:#FFFDF6;color:#17150F;font:inherit;font-weight:500;font-size:4.1vh}`;
  document.head.appendChild(st);
})();
// {eid: 10 | 12, y, n: which day of it (0 the eve, from Maghrib), first}, or null. The 29th of Ramadan is never the eve by itself: nobody knows yet
function eidAt(n, min, maghrib, on = EID_ON, off = EID_OFF, shift = CONFIG.hijri, said = EID_SAID){
  if(!on) return null;
  const h = houseHijri(n, shift, said), eve = maghrib >= 0 && min >= maghrib;
  const r = h.m === 10 && h.d <= 3 ? {eid: 10, n: h.d} : h.m === 12 && h.d >= 10 && h.d <= 13 ? {eid: 12, n: h.d - 9}
    : eve && h.m === 12 && h.d === 9 ? {eid: 12, n: 0} : eve && h.m === 9 && (h.d >= 30 || h.d === 29 && said === n + 1) ? {eid: 10, n: 0} : null;
  if(!r || h.y + '-' + r.eid === off) return null;
  r.y = h.y; r.first = n - r.n + 1;
  return r;
}
// their photos side by side, each as wide as its own shape (EidRule.strip): shares of 1; the last one is a photo of ours when theirs do not fill the band
function eidStrip(shapes, band){
  const fit = x => Math.max(.5, Math.min(2.2, x));
  let sum = 0, k = 0;
  while(k < shapes.length && k < 5 && sum < band * .85) sum += fit(shapes[k++]);
  const fill = sum < band * .85, all = fill ? band : sum, w = shapes.slice(0, k).map(x => fit(x) / all);
  return {own: k, w: fill ? w.concat(1 - sum / all) : w};
}
const EID_DAYS = {10: ['أول أيام عيد الفطر', 'ثاني أيام عيد الفطر', 'ثالث أيام عيد الفطر'], 12: ['أول أيام عيد الأضحى', 'أول أيام التشريق', 'ثاني أيام التشريق', 'ثالث أيام التشريق']};
const EID_LOOK = {   // {ground, words, the small line, soft words}
  10: [['#FBF7EC', '#17150F', '#8A5A12', '#5B5545'], ['#0E1220', '#FFFDF6', '#EBC77F', 'rgba(255,253,246,.72)']],
  12: [['#F6EBDD', '#1B120D', '#9B3A22', '#5F4B3E'], ['#17100D', '#FFFDF6', '#E9A566', 'rgba(255,253,246,.72)']]};
// ours, by the Eid and its day, the eve's first (the home's own choice too: EidPhotos.java); and the evening of its days
const EID_PHOTOS = {10: ['yUcH008GS6A', 'f5ZB0LHwi0s', 'LAj90eAXOZA', 'XDtzu1D2P8c'], 12: ['0rvKw0fDiHk', 'XDtzu1D2P8c', 't3dlLOhdEzs', 'LAj90eAXOZA', 'f5ZB0LHwi0s'], evening: '9hWJs7iblh8'},
  EID_LOW = {yUcH008GS6A: 60, '0rvKw0fDiHk': 60, f5ZB0LHwi0s: 8, XDtzu1D2P8c: 55, t3dlLOhdEzs: 92};   // which part of its height the band shows (0 the top, 100 the foot; else the middle)
const EID_SHOW = 20, EID_ROUND = 30;   // minutes: the greeting, then the usual page until the half hour is over (its cards, and no picture stays on the panel all day)
let EID_UP = false, EID_TURN = 0;
function eidEdge(e, dark){
  let s = '';
  const dia = (x, y, r, c) => `<path fill="${c}" d="M${x} ${y - r}l${r} ${r}l${-r} ${r}l${-r} ${-r}z"/>`, box = (y, h, c) => `<rect y="${y}" width="1920" height="${h}" fill="${c}"/>`;
  if(e === 10){
    const g = EID_LOOK[10][dark ? 1 : 0][0], dot = dark ? '#EBC77F' : '#C98A2B';
    for(let x = 0; x <= 1920; x += 96) s += `<path fill="${g}" d="M${x - 48} 70v-22h12v-16h12v-16h12v-16h24v16h12v16h12v16h12v22z"/>` + dia(x, 47, 9, dot);   // inside its point, as EidScreen's dots
  } else {
    const [cloth, deep, light, bright] = dark ? ['#5E1F17', '#17100D', '#F6EBDD', '#C8642F'] : ['#8E2F23', '#1B120D', '#F6EBDD', '#D9822B'];
    s = box(0, 70, cloth) + box(0, 5, deep) + box(8, 3, light) + box(57, 3, light) + box(63, 7, deep);
    for(let i = 0; i < 40; i++) s += `<path fill="${i % 2 ? deep : bright}" d="M${i * 48} 54l24 -38l24 38z"/>` + dia(i * 48 + 24, 43, 6, light) + dia(i * 48 + 48, 23, 5, light);
  }
  return `<svg viewBox="0 0 1920 69" preserveAspectRatio="none" aria-hidden="true">${s}</svg>`;
}
// the dawn and the sunrise of tomorrow: today's as the page has them (a source's, or their own minutes), moved by what the sums say the two days differ
function eidTomorrow(){
  try{
    const p = riyadhParts(), x = new Date(Date.UTC(p.y, p.mo - 1, p.d + 1)), min = (t, k) => { const [h, m] = String(t[k]).split(':').map(Number); return h * 60 + m; };
    const a = computePrayers({y: p.y, mo: p.mo, d: p.d}), b = computePrayers({y: x.getUTCFullYear(), mo: x.getUTCMonth() + 1, d: x.getUTCDate()});
    return ['Fajr', 'Sunrise'].map(k => { const v = min(DAY_TIMES, k) + min(b, k) - min(a, k); return isNaN(v) ? '' : SD_NAMES[k] + ' ' + fmtTime(Math.floor(v / 60), v % 60); }).filter(Boolean).join(SEP);
  }catch(e){ return ''; }
}
function eidBand(el, e, dark){   // their own photos, else one of ours
  const id = e.n && dark ? EID_PHOTOS.evening : EID_PHOTOS[e.eid][e.n], ours = BGS.concat(NIGHTS).find(b => b.u.includes(id + '.')), now = ours ? `url('${ours.u}')` : (document.querySelector('.photo') || {style: {}}).style.backgroundImage || '', put = (urls, w) => { el.innerHTML = ''; urls.forEach((u, i) => { const d = document.createElement('i'); d.style.flexGrow = w[i]; d.style.backgroundImage = u; if(u === now) d.style.backgroundPosition = '50% ' + (EID_LOW[id] || 50) + '%'; el.appendChild(d); }); };
  if(!el.children.length) put([now], [1]);
  const own = ownPhotos().filter((x, k) => !NIGHT_ON || CONFIG.ownDark.includes(k + 1));
  if(el.__turn === EID_TURN + id) return;
  el.__turn = EID_TURN + id;
  if(!own.length){ put([now], [1]); return; }
  const band = innerWidth / (innerHeight * .589), got = [], most = Math.min(own.length, CONFIG.lowram ? 3 : 5);
  const next = i => {
    if(!document.contains(el) || el.__turn !== EID_TURN + id) return;
    if(i < most && eidStrip(got.map(g => g[1]), band).w.length > got.length){
      const im = new Image(), u = own[(EID_TURN * 3 + i) % own.length].url;
      im.onload = () => { got.push([u, im.naturalWidth / im.naturalHeight]); next(i + 1); };
      im.onerror = () => next(i + 1);
      im.src = u;
      return;
    }
    if(!got.length) return;
    const s = eidStrip(got.map(g => g[1]), band), urls = got.slice(0, s.own).map(g => `url('${g[0]}')`);
    if(s.w.length > s.own) urls.push(now);
    put(urls, s.w);
  };
  next(0);
}
function eidDate(n, h){
  const [y, mo, d] = dayOf(n);
  return gregFmt({timeZone:'UTC', weekday:'long', day:'numeric', month:'long'}).format(new Date(Date.UTC(y, mo - 1, d, 12))).replace('،', '')
    + (CONFIG.noHijri ? '' : SEP + ar(h.d) + ' ' + (typeof HIJRI_EN !== 'undefined' ? HIJRI_EN : HIJRI_MONTHS)[h.m - 1]);
}
// every minute, by the page: the city's time and its day (dayNo). One full page at a time (the home's order, OverHome.java): the last iftar's countdown and its calm line first, and the
// greeting comes the moment they have gone (iftarHide)
function eidDraw(p, n){
  const min = p.h * 60 + p.mi, set = sdMins('Maghrib'), rise = sdMins('Sunrise');
  const e = !(IFTAR && IFTAR.up()) && !(MORNING && MORNING.up()) && CONFIG.occasion && !_Q.get('clean') && !clockOff() && min % EID_ROUND < EID_SHOW ? eidAt(n, min, set == null ? -1 : set) : null;
  let el = document.querySelector('body > .eid:not(.tk)');
  if(!e){
    if(!EID_UP) return;
    EID_UP = false;
    document.documentElement.classList.remove('eidup');
    if(el){ el.classList.remove('on'); setTimeout(() => el.remove(), CONFIG.lowram ? 0 : 900); }
    return;
  }
  const dark = !e.n || min < (rise == null ? 360 : rise) || min >= (set == null ? 1080 : set), key = e.eid + (dark ? 'd' : 'l');
  if(!EID_UP || !el){
    if(el) el.remove();
    el = document.createElement('div');
    el.className = 'eid';
    el.innerHTML = '<div class="eid-band"></div><div class="eid-ground"></div><div class="eid-in"><div class="eid-say"><div class="eid-over"></div><div class="eid-title"></div><div class="eid-under"></div></div>'
      + '<div class="eid-now"><div class="eid-date"></div><div class="eid-clock"><span></span><small></small></div><div class="eid-next"></div></div></div>';
    document.body.appendChild(el);
    EID_UP = true; EID_TURN++;
    void el.offsetWidth;
    el.classList.add('on');
    setTimeout(() => { if(EID_UP) document.documentElement.classList.add('eidup'); }, CONFIG.lowram ? 0 : 850);   // what is under it is not drawn at all then
  }
  const q = c => el.querySelector('.eid-' + c);
  if(el.__key !== key){
    el.__key = key;
    ['--eg', '--ew', '--ek', '--es'].forEach((v, i) => el.style.setProperty(v, EID_LOOK[e.eid][dark ? 1 : 0][i]));
    const old = el.querySelector('svg');
    if(old) old.remove();
    q('ground').insertAdjacentHTML('afterend', eidEdge(e.eid, dark));
  }
  eidBand(q('band'), e, dark);
  q('in').style.transform = (document.querySelector('.stage') || {style: {}}).style.transform || '';   // the page's own small moves (pixelShift)
  let who = '';
  try{ who = window.UrtvNative && window.UrtvNative.eidName ? String(window.UrtvNative.eidName() || '').trim() : ''; }catch(x){}   // «اسمك في التحية»; the app says none while there are guests
  const wish = 'كل عام وأنتم بخير' + (who ? SEP + '\u2068' + who + '\u2069' : '');
  setText(q('over'), e.n ? EID_DAYS[e.eid][e.n - 1] + (e.n === 1 && rise != null && min < rise ? SEP + 'الشروق' + ' ' + fmtTime(Math.floor(rise / 60), rise % 60) : '')
    : (e.eid === 10 ? 'عيد الفطر' : 'عيد الأضحى') + SEP + eidDate(n + 1, {m: e.eid, d: e.eid === 10 ? 1 : 10}));
  setText(q('title'), e.n ? 'عيدكم مبارك' : 'بكرة العيد');
  setText(q('under'), e.n ? wish : eidTomorrow() || wish);
  const t = timeParts(p.h, p.mi), np = document.getElementById('np');
  setText(q('date'), eidDate(n, houseHijri(n)));
  setText(q('clock').firstChild, t.t);
  setText(q('clock').lastChild, t.u);
  setHTML(q('next'), np && !np.hidden ? '<b>' + esc(sdText('np-t')) + '</b>' : !e.n && min >= sdMins('Isha') ? '' : sdNext());   // the eve after Isha: its next prayer is the dawn beside it
}

// ---- 4.5 «تكبير العيد» (#takbeer=1; the home has the same card, TakbeerCard): after the prayer a card where the dua of the adhan stands, for five minutes, and one turn of the whole page beside
// the greeting's. The words are one file (assets/shared/takbeer.json, copied from binbaz.org.sa/fatwas/8774), put in here by src/build.py after the translation: the same in every language.
const TAKBEER = __TAKBEER__, TK_STAY = 5, TK_TURN = 5, TK_PRAYERS = ['Fajr', 'Dhuhr', 'Asr', 'Maghrib', 'Isha'];
let TK_NOW = '', TK_UP = false;
// after which prayers (0 to 4 today's, 5 last night's Isha): TakbeerRule.counts; tests/takbeer_rule_test.py runs the two side by side
function tkCounts(m, d, eve, i){
  if(m === 12) return i === 5 ? d >= 10 && d <= 13 : d >= 9 && (d <= 12 || d === 13 && i <= 2);
  return m === 10 ? d === 1 && (i === 0 || i === 5) : m === 9 && eve && (i === 3 || i === 4);
}
// when its card comes, in minutes of today: after the iqama and the prayer. times: the five of today, then yesterday's own Isha (tkLast)
const tkAt = (i, times, friday) => i === 5 ? times[times.length > 5 ? 5 : 4] - 1440 + CONFIG.iqama.Isha + 10 : times[i] + (i === 1 && friday ? 40 : CONFIG.iqama[TK_PRAYERS[i]] + 10);
const tkDue = (h, eve, min, times, friday, from = 0, stay = TK_STAY) => [0, 1, 2, 3, 4, 5].findIndex(i => tkCounts(h.m, h.d, eve, i) && min >= tkAt(i, times, friday) + from && min < tkAt(i, times, friday) + from + stay);
// the page's turn: minutes 20 to 25 of the half hour, after the greeting's; the Fitr from Maghrib of its eve to 20 minutes after the sunrise, the Adha once after each prayer. Its small line, or ''
function tkTurn(h, eve, min, times, rise, friday){
  const at = min % EID_ROUND - EID_SHOW;
  if(at < 0 || at >= TK_TURN) return '';
  if(eve) return min >= times[3] ? 'ليلة العيد، وقت التكبير' : '';
  if(h.m === 10) return h.d !== 1 || min >= rise + 20 ? '' : min < times[0] ? 'ليلة العيد، وقت التكبير' : 'صباح العيد، وقت التكبير';
  const i = tkDue(h, eve, min - at, times, friday, TK_STAY, EID_ROUND);
  return i < 0 ? '' : h.d === 9 && i < 3 ? 'يوم عرفة، بعد الصلاة' : h.d === 9 || h.d === 10 && i === 5 ? 'ليلة العيد، بعد الصلاة' : h.d === 10 ? 'يوم العيد، بعد الصلاة' : 'أيام التشريق، بعد الصلاة';
}
function tkHide(){
  if(!TK_NOW) return;
  TK_NOW = '';
  document.querySelector('.tk-card').hidden = true;
  remNative('reminderShown', false);
  if(MORNING) MORNING.back();
}
function tkAway(){   // «تم», or any key: until the next prayer
  try{ localStorage.setItem('tkShut', TK_NOW); }catch(e){}
  tkHide();
  return true;
}
let TK_LAST = {};
function tkLast(n){   // day n - 1's own Isha in minutes of that day (past 1440: after its midnight), worked out once
  const y = new Date((n - 1) * 86400000), key = n + '|' + CONFIG.prayerAdj;
  if(TK_LAST.key !== key){
    const [h, mi] = adjustedTimes(computePrayers({y: y.getUTCFullYear(), mo: y.getUTCMonth() + 1, d: y.getUTCDate()})).Isha.split(':').map(Number);
    TK_LAST = {key, at: h * 60 + mi};
  }
  return TK_LAST.at;
}
function tkDraw(p, n){
  const h = houseHijri(n), min = p.h * 60 + p.mi, times = TK_PRAYERS.map(k => { const x = PRAYERS.find(q => q.key === k); return x ? x.h * 60 + x.mi : NaN; }), rise = sdMins('Sunrise');
  if(CONFIG.takbeer) times.push(tkLast(n));
  const may = CONFIG.takbeer && !CONFIG.widget && !ADHAN_LIVE && !(IFTAR && IFTAR.up()) && !clockOff(), e = may ? eidAt(n, 1439, 0, true, '') : null, eve = !!e && e.eid === 10 && !e.n;
  const line = may && !_Q.get('clean') ? tkTurn(h, eve, min, times, rise == null ? 360 : rise, isFriday()) : '';
  tkPage(line, h.m === 12, p);
  const i = !may || line || REM_NOW || DUA_NOW ? -1 : tkDue(h, eve, min, times, isFriday()), k = i < 0 ? '' : TK_PRAYERS[Math.min(i, 4)], id = i < 0 ? '' : (i === 5 ? n - 1 : n) + '-' + k;
  let shut = ''; try{ shut = localStorage.getItem('tkShut'); }catch(x){}
  if(i < 0 || id === shut || adhanHidden(ADHAN_BIT[k])){ tkHide(); return; }
  if(TK_NOW) return;
  TK_NOW = id;
  let el = document.querySelector('.tk-card');
  if(!el){
    el = document.createElement('div');
    el.className = 'rm tk-card';
    el.setAttribute('role', 'alertdialog');
    el.innerHTML = '<div><div class="tk-name"></div><div class="tk-words" lang="ar" dir="rtl"></div></div><button type="button"></button>';
    setText(el.querySelector('.tk-name'), 'تكبير العيد');
    setText(el.querySelector('.tk-words'), TAKBEER);
    setText(el.querySelector('button'), 'تم');
    el.querySelector('button').onclick = tkAway;
    document.body.appendChild(el);
  }
  el.hidden = false;
  remNative('reminderShown', true);
}
function tkPage(line, adha, p){
  let el = document.querySelector('.eid.tk');
  if(!line){
    if(!TK_UP) return;
    TK_UP = false;
    if(!EID_UP) document.documentElement.classList.remove('eidup');
    if(el){ el.classList.remove('on'); setTimeout(() => el.remove(), CONFIG.lowram ? 0 : 900); }
    return;
  }
  if(!TK_UP || !el){
    if(el) el.remove();
    el = document.createElement('div');
    el.className = 'eid tk';
    el.innerHTML = '<div class="eid-band"><i></i></div><div class="eid-ground"></div>' + eidEdge(adha ? 12 : 10, true) + '<div class="eid-in"><div class="tk-say"><div class="eid-over"></div><div class="tk-words" lang="ar" dir="rtl"></div></div><div class="tk-foot"><span></span><div class="tk-now"><b></b><span></span></div></div></div>';
    ['--eg', '--ew', '--ek', '--es'].forEach((v, i) => el.style.setProperty(v, EID_LOOK[adha ? 12 : 10][1][i]));
    const photo = BGS.concat(NIGHTS).find(b => b.u.includes((adha ? EID_PHOTOS.evening : EID_PHOTOS[10][0]) + '.')), band = el.querySelector('i');
    band.style.backgroundImage = photo ? `url('${photo.u}')` : (document.querySelector('.photo') || {style: {}}).style.backgroundImage || '';
    band.style.backgroundPosition = adha ? '50% 66%' : '50% 78%';
    setText(el.querySelector('.tk-words'), TAKBEER);
    document.body.appendChild(el);
    TK_UP = true;
    void el.offsetWidth;
    el.classList.add('on');
    setTimeout(() => { if(TK_UP) document.documentElement.classList.add('eidup'); }, CONFIG.lowram ? 0 : 850);
  }
  const t = timeParts(p.h, p.mi);
  setText(el.querySelector('.eid-over'), line);
  setText(el.querySelector('.tk-foot').firstChild, adha ? 'من فجر عرفة إلى عصر اليوم الثالث عشر' : 'إلى صلاة العيد');
  setText(el.querySelector('.tk-now b'), t.t);
  setText(el.querySelector('.tk-now span'), t.u);
  el.querySelector('.eid-in').style.transform = (document.querySelector('.stage') || {style: {}}).style.transform || '';
}
EID = {tick: (p, n) => { eidDraw(p, n); tkDraw(p, n); }, up: () => !!TK_NOW, hush: tkHide, away: tkAway};
