/* «طريقة اللعب» on the phone (PhoneHowTo.java, docs/GAMES-KIT.md): three steps drawn with the page's own pieces, fetched when the «!» is pressed. The words come from the TV. */
window.urHow = (function () {
  'use strict';
  var DATA = /*UR-HOWTO*/null, H = document.documentElement, AR = H.lang !== 'en', W = DATA && DATA[AR ? 'ar' : 'en'];
  if (!W) return function () {};
  var QUIZ = DATA.id === 'quiz', still = /\bsm\b/.test(H.className) || (window.matchMedia && matchMedia('(prefers-reduced-motion: reduce)').matches);
  var box, body, step = 0, beat = 0, timer = 0, again = 0, all = false, from;
  var BEATS = QUIZ ? [[1500, 2200], [1500, 500, 2600], [2000, 2800]] : [[1500, 2400], [1500, 500, 2800], [1600, 3000]];
  // the page of «الأسرع» has the digits of the TV (LATIN), the page of the other games those of its language
  function num(n) { n = String(n); return AR && window.LATIN !== true ? n.replace(/\d/g, function (d) { return String.fromCharCode(1632 + +d); }) : n; }
  function el(tag, cls, kids, at) {
    var e = document.createElement(tag); if (cls) e.className = cls; if (at) for (var k in at) e.setAttribute(k, at[k]);
    (kids == null ? [] : [].concat(kids)).forEach(function (c) { if (c) e.appendChild(typeof c === 'string' ? document.createTextNode(c) : c); }); return e;
  }
  var css = '#uh{position:fixed;top:0;left:0;right:0;bottom:0;z-index:20;background:#101A3A;color:#fff;overflow-y:auto;-webkit-overflow-scrolling:touch}'
    + '#uh *{box-sizing:border-box}#uh .in{max-width:480px;min-height:100%;margin:0 auto;padding:14px 18px 18px;padding-bottom:calc(18px + env(safe-area-inset-bottom,0px));display:flex;flex-direction:column}'
    + '#uh h2{font-size:22px;font-weight:700;line-height:48px;color:#FFD15C;text-align:center;margin:0}'
    + '#uh .pic{position:relative;flex:1 1 auto;min-height:300px;max-height:470px;display:flex;flex-direction:column;align-items:center;justify-content:center}'
    + '#uh .say{font-size:29px;font-weight:700;line-height:1.35;text-align:center;min-height:80px;display:flex;align-items:center;justify-content:center;padding:6px 0 10px;text-wrap:balance}'
    + '#uh .bar{display:flex;align-items:center;justify-content:space-between;margin-bottom:14px}#uh .bar button{width:64px;height:56px;border-radius:20px;background:rgba(255,255,255,.18);font-size:24px;text-align:center}'
    + '#uh .dots{display:flex;align-items:center}#uh .dots span{width:40px;height:40px;margin:0 5px;border-radius:13px;background:rgba(255,255,255,.18);font-size:21px;font-weight:700;line-height:37px;text-align:center;transform:scale(.82)}#uh .dots .on{background:#F2A93B;color:#16140F;transform:none}'
    + '#uh .go2{box-shadow:none;background:#F2A93B;color:#16140F}#uh .more{min-height:52px;width:100%;text-align:center;font-size:20px;font-weight:700;margin-top:4px;color:#fff}'
    + '#uh .tv{width:100%;max-width:400px;border-radius:24px;background:#24201A;padding:9px}#uh .scr1{position:relative;border-radius:16px;overflow:hidden;background:#1F4A80;padding:12px}#uh .foot{width:96px;height:10px;border-radius:0 0 8px 8px;background:#24201A}'
    + '#uh .q{background:#FBF8F1;color:#16140F;border-radius:14px;font-size:21px;font-weight:700;line-height:1.35;text-align:center;padding:10px 10px 14px}#uh .tm{height:9px;border-radius:5px;background:rgba(23,20,15,.4);margin:10px 0;overflow:hidden}#uh .tm i{display:block;height:100%;background:#F2A93B}'
    + '#uh .o{display:grid;grid-template-columns:1fr 1fr;grid-gap:8px}#uh .o span{background:#FBF8F1;color:#16140F;border-radius:12px;font-size:17px;font-weight:700;text-align:center;padding:5px 4px 9px}'
    + '#uh .ph{position:relative;width:232px;height:330px;border-radius:38px;background:#FBF8F1;padding:9px}#uh .gl{position:relative;height:100%;border-radius:30px;overflow:hidden;background:linear-gradient(#17396A,#2A5C96);padding:14px 10px;display:flex;flex-direction:column;justify-content:center}'
    + '#uh .gl.ok{background:linear-gradient(#0F5B47,#1B8265)}#uh .gl.bl{background:linear-gradient(#235887,#2E78BD)}#uh .g4{display:grid;grid-template-columns:minmax(0,1fr) minmax(0,1fr);grid-gap:9px}#uh .g4 b{display:flex;align-items:center;justify-content:center;height:136px;border-radius:22px;background:#FBF8F1;color:#16140F;font-size:23px;font-weight:700;padding-bottom:4px}#uh[lang=en] .g4 b{font-size:18px}#uh[lang=en] .big{font-size:42px}#uh .hv .scr1{padding:0;background:#16202E}#uh .wn{width:100%}#uh .wn .mid{font-size:34px;color:#FFD15C;margin:0}'
    + '#uh .g4 .off{background:rgba(23,20,15,.38);color:rgba(255,255,255,.82)}#uh .g4 .on,#uh .bz{background:#F2A93B}#uh .bz{color:#16140F;border-radius:30px;font-size:58px;font-weight:700;height:190px;display:flex;align-items:center;justify-content:center;padding-bottom:12px;margin-top:14px}#uh .lt{align-self:center;background:#FBF8F1;color:#16140F;border-radius:20px;font-size:38px;font-weight:700;line-height:1.5;padding:0 26px 8px}'
    + '#uh .big{font-size:52px;font-weight:700;line-height:1.35;text-align:center}#uh .mid{font-size:25px;font-weight:700;line-height:1.4;text-align:center;margin-top:6px}'
    + '#uh .fg{position:absolute;width:66px;height:66px;margin:-33px 0 0 -33px;border-radius:33px;background:rgba(22,20,15,.42)}'
    + '#uh .rk{width:100%;max-width:400px}#uh .rk div{display:flex;align-items:center;border-radius:20px;background:rgba(255,255,255,.14);font-size:24px;font-weight:700;padding:8px 16px 12px;margin-top:10px}#uh .rk .on{background:#F2A93B;color:#16140F;font-size:30px;padding:14px 16px 20px}#uh .rk em{font-style:normal;width:44px}#uh .rk u{text-decoration:none;flex:1}'
    + '#uh .rl h3{font-size:22px;font-weight:700;color:#FFD15C;margin:16px 0 4px}#uh .rl p{font-size:19px;line-height:1.55;margin:0 0 6px}#uh .rl{padding-bottom:18px;flex:1}'
    + '@media (max-height:640px){#uh .pic{min-height:236px}#uh .ph{height:236px;width:212px}#uh .g4 b{height:98px}#uh .bz{height:128px;font-size:46px;margin-top:8px}#uh .lt{font-size:28px}#uh .say{font-size:24px;min-height:70px;padding:0 0 6px}#uh .go2{min-height:60px}#uh .bar{margin-bottom:8px}#uh .bar button{height:50px}#uh .in{padding-top:4px;padding-bottom:4px}#uh h2{line-height:40px}#uh .more{min-height:48px;margin-top:0}}'
    + (still ? '' : '#uh .in1{animation:uh1 .32s ease-out both}@keyframes uh1{from{opacity:0;transform:translateY(14px)}}#uh .fg{animation:uh2 .3s ease-out both}@keyframes uh2{from{opacity:0;transform:scale(1.9)}}#uh .pop{animation:uh3 .34s ease-out both}@keyframes uh3{from{transform:scale(.88)}}#uh .tm i{transform-origin:right;animation:uh4 9s linear both}[dir=ltr] #uh .tm i{transform-origin:left}@keyframes uh4{to{transform:scaleX(.4)}}');

  function tv(kids, cls) { return el('div', cls, [el('div', 'tv', el('div', 'scr1', kids)), el('div', 'foot')], { style: 'display:flex;flex-direction:column;align-items:center;width:100%' }); }
  function phone(kids, ground) { return el('div', 'ph', el('div', 'gl' + (ground || ''), kids)); }
  function finger(x, y) { return el('i', 'fg', null, { style: 'left:' + x + '%;top:' + y + '%' }); }
  // the hive: the blue team's row from one of its sides to the other, some red cells; around it the sides in the teams' own colours, as on the TV
  function hive(lit, won) {
    var s = '', r, c, own, x, y, w = 33, blue = [0, 1, 3, 2, 4], red = { '0-3': 1, '1-3': 1, '3-1': 1 }, k = 0, letters = DATA.a[AR ? 0 : 1];
    for (r = -1; r < 6; r++) for (c = -3; c < 8; c++) {
      var side = r >= 0 && r < 5, cell = side && c >= 0 && c < 5, on = r === 2 && blue.indexOf(c) >= 0 && blue.indexOf(c) < lit, ch = cell ? letters.charAt(k++) : '';
      own = !cell ? (side ? '#1C4468' : '#5C2A24') : on ? (won ? '#5DB2F5' : '#2E78BD') : red[r + '-' + c] ? (won ? '#5A2F2A' : '#B94632') : won ? '#33404F' : '#FFFDF8';
      x = 88 + c * w + (r % 2 ? w / 2 : 0); if (AR) x = 320 - x; y = 34 + r * 28;
      s += '<g transform="translate(' + x + ' ' + y + ')"><path d="M0-17L14.5-8.5V8.5L0 17-14.5 8.5V-8.5Z" fill="' + own + '"/>' + (cell ? '<text y="5" text-anchor="middle" font-size="15" font-weight="700" fill="' + (on && won ? '#16140F' : own === '#FFFDF8' ? '#16140F' : won && !on ? '#7C8896' : '#fff') + '">' + ch + '</text>' : '') + '</g>';
    }
    var e = el('div', 'pop'); e.innerHTML = '<svg viewBox="0 0 320 180" width="100%" style="display:block" aria-hidden="true">' + s + '</svg>'; return e;
  }
  function picture() {
    var w = W.w, b = still ? BEATS[step].length - 1 : beat, names;
    if (QUIZ) {
      if (step === 0) return tv([el('div', 'q', w[0]), el('div', 'tm', el('i')), el('div', 'o' + (b ? '' : ' in1'), [1, 2, 3, 4].map(function (i) { return el('span', null, w[i]); }))], b ? '' : 'in1');
      if (step === 1) return phone([el('div', 'g4', [1, 2, 3, 4].map(function (i) { return el('b', b < 2 ? '' : i === 2 ? 'on' : 'off', w[i]); })), b === 1 ? finger(AR ? 27 : 73, 34) : null]);
      if (b === 0) return phone([el('div', 'big pop', w[5]), el('div', 'mid', '+' + num(965))], ' ok');
      names = [[w[6], 965], [w[7], 925], [w[8], 0]]; return el('div', 'rk', names.map(function (n, i) { return el('div', (i ? '' : 'on ') + 'in1', [el('em', null, num(i + 1)), el('u', null, n[0]), el('span', null, num(n[1]))], { style: 'animation-delay:' + i * 0.12 + 's' }); }));
    }
    if (step === 0) return tv(hive(b ? 3 : 1), (b ? '' : 'in1') + ' hv');
    if (step === 1) return b < 2 ? phone([el('div', 'lt', AR ? 'ن' : 'P'), el('div', 'bz', w[2]), b ? finger(50, 66) : null], ' bl') : phone([el('div', 'big pop', w[3]), el('div', 'mid', w[4])], ' bl');
    return el('div', 'wn', [tv(hive(b ? 5 : 4, b), (b ? '' : 'in1') + ' hv'), el('div', 'mid', b ? w[5] : ' ')]);
  }
  function paint(turn) {
    body.pic.textContent = ''; body.pic.appendChild(picture());
    if (turn) { body.say.textContent = W.l[step]; body.dots.textContent = ''; for (var i = 0; i < 3; i++) body.dots.appendChild(el('span', i === step ? 'on' : '', num(i + 1))); }
    clearTimeout(timer); timer = setTimeout(next, still ? 6000 : BEATS[step][beat]);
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
    body = { pic: el('div', 'pic', null, { 'aria-hidden': 'true' }), say: el('div', 'say', null, { 'aria-live': 'polite' }), dots: el('div', 'dots', null, { 'aria-hidden': 'true' }) };
    var a = button('', AR ? '▶' : '◀', function () { go(-1); }, n[3]), b = button('', AR ? '◀' : '▶', function () { go(1); }, n[4]);
    box.appendChild(el('div', 'in', [el('h2', null, n[0]), body.pic, body.say, el('div', 'bar', [a, body.dots, b]), button('go2', n[2], function () { show(0); }), button('more', n[1], function () { all = true; draw(); })])); paint(true);
  }
  function key(e) { if (e.key === 'Escape') show(0); }
  function show(on) {
    if (!on) { if (!box) return; clearTimeout(timer); document.removeEventListener('keydown', key); document.body.removeChild(box); box = null; document.body.style.overflow = ''; if (from && from.focus) from.focus(); return; }
    if (box) return; if (!document.getElementById('uhs')) document.head.appendChild(el('style', null, css, { id: 'uhs' }));
    from = document.activeElement; step = beat = again = 0; all = false; box = el('div', null, null, { id: 'uh', lang: AR ? 'ar' : 'en', role: 'dialog', 'aria-modal': 'true', 'aria-label': W.n[0], tabindex: '-1' }); document.body.appendChild(box); document.body.style.overflow = 'hidden'; document.addEventListener('keydown', key); draw(); box.focus();
  }
  return show;
})();
