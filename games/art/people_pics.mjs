#!/usr/bin/env node
// The people's pictures for the app, all in one command: a picture on white goes in, a clean cut-out with its skin mask comes out (docs/GAMES-LOOK.md).
//   node games/art/people_pics.mjs <folder> [id ...]     <folder>/set/ID.png the calm one, <folder>/moods/ID-MOOD.png (win or happy, think, sad, wink) the others; a missing mood shows the calm one
//   <folder>/standin/ID[-MOOD].png is taken only where set/ has nothing; it never goes out (people_pics.json says which they are, tests/game_people_test.py --ready stops on one)
//   <folder>/hands.json  {"ID-MOOD": [[x, y], ...]}  a point on each hand, 0 to 1;  <folder>/fix.json {"ID": {"eyes": [x, y], "hole": [[x, y], ...], "skin": false, "cloth": [[x, y], ...], "small": {"away": [[x, y], ...], "cloth": "#", "line": [[x, y], ...], "ink": "#"} taken out of the small round picture only, "face": [[x, y], ...] a line around the face, "curls": [l, t, r, b, foot] hair with the ground between its curls: the face's box and where the clothes begin, "lips": 1 lips far redder than a very fair face, "seen": 1}}
// Writes assets/art/people/: ID.webp (576, the whole half figure), ID-h.webp (moods h t s w), ID.m.webp (where its skin is, 256, grey), small/ID.webp and small/ID.m.webp (the head for small places),
// then games/art/people_pics.json (what make_art.mjs puts into people.json) and <folder>/check/ID.png to look at. Every WARN wants an eye: look, then repair the picture or say it in fix.json.
import { existsSync, mkdirSync, readFileSync, readdirSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { chromium } from 'playwright';
import { CUTS, PEOPLE, TONES } from './people.js';

const [dir, ...only] = process.argv.slice(2); if (!dir) { console.log('node games/art/people_pics.mjs <folder with set/ and moods/> [id ...]'); process.exit(2); }
const out = fileURLToPath(new URL('../../assets/art/people/', import.meta.url)), list = fileURLToPath(new URL('./people_pics.json', import.meta.url));
const json = f => existsSync(f) ? JSON.parse(readFileSync(f, 'utf8')) : {}, hands = json(join(dir, 'hands.json')), fix = json(join(dir, 'fix.json')), pics = json(list);
const MOODS = { n: [], h: ['win', 'happy'], t: ['think', 'thinking'], s: ['sad', 'lose'], w: ['wink', 'laugh'] };   // the first name that is there
const source = (id, mood) => { const real = existsSync(join(dir, `set/${id}.png`)), yes = existsSync(join(dir, 'moods/yes.txt')) ? readFileSync(join(dir, 'moods/yes.txt'), 'utf8').split(/\s+/) : null, names = mood === 'n' ? [`${real ? 'set' : 'standin'}/${id}`] : MOODS[mood].map(m => `${real ? 'moods' : 'standin'}/${id}-${m}`); return names.filter(f => mood === 'n' || !real || !yes || yes.includes(f.slice(6))).map(f => f + '.png').find(f => existsSync(join(dir, f))); };   // moods/yes.txt: the moods that may go out; a face that is not in it stays calm

const browser = await chromium.launch({ args: ['--no-sandbox'] }), page = await browser.newPage();
await page.addScriptTag({ path: fileURLToPath(new URL('./people_cut.js', import.meta.url)) });
for (const d of [out, join(out, 'small'), join(dir, 'check')]) mkdirSync(d, { recursive: true });
let warned = 0, total = 0;
for (const p of PEOPLE) {
  if (only.length && !only.includes(p.id)) continue;
  for (const f of readdirSync(out)) if (f.split(/[-.]/)[0] === p.id) rmSync(join(out, f));
  delete pics[p.id]; const done = [], sheet = []; let calm = null;
  for (const mood of Object.keys(MOODS)) {
    const from = source(p.id, mood); if (!from) { if (mood === 'n') { console.log('MISSING', p.id); break; } continue; }
    const raw = readFileSync(join(dir, from)), key = from.replace(/.*\/|\.png$/g, ''), f = fix[key] || {};
    const r = await page.evaluate(a => cutPerson(a), { src: `data:image/${raw[0] === 0xFF ? 'jpeg' : 'png'};base64,${raw.toString('base64')}`, hands: hands[key] || [], fix: f, skin: !!p.s, tones: TONES, cuts: CUTS, back: p.b, small: mood === 'n', calm: mood === 'n' ? null : calm, stand: from.startsWith('standin/') });
    const put = (n, b) => { writeFileSync(join(out, n), Buffer.from(b, 'base64')); total += statSync(join(out, n)).size; }, name = p.id + (mood === 'n' ? '' : '-' + mood);
    put(name + '.webp', r.pic); if (r.mask) put(name + '.m.webp', r.mask);
    if (mood === 'n') { put(`small/${p.id}.webp`, r.small); if (r.smallMask) put(`small/${p.id}.m.webp`, r.smallMask); pics[p.id] = { m: '', ...(r.base ? { s: r.base } : {}), ...(from.startsWith('standin/') ? { standin: 1 } : {}), from: {} }; }
    else if (r.base && pics[p.id].s) { if (r.base !== pics[p.id].s) (pics[p.id].t ||= {})[mood] = r.base; }
    if (r.wide) pics[p.id].u = (pics[p.id].u || '') + mood;
    if (mood === 'n') calm = r.other; pics[p.id].m += mood; pics[p.id].from[mood] = createHash('sha256').update(raw).digest('hex').slice(0, 12); done.push(mood); sheet.push(r.sheet);
    for (const w of r.warn) if (!f.seen) { warned++; console.log('WARN', key + ':', w); }
  }
  if (sheet.length) writeFileSync(join(dir, 'check', p.id + '.png'), Buffer.from(await page.evaluate(s => sheetOf(s), sheet), 'base64'));
  if (done.length) console.log(p.id, done.join(''), pics[p.id].s || '-', pics[p.id].standin ? 'STAND-IN' : '');
}
await browser.close();
writeFileSync(list, JSON.stringify(Object.fromEntries(PEOPLE.filter(p => pics[p.id]).map(p => [p.id, pics[p.id]])), null, 1) + '\n');
console.log(`${Math.round(total / 1024)} KB written, ${warned} to look at, ${PEOPLE.filter(p => !pics[p.id]).length} without a picture. Now: node games/art/make_art.mjs`);
