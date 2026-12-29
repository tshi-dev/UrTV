/* «طريقة اللعب» on the phone (PhoneHowTo.java, docs/GAMES-KIT.md): three steps, a small TV and under it a phone, each with its name over it, fetched when the «!» is pressed. The words and the pictures come from the TV
   (HowToShow.java): this file only draws them. The TV and the phone never change their size or their place; from beat to beat only what is on them changes. */
window.urHow = (function () {
  'use strict';
  var DATA = /*UR-HOWTO*/null, H = document.documentElement, AR = H.lang !== 'en', W = DATA && DATA[AR ? 'ar' : 'en'];
  if (!W) return function () {};
  var P = W.s.p, BEATS = W.s.b, still = /\bsm\b/.test(H.className) || (window.matchMedia && matchMedia('(prefers-reduced-motion: reduce)').matches);
  var box, body, step = 0, beat = 0, timer = 0, again = 0, all = false, from;
  // the page of «الأسرع» has the digits of the TV (LATIN), the page of the other games those of its language
  function num(n) { n = String(n); return AR && window.LATIN !== true ? n.replace(/(\d)\.(?=\d)/g, '$1٫').replace(/\d/g, function (d) { return String.fromCharCode(1632 + +d); }) : n; }
  function el(tag, cls, kids, at) {
    var e = document.createElement(tag); if (cls) e.className = cls; if (at) for (var k in at) e.setAttribute(k, at[k]);
    (kids == null ? [] : [].concat(kids)).forEach(function (c) { if (c) e.appendChild(typeof c === 'string' ? document.createTextNode(c) : c); }); return e;
  }
  var css = '#uh{position:fixed;top:0;left:0;right:0;bottom:0;z-index:20;background:#101A3A;color:#fff;overflow-y:auto;-webkit-overflow-scrolling:touch}'
    + '#uh *{box-sizing:border-box}#uh .in{max-width:480px;min-height:100%;margin:0 auto;padding:8px 18px 12px;padding-bottom:calc(12px + env(safe-area-inset-bottom,0px));display:flex;flex-direction:column}'
    + '#uh h2{font-size:22px;font-weight:700;line-height:44px;color:#fff;text-align:center;margin:0}'
    + '#uh .pic{flex:1 1 auto;display:flex;flex-direction:column;align-items:center;justify-content:center}'
    + '#uh .nm2{font-size:20px;font-weight:700;line-height:1.3;color:#FFD15C;text-align:center;padding:4px 0 14px}'
    + '#uh .tv{background:#FBF8F1;border-radius:14px;padding:7px}#uh .foot{width:92px;height:9px;border-radius:0 0 7px 7px;background:#E4DAC6;margin-bottom:20px}#uh .ph{background:#FBF8F1;border-radius:34px;padding:8px}'
    + '#uh .scr1{position:relative;overflow:hidden;border-radius:9px}#uh .ph .scr1{border-radius:27px}#uh .hwd{position:absolute;top:0;left:0;transform-origin:0 0}#uh .hwd>*{position:absolute}#uh .hwd b{display:flex;align-items:center;white-space:nowrap;line-height:1.3;font-weight:700}#uh .hwd .hw2{white-space:normal;text-align:center}'
    + '#uh .say{font-size:27px;font-weight:700;line-height:1.35;text-align:center;min-height:76px;display:flex;align-items:center;justify-content:center;padding:18px 0 16px;text-wrap:balance}'
    + '#uh .bar{display:flex;align-items:center;justify-content:space-between;margin-bottom:10px}#uh .bar button{width:64px;height:52px;border-radius:18px;background:rgba(255,255,255,.18);font-size:24px;text-align:center}'
    + '#uh .dots{display:flex;align-items:center}#uh .dots span{width:40px;height:40px;margin:0 5px;border-radius:13px;background:rgba(255,255,255,.18);font-size:21px;font-weight:700;line-height:37px;text-align:center}#uh .dots .on{background:#F2A93B;color:#16140F}'
    + '#uh .go2{box-shadow:none;background:#F2A93B;color:#16140F;min-height:60px}#uh .more{min-height:48px;width:100%;text-align:center;font-size:20px;font-weight:700;margin-top:2px;color:#fff}'
    + '#uh .rl h3{font-size:22px;font-weight:700;color:#FFD15C;margin:16px 0 4px}#uh .rl p{font-size:19px;line-height:1.55;margin:0 0 6px}#uh .rl{padding-bottom:18px;flex:1}'
    + '@media (max-height:700px){#uh .say{font-size:22px;min-height:60px;padding:8px 0 8px}#uh .bar{margin-bottom:6px}#uh .bar button{height:44px}#uh .in{padding-top:2px;padding-bottom:4px}#uh h2{line-height:34px;font-size:19px}#uh .go2{min-height:50px}#uh .more{min-height:44px;margin-top:0}#uh .nm2{font-size:17px;padding:0 0 8px}#uh .foot{margin-bottom:10px}}'
    + (still ? '' : '#uh .fg{animation:uh2 .3s ease-out both}@keyframes uh2{from{opacity:0;transform:translateY(70px)}}');

  /* one picture on its box, w x h: the shapes of HowToShow.Pic, `x` from the start of the line */
  function draw1(host, pic, w, h) {
    var k = host.clientWidth / w, wd = el('div', 'hwd'), side = AR ? 'right' : 'left', svg = '', texts = [], pairs = [];
    wd.style.cssText = 'width:' + w + 'px;height:' + h + 'px;transform:scale(' + k + ');background:linear-gradient(' + pic[0] + ',' + pic[1] + ')';
    function at(e, x, y, ww, hh) { e.style[side] = x + 'px'; e.style.top = y + 'px'; e.style.width = ww + 'px'; e.style.height = hh + 'px'; wd.appendChild(e); return e; }
    pic[2].forEach(function (o) {
      var t = o[0], e, i, d = '';
      if (t === 'h' || t === 'l') {
        if (t === 'h') { for (i = 0; i < 6; i++) d += (i ? 'L' : 'M') + ((AR ? w - o[1] : o[1]) + o[3] * Math.cos(Math.PI / 3 * i - Math.PI / 2)).toFixed(1) + ' ' + (o[2] + o[3] * Math.sin(Math.PI / 3 * i - Math.PI / 2)).toFixed(1); svg = '<path d="' + d + 'Z" fill="' + o[4] + '"/>'; }
        else svg = '<path d="M' + o[3].split(' ').join('L') + '" fill="none" stroke="' + o[2] + '" stroke-width="' + o[1] + '" stroke-linecap="round" stroke-linejoin="round"/>';
        e = el('div'); e.innerHTML = '<svg width="' + w + '" height="' + h + '" style="display:block" aria-hidden="true">' + svg + '</svg>'; at(e, 0, 0, w, h);
      } else if (t === 'c' || t === 'f') { i = t === 'f' ? 46 : o[3]; e = at(el('i', t === 'f' ? 'fg' : ''), o[1] - i, o[2] - i, 2 * i, 2 * i); e.style.borderRadius = '50%'; e.style.background = t === 'f' ? 'rgba(22,20,15,.44)' : o[4]; }
      else if (t === 'r') { e = at(el('i'), o[1], o[2], o[3], o[4]); e.style.borderRadius = o[5] + 'px'; e.style.background = o[6]; }
      else { e = at(el('b', null, el('span', null, num(o[7]))), o[1], o[2], o[3], o[4]); e.style.color = o[6]; e.style.justifyContent = t === 's' ? 'flex-start' : 'center'; e.style.fontSize = o[5] + 'px'; e.dir = AR ? 'rtl' : 'ltr'; if (t === 'w') e.className = 'hw2'; (t === 'w' ? pairs : texts).push([e, o]); }
    });
    host.textContent = ''; host.appendChild(wd);
    texts.forEach(function (x) { var is = x[0].firstChild.offsetWidth, most = x[1][3] - 4; if (is > most) x[0].style.fontSize = Math.max(12, Math.floor(x[1][5] * most / is)) + 'px'; });
    pairs.forEach(function (x) { var f = x[1][5], s = x[0].firstChild; while (f > 14 && (s.offsetHeight > x[1][4] || s.scrollWidth > x[1][3])) { f -= 2; x[0].style.fontSize = f + 'px'; } });
  }
  function paint(turn) {
    var b = BEATS[step][still ? BEATS[step].length - 1 : beat];
    draw1(body.tv, P[b[1]], 480, 270); draw1(body.ph, P[b[2]], 312, 552);
    if (turn) { body.say.textContent = W.l[step]; body.dots.textContent = ''; for (var i = 0; i < 3; i++) body.dots.appendChild(el('span', i === step ? 'on' : '', num(i + 1))); }
    clearTimeout(timer); timer = setTimeout(next, still ? 6000 : b[0]);
  }
  /* the two boxes: once, when the panel opens or the phone is turned; as big as the page leaves room for */
  function size() {
    if (!box || !body || all) return; var used = 0, room, w, tall = 0; body.say.style.minHeight = ''; W.l.forEach(function (t) { body.say.textContent = t; tall = Math.max(tall, body.say.offsetHeight); }); body.say.style.minHeight = tall + 'px'; body.say.textContent = W.l[step];   // room for the longest line: nothing moves from step to step
    body.tv.style.width = body.tv.style.height = body.ph.style.width = body.ph.style.height = '0px';
    [].forEach.call(body.pic.children, function (c) { used += c.offsetHeight; }); [].forEach.call(body.pic.parentNode.children, function (c) { if (c !== body.pic) used += c.offsetHeight; });
    room = Math.max(190, box.clientHeight - used - 54); w = Math.min(box.clientWidth - 60, 340);
    var th = Math.min(room * .36, w * .5625), ph = Math.min(room - th, 430);
    body.tv.style.height = Math.round(th) + 'px'; body.tv.style.width = Math.round(th / .5625) + 'px'; body.ph.style.height = Math.round(ph) + 'px'; body.ph.style.width = Math.round(ph * 312 / 552) + 'px';
  }
  function next() {
    if (!still && beat + 1 < BEATS[step].length) { beat++; paint(); return; }
    beat = 0; if (!still && again) { again = 0; paint(); return; }
    step = (step + 1) % 3; paint(true);
  }
  function go(d) { step = (step + d + 3) % 3; beat = 0; again = 1; paint(true); }
  function button(cls, words, f, label) { var b = el('button', cls, words, { type: 'button' }); if (label) b.setAttribute('aria-label', label); b.onclick = f; return b; }
  function draw() {
    clearTimeout(timer); box.textContent = ''; box.scrollTop = 0; var n = W.n;
    if (all) {
      box.appendChild(el('div', 'in', [el('h2', null, n[1]), el('div', 'rl', W.r.map(function (r) { return el('div', null, [el('h3', null, r[0])].concat(r[1].map(function (t, i) { return el('p', null, num(r[1].length > 1 ? (i + 1) + '. ' + t : t)); }))); })), button('go2', n[5], function () { all = false; draw(); })])); return;
    }
    body = { tv: el('div', 'scr1'), ph: el('div', 'scr1'), say: el('div', 'say', null, { 'aria-live': 'polite' }), dots: el('div', 'dots', null, { 'aria-hidden': 'true' }) };
    body.pic = el('div', 'pic', [el('div', 'nm2', n[6]), el('div', 'tv', body.tv), el('div', 'foot'), el('div', 'nm2', n[7]), el('div', 'ph', body.ph)], { 'aria-hidden': 'true' });
    var a = button('', AR ? '▶' : '◀', function () { go(-1); }, n[3]), b = button('', AR ? '◀' : '▶', function () { go(1); }, n[4]);
    box.appendChild(el('div', 'in', [el('h2', null, n[0]), body.pic, body.say, el('div', 'bar', [a, body.dots, b]), button('go2', n[2], function () { show(0); }), button('more', n[1], function () { all = true; draw(); })])); size(); paint(true);
  }
  function key(e) { if (e.key === 'Escape') show(0); }
  function turned() { if (box && !all) { size(); paint(); } }
  function show(on) {
    if (!on) { if (!box) return; clearTimeout(timer); document.removeEventListener('keydown', key); window.removeEventListener('resize', turned); document.body.removeChild(box); box = null; document.body.style.overflow = ''; if (from && from.focus) from.focus(); return; }
    if (box) return; if (!document.getElementById('uhs')) document.head.appendChild(el('style', null, css, { id: 'uhs' }));
    from = document.activeElement; step = beat = again = 0; all = false; box = el('div', null, null, { id: 'uh', lang: AR ? 'ar' : 'en', dir: AR ? 'rtl' : 'ltr', role: 'dialog', 'aria-modal': 'true', 'aria-label': W.n[0], tabindex: '-1' }); document.body.appendChild(box); document.body.style.overflow = 'hidden'; document.addEventListener('keydown', key); window.addEventListener('resize', turned); draw(); box.focus();
  }
  return show;
})();
