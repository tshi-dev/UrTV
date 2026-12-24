// 4.4 (the emulator matrix: Android 8.0 and 8.1 with their first WebView, Chrome 58 and 61, and 9 with 66). Every CSS property, value, function, selector and
// at-rule, and every built-in function and object of the built pages (dist/tv.html, tv-en.html, sports.js, sports-en.js) is looked up in tests/fixtures/chrome58.tsv,
// what Chrome learned after 58. The CSS is read as such a WebView gets it, after the page's own oldSheet(). A newer name fails here unless it is in SAFE below with
// the reason why nothing is lost without it. What it cannot see: options in objects (OPTIONS has the ones worth knowing), and names newer than the list.
//   node tests/old_webview.test.mjs
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
let failed = 0;
const check = (name, ok, detail = '') => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : '  -> ' + detail)); if(!ok) failed++; };
const read = f => readFileSync(path.join(ROOT, f), 'utf8');

const NEW = {};
for(const l of read('tests/fixtures/chrome58.tsv').split('\n')){
  if(!l || l[0] === '#') continue;
  const [kind, v, names] = l.split('\t'), m = NEW[kind] = NEW[kind] || new Map();
  for(const n of names.split(' ')) m.set(n, +v);
}
for(const w of ['space-between', 'space-around']) NEW.value.delete('justify-content:' + w);   // 60 is for blocks: a flex box always had them, a grid has them from 57
const since = (kind, n) => NEW[kind].get(n);

// newer than 58, and why the page is right without it (in SAFE: the name as this test prints it)
const SAFE = {
  'font-display': 'the font shows when it has loaded, as it did before the property',
  '@media prefers-reduced-motion': 'the photo and the day bar stand still',
  'clamp()': 'only in --ckf, which @supports not (width:clamp(…)) gives a plain value',
  'min()': 'only in --ckf and --k: the same @supports',
  'text-wrap': 'the quote breaks its lines the usual way',
  'text-wrap: pretty': 'the same',
  'mask-image': '-webkit-mask-image stands before it (the next check)',
  'scrollbar-width': '::-webkit-scrollbar{display:none} stands beside it (the next check)',
  'scrollbar-width: none': 'the same',
  'backdrop-filter': 'only «none»: there is nothing to take off',
  'backdrop-filter: none': 'the same',
  '.fromEntries()': 'the page brings its own when it is missing (the next check)',
  '.requestFullscreen()': 'the F key of a computer, never on a TV',
  '.exitFullscreen()': 'the same',
  'AbortController': 'asked for first: fetchT ends a late answer without it (old_webview_page.test.mjs)',
};
const seen = new Set();
const report = (file, hits) => {
  const bad = [];
  for(const [n, v] of hits){ if(SAFE[n]) seen.add(n); else bad.push(`${n} (${v})`); }
  return bad;
};

// ---- CSS
const src = read('src/template.html');
const cut = (from, to) => { const a = src.indexOf(from); return src.slice(a, src.indexOf(to, a) + to.length); };
const oldSheet = new Function('innerWidth', 'innerHeight', cut('const oldLen = v => {', '\n};\n') + cut('function oldSheet(', '\n}\n') + 'return oldSheet;')(960, 540);

