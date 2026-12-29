// 4.5 «صباح المدرسة» (#school=1, only while the family has it on): the minutes before they leave on a school day, over the screensaver, as the home's own page (SchoolScreen.java). What is up and
// what it counts is the home app's to say (SchoolRule.java, through UrtvNative.school): this page tells it the city's day and minute, the house's Hijri day and its own weather once a minute, and
// only draws the answer. Built into dist/school.js (and school-en.js) by src/build.py, read by the page (morningTick, loadPart) from four in the morning on. Nothing here has a timer.
const SCM_STAMP = 'SCHOOL_BUILD:__BUILD__:', SCM_EN = document.documentElement.lang === 'en';
let SCM = null, SCM_EL = null, SCM_AT = -1, SCM_NEXT = 0, SCM_SINCE = 0, SCM_OPEN = 0, SCM_FOCUS = 0, SCM_MINE = false, SCM_GONE = 0;
function scmAsk(day, min){
  const h = hijriToday();
  let q = 'day=' + day + '&min=' + min + '&hy=' + h.y + '&hm=' + h.m + '&hd=' + h.d;
  if(WX.where === CONFIG.latitude + ',' + CONFIG.longitude && Date.now() - WX.at < WX_STALE_MS && [WX.temp, WX.code].every(Number.isFinite)) q += '&temp=' + WX.temp.toFixed(1) + '&code=' + WX.code;
  try{ return JSON.parse(window.UrtvNative.school(q)); }catch(e){ return null; }
}
function scmTick(p){
  const day = dayNo(p.y, p.mo, p.d), min = p.h * 60 + p.mi, at = day * 1440 + min;
  if(at !== SCM_AT && (at >= SCM_NEXT || at < SCM_AT)){   // once a minute in its minutes, else when the home said; a clock that was put back asks anew
    const was = SCM;
    let s = clockOff() ? {wait: 10} : scmAsk(day, min);
    if(!s && was && was.day === day && at > SCM_AT && min <= was.leave) s = Object.assign({}, was, {left: was.leave - min});   // the home was slow this once
    SCM = s && typeof s.left === 'number' && day * 1440 + s.leave > SCM_GONE ? Object.assign(s, {day}) : null;
    SCM_NEXT = at + (s && s.wait > 0 ? s.wait : 1);
    if(SCM && !was) adhanLiveTick();
  }
  SCM_AT = at;
  scmDraw();
}
function scmDraw(){
  const s = !ADHAN_LIVE && !(IFTAR && IFTAR.up()) && SCM;   // prayer first
  if(!s) return scmHide();
  if(!SCM_EL){ scmBuild(); SCM_SINCE = Date.now(); SCM_FOCUS = 0; }
  const q = c => SCM_EL.querySelector(c), n = s.left, take = ['', 'خذوا المظلة', 'خذوا الجاكيت', 'حر، خذوا موية'];
  SCM_EL.classList.toggle('now', !n);
  setText(q('.scm-n'), n ? ar(n) : 'يلا نطلع');
  setText(q('.scm-u'), SCM_EN ? n === 1 ? 'minute' : 'minutes' : n === 2 ? 'دقيقتين' : n >= 3 && n <= 10 ? 'دقائق' : 'دقيقة');
  const boxes = [];
  if(typeof s.take === 'number') boxes.push([ar(Math.round(WX.temp)) + '°', take[s.take] || WX_CODES[WX.code] || '']);
  if(s.what) boxes.push([s.what, s.whose, SCM_EN ? 'Today: ' : 'اليوم ']);   // the person's own words, each in its own direction (bdi)
  boxes.push(['طلعنا', s.off ? 'وينطفي التلفزيون' : 'الله يحفظكم']);
  if(setHTML(q('.scm-bx'), boxes.map(b => '<div><b>' + (b[2] || '') + '<bdi>' + esc(b[0]) + '</bdi></b><p><bdi>' + esc(b[1]) + '</bdi></p></div>').join(''))) q('.scm-bx').querySelectorAll('b,p').forEach(b => {   // one line each, smaller when they need it
    const r = b.clientWidth / (b.scrollWidth || 1);
    if(r > 0 && r < 1) b.style.fontSize = parseFloat(getComputedStyle(b).fontSize) * Math.max(.55, r * .98) + 'px';
  });
  q('.scm-no').hidden = s.kids;
  if(s.kids) SCM_FOCUS = 0;
  scmFocus(SCM_FOCUS);
  const card = !!(REM_NOW || DUA_NOW);   // a card over it has the keys; after it they are this page's again
  if(card) SCM_MINE = false; else if(!SCM_MINE){ remNative('reminderShown', true); SCM_MINE = true; }
}
function scmFocus(k){
  SCM_FOCUS = k;
  SCM_EL.querySelector('.scm-bx').lastChild.classList.toggle('on', !k);
  SCM_EL.querySelector('.scm-no').classList.toggle('on', !!k);
}
function scmBuild(){
  if(!document.getElementById('scm-css')){
    const st = document.createElement('style');
    st.id = 'scm-css';
    st.textContent = `
  .scm{position:fixed;top:0;right:0;bottom:0;left:0;z-index:8;overflow:hidden;background:#3B2A1C center/cover no-repeat;color:#FFFDF6;font-weight:400;contain:strict;text-align:center}
  html.morning .adbar{z-index:9}html.morning .rm{z-index:10}html.morning .stage{visibility:hidden}
  .scm-sh{position:absolute;top:0;right:0;bottom:0;left:0;background:linear-gradient(rgba(20,14,8,.45),rgba(20,14,8,.25) 50%,rgba(20,14,8,.7))}
  .scm-l,.scm-n,.scm-u{position:absolute;left:5.73vw;right:5.73vw;white-space:nowrap;font-weight:500;font-size:4.8vh}
  .scm-l{top:13.9vh}.scm-u{top:57vh}
  .scm .scm-n{top:19.3vh;height:40.7vh;line-height:40.7vh;font-family:'ThmanyahDisplay','Thmanyah',serif;font-weight:700;font-size:31.5vh;text-shadow:0 .55vh 3.7vh rgba(0,0,0,.45)}
  .scm.now .scm-n{font-size:18.5vh}.scm.now .scm-l,.scm.now .scm-u{display:none}
  .scm-bk,.scm-no{position:absolute;top:6.1vh;font-size:2.8vh;color:rgba(255,253,246,.72)}
  .scm-bk{right:5.73vw}.scm-no{left:5.73vw;top:5.2vh;font-weight:500;padding:.9vh 2.4vh 1.1vh;border-radius:2.6vh;background:rgba(45,47,51,.68)}
  html[lang="en"] .scm-bk{right:auto;left:5.73vw}html[lang="en"] .scm-no{left:auto;right:5.73vw}
  .scm-bx{position:absolute;bottom:7.2vh;left:5.15vw;right:5.15vw;display:flex}
  .scm-bx div{flex:1 1 0;min-width:0;height:13vh;margin:0 .57vw;box-sizing:border-box;padding:0 1.5vw;display:flex;flex-direction:column;justify-content:center;background:rgba(45,47,51,.68);border-radius:2.6vh}
  .scm-bx b{font-weight:500;font-size:4.1vh;line-height:1.35;white-space:nowrap}.scm-bx p{margin:.2vh 0 0;font-size:2.6vh;line-height:1.4;white-space:nowrap;color:rgba(255,253,246,.72)}
  .scm .on{background:#FFFDF6;color:#17150F}.scm .on p{color:#5B5545}`;
    document.head.appendChild(st);
  }
  SCM_EL = document.createElement('div');
  SCM_EL.className = 'scm';
  SCM_EL.innerHTML = '<div class="scm-sh"></div><div class="scm-bk"></div><div class="scm-no"></div><div class="scm-l"></div><div class="scm-n"></div><div class="scm-u"></div><div class="scm-bx"></div>';
  setText(SCM_EL.querySelector('.scm-bk'), 'زر الرجوع يخفيها اليوم');
  setText(SCM_EL.querySelector('.scm-no'), 'ما نبيها');
  setText(SCM_EL.querySelector('.scm-l'), 'باقي ونطلع');
  if(NIGHTS[0]) SCM_EL.style.backgroundImage = 'url("' + NIGHTS[0].u.replace(/night\/[^/]*$/, 'school/dunes.jpg') + '")';   // beside our other photos, in the app and in the repository
  document.body.appendChild(SCM_EL);
  document.documentElement.classList.add('morning');
}
function scmHide(){
  if(!SCM_EL) return;
  document.documentElement.classList.remove('morning');
  SCM_EL.remove(); SCM_EL = null;   // and its photo
  if(SCM_MINE && !REM_NOW && !DUA_NOW) remNative('reminderShown', false);
  SCM_MINE = false;
}
// OK is the button that is white, the arrows go between the two, Back puts it away for today; any other key is the screensaver's own (it ends, as always)
function scmKey(k){
  if(k === 'away') return false;
  if(Date.now() - SCM_SINCE < 1000) return true;   // pressed for what was there before it: its button turns the TV off
  if(k === 'move' || k === 'up' || k === 'down'){ if(!SCM.kids) scmFocus(k === 'up' ? 1 : k === 'down' ? 0 : 1 - SCM_FOCUS); return true; }
  if(k !== 'back' && Date.now() - SCM_OPEN < 1000) return true;   // a second OK meant for the card that has just gone
  remNative('schoolPress', k === 'back' ? 'today' : SCM_FOCUS ? 'never' : 'gone', SCM.day, SCM.leave);
  SCM_GONE = SCM.day * 1440 + (k === 'back' || SCM_FOCUS ? 1440 : SCM.leave);   // not again, also while the home is still writing it; the second time of the day may still come
  SCM = null;
  SCM_NEXT = SCM_AT + 1;
  scmHide();
  eidTick();   // on such a morning the greeting was waiting for this
  return true;
}

MORNING = {
  stamp: SCM_STAMP,
  tick: scmTick,
  heard: scmDraw,   // an adhan began or ended
  back: () => { if(SCM_EL){ SCM_MINE = false; SCM_OPEN = Date.now(); scmDraw(); } },   // a card over it was closed and has just given the keys back to the app: they are this page's again, at once (its buttons a second later: scmKey)
  asks: () => !!SCM,
  up: () => !!SCM_EL,
  key: scmKey,
};