function cssHits(css, where = ''){
  const hits = new Map(), hit = (n, v) => { if(v) hits.set(n, v); };
  css = css.replace(/\/\*[^]*?\*\//g, ' ').replace(/"[^"]*"|'[^']*'|url\([^"')]*\)/g, '""');
  const decl = (p, v) => {
    v = v.replace(/\s*!important/, '').trim();
    if(!p.startsWith('--') && !/^-(webkit|moz|ms|o)-/.test(p)){
      const at = since('prop', p);
      if(at) hit(p, at);
      else if(!NEW.old.has(p) && !/^(src|grid-(row-|column-)?gap)$/.test(p))   // a descriptor, and the first name of gap (57)
        hit(p, 'not a property the list knows');
      for(const w of v.toLowerCase().match(/(?<![\w-#.])[a-z][a-z-]*(?![\w(-])/g) || []) hit(`${p}: ${w}`, since('value', `${p}:${w}`));
    }
    for(const m of v.matchAll(/(?<![\w-])([a-z][a-z0-9-]*)\(/g)) if(m[1] !== 'var') hit(m[1] + '()', since('type', m[1]) || since('value', `${p}:${m[1]}`));
    for(const m of v.matchAll(/(?<![\w#.-])[\d.]+([a-zA-Z]+)\b/g)) if(!/^(px|em|rem|vh|vw|vmin|vmax|s|ms|deg|fr|ch|ex|turn|e\d*)$/.test(m[1])) hit('unit ' + m[1], 100);
    if(/#(?:[\da-f]{4}|[\da-f]{8})(?![\da-f])/i.test(v)) hit('#rrggbbaa', 62);
    if(/rgba?\(\s*[\d.]+%?\s+[\d.]/.test(v)) hit('rgb(1 2 3)', 65);
    if(/gradient\(/.test(v) && /(?:\)|#[\da-f]+|transparent|white|black|red|blue) -?[\d.]+(?:%|px)? -?[\d.]+(?:%|px)?(?=[,)])/i.test(v)) hit('a gradient colour with two places', 71);
  };
  // rules: whatever stands before a { is a selector or an at-rule
  for(const m of css.matchAll(/([^{};]*)([{;}])/g)){
    const t = m[1].trim();
    if(!t) continue;
    if(m[2] === '{'){
      if(t[0] === '@'){
        const n = /^@(?:-webkit-)?([a-z-]+)/.exec(t)[1];
        hit('@' + n, since('at', n));
        if(n === 'media') for(const f of t.matchAll(/\(\s*([a-z-]+)/g)) hit(`@media ${f[1]}`, since('at', 'media/' + f[1]));
        if(n === 'media' && /[<>]/.test(t)) hit('@media with < or >', 104);
      }else{
        for(const s of t.matchAll(/::?([a-z-]+)/g)) hit(':' + s[1], since('pseudo', s[1]));
        if(/:not\([^()]*,/.test(t)) hit(':not() with a list', 88);
      }
    }else if(/^[a-z-]+\s*:/i.test(t)) decl(t.slice(0, t.indexOf(':')).trim(), t.slice(t.indexOf(':') + 1));
  }
  return hits;
}
const files = ['dist/tv.html', 'dist/tv-en.html', 'dist/sports.js', 'dist/sports-en.js', 'dist/eid.js', 'dist/eid-en.js', 'dist/iftar.js', 'dist/iftar-en.js', 'dist/school.js', 'dist/school-en.js'];
for(const f of files){
  const all = read(f), html = f.endsWith('html');
  const sheets = html ? [...all.matchAll(/<style[^>]*>([^]*?)<\/style>/g)].map(m => m[1]) : [...all.matchAll(/st\.textContent ?= ?`([^]*?)`/g)].map(m => m[1]);
  check(`${f}: its sheets were read (${sheets.length})`, sheets.length > 0 && sheets.join('').length > (f.includes('iftar') ? 1500 : 2000), sheets.join('').length);
  let bad = report(f, new Map(sheets.flatMap(s => [...cssHits(oldSheet(s, true).replace(/\$\{[^}]*\}/g, '0'))])));
  check(`${f}: no CSS newer than Chrome 58 is left after oldSheet(), but the harmless ones`, !bad.length, bad.join(', '));

  const js = html ? [...all.matchAll(/<script\b(?![^>]*json)[^>]*>([^]*?)<\/script>/g)].map(m => m[1]).join('\n') : all;
  // the styles written from the script never pass through oldSheet()
  const inline = [...js.matchAll(/style=\\?"([^"]*?)\\?"/g)].map(m => m[1].replace(/\$\{[^}]*\}/g, '0')).concat([...js.matchAll(/\.style\.([a-z]\w*) *=(?!=)/g)].map(m => m[1].replace(/[A-Z]/g, c => '-' + c.toLowerCase()).replace(/^webkit-/, '-webkit-') + ':0').filter(x => !/^css-text/.test(x)));
  bad = report(f, cssHits('x{' + inline.map(s => s.replace(/;\s*$/, '')).join(';') + ';}'));
  check(`${f}: … nor in the ${inline.length} styles the script writes`, !bad.length, bad.join(', '));

  // ---- the script: what it calls and what it names
  const hits = new Map(), code = js.replace(/`[^`$]*`/g, '``');
  for(const m of code.matchAll(/\.([A-Za-z_]\w*)\s*\(/g)){ const v = since('js', m[1]); if(v) hits.set(`.${m[1]}()`, v); }
  for(const m of code.matchAll(/(?<![\w.$'"&])([A-Z]\w*(?:\.\w+)?|globalThis|queueMicrotask|structuredClone)(?=\s*[(.,;)[])/g)) for(const n of new Set([m[1], m[1].split('.')[0]])){ const v = since('global', n); if(v) hits.set(n, v); }
  const OPTIONS = {hourCycle: 73, dateStyle: 76, timeStyle: 76, notation: 77, signDisplay: 77, unitDisplay: 77, compactDisplay: 77, calendar: 80, dayPeriod: 92, fractionalSecondDigits: 84};
  for(const [o, v] of Object.entries(OPTIONS)) if(new RegExp(`(?<![\\w.])${o}\\s*:`).test(code)) hits.set(o + ':', v);
  if(/catch\s*\{/.test(code)) hits.set('catch without (e)', 66);
  if(/for\s+await/.test(code)) hits.set('for await', 63);
  bad = report(f, hits);
  check(`${f}: no function or object newer than Chrome 58, but the harmless ones`, !bad.length, bad.join(', '));
}
const now = files.map(read), css = now[0];
check('the reasons hold: @supports gives --ckf and --k a plain value, each mask-image has its -webkit- one before it, each scrollbar-width its ::-webkit-scrollbar, the page brings Object.fromEntries and asks before AbortController',
  /@supports not \(width:clamp\(1px,1px,1px\)\)\{html\.ck-small\{--ckf:[\d.]+vw\}#fb\{--k:1\}\}/.test(css) && [...css.matchAll(/(.{0,120})(?<!-)mask-image:/g)].every(m => /-webkit-mask-image:[^;]*;$/.test(m[1]))
  && [...css.matchAll(/([^{}]*)\{[^{}]*scrollbar-width:none/g)].every(m => css.includes(m[1].trim() + '::-webkit-scrollbar{display:none}')) && now.every(s => s.indexOf('Object.fromEntries') === -1 || /if\s*\(!Object\.fromEntries\) ?Object\.fromEntries ?= ?function/.test(s) || !/Object\.fromEntries\(/.test(s))
  && now.slice(0, 2).every(s => (s.match(/new AbortController/g) || []).length === (s.match(/window\.AbortController ?\? ?new AbortController\(\) ?: ?null/g) || []).length), '');
check('every name in SAFE is still used (take it out when it is not)', Object.keys(SAFE).every(n => seen.has(n)), Object.keys(SAFE).filter(n => !seen.has(n)).join(', '));

// the test sees what it should
const sees = (css, n) => cssHits(css).has(n);
check('it sees a newer property, value, function, selector, at-rule, unit and colour', sees('a{aspect-ratio:1}', 'aspect-ratio') && sees('a{inset-inline:0}', 'inset-inline') && sees('a{overflow-wrap:anywhere}', 'overflow-wrap: anywhere')
  && sees('a{width:clamp(1px,2vw,3px)}', 'clamp()') && sees('a:has(b){top:0}', ':has') && sees('@container x{a{top:0}}', '@container') && sees('a{height:3dvh}', 'unit dvh') && sees('a{color:#11223344}', '#rrggbbaa')
  && sees('a{background:linear-gradient(90deg,red 0 50%,blue 50%)}', 'a gradient colour with two places') && sees('a{no-such:1}', 'no-such'), '');
check('… and nothing in plain CSS', !cssHits('@media (max-width:9px){a:not(.b)>c::before{margin:0 auto;color:rgba(1,2,3,.4);background:linear-gradient(90deg,red 0%,blue 50%);transform:translate(1px,2em) scale(1.1)}}').size, [...cssHits('@media (max-width:9px){a:not(.b)>c::before{margin:0 auto;color:rgba(1,2,3,.4);background:linear-gradient(90deg,red 0%,blue 50%);transform:translate(1px,2em) scale(1.1)}}').keys()].join());
const o = oldSheet('a{margin-inline:1px 2px;gap:3px;justify-content:space-evenly;align-items:end;width:9px;width:clamp(10px,1vw,20px);height:2px;height:max(2px,var(--x))}', true);
check('oldSheet(): sides, gaps, words and lengths for an old engine', o === 'a{-webkit-margin-start:1px;-webkit-margin-end:2px;grid-gap:3px;justify-content:space-around;align-items:flex-end;width:9px;width:10px;height:2px;}', o);
console.log(failed ? `${failed} failed` : 'all passed');
process.exit(failed ? 1 : 0);
