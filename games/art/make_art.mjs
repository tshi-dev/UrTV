#!/usr/bin/env node
// Writes assets/art/people.json (the 32 characters, for the TV and the phones) and assets/art/scenes.json (the TV's places) from people.js, things.js and scenes.js.
//   node games/art/make_art.mjs          writes both     --check    only says whether they are up to date
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { PEOPLE } from './people.js';
import { games, places, defs } from './scenes.js';
import { steps } from './svg.mjs';
import { PATTERNS } from './things.js';

const out = fileURLToPath(new URL('../../assets/art/', import.meta.url)), FACES = ['n', 'h', 't', 's', 'w'];
/** the paths and the steps are said once and then named by their number */
class Pool { constructor() { this.d = []; this.at = new Map(); } add(v) { const k = JSON.stringify(v); if (!this.at.has(k)) { this.at.set(k, this.d.length); this.d.push(v); } return this.at.get(k); } }
const pat = Object.fromEntries(Object.entries(PATTERNS).map(([k, p]) => [k, { size: p.size, turn: p.turn, o: steps(p.svg) }]));

/** the skin tones a phone can choose, light to dark (GamePeople.TONES counts them) */
export const TONES = ['#F6D7BC', '#E8B88E', '#D29A6C', '#B47848', '#8A5633', '#5F3A24'];
/** a person's colours that come from the skin, and the same ones in every tone: [own, tone 1, ...]; none for the animals and the computer */
function tones(p) {
  if (!p.s) return null;
  const own = FACES.map(f => steps(p.d(p.s, f).det)), rows = TONES.map(t => FACES.map(f => steps(p.d(t, f).det))), map = new Map();
  own.forEach((list, f) => list.forEach((x, j) => ['f', 's'].forEach(k => {
    if (typeof x[k] !== 'string') return;
    const v = JSON.stringify(rows.map(r => r[f][j][k]));
    if (map.has(x[k]) && map.get(x[k]) !== v) throw new Error('a colour of ' + p.id + ' is both skin and something else: ' + x[k]);
    map.set(x[k], v);
  })));
  const c = [...map].map(([a, b]) => [a, ...JSON.parse(b)]).filter(r => r.some(x => x !== r[0]));
  return [p.s.toUpperCase(), ...TONES].map((_, i) => c.map(r => r[i]));
}
export function people() {
  return { tones: TONES, pat: { shemagh: pat.shemagh, shemaghl: pat.shemaghl, shemaghb: pat.shemaghb, sadu: pat.sadu, stars: pat.stars, sand: pat.sand }, people: PEOPLE.map(p => {
    const pool = new Pool(), e = {}; let sil = null;
    for (const f of FACES) {
      const r = p.d(p.s, f), s = steps(r.sil).map(x => [x.d, x.s ? x.w + 11 : 11]);
      if (sil && JSON.stringify(sil) !== JSON.stringify(s)) throw new Error('the outline changes with the face: ' + p.id);
      sil = s; e[f] = steps(r.det).map(x => pool.add(x));
    }
    const thin = sil.filter(x => x[1] === 11).map(x => x[0]).join('');
    return { id: p.id, n: p.n, en: p.en, b: p.b, sil: [[thin, 11], ...sil.filter(x => x[1] !== 11)], o: pool.d, e, ...(p.s ? { s: p.s.toUpperCase(), k: tones(p) } : {}) };
  }) };
}
export function scenes() {
  const g = Object.fromEntries(Object.entries(games).map(([id, x]) => [id, { c: x.c, g: x.g, people: x.people, faces: x.faces, card: steps(x.card), front: steps(x.front), sign: steps(x.sign), big: steps(x.big) }]));
  return { games: g, back: steps(games.domino.back), places: Object.fromEntries(Object.entries(places).map(([k, v]) => [k, steps(v, defs)])) };
}
export const files = () => ({ 'people.json': JSON.stringify(people()) + '\n', 'scenes.json': JSON.stringify(scenes()) + '\n' });

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const check = process.argv.includes('--check'); let bad = 0;
  mkdirSync(out, { recursive: true });
  for (const [n, s] of Object.entries(files())) {
    let old = ''; try { old = readFileSync(out + n, 'utf8'); } catch { /* the first time */ }
    if (check) { if (old !== s) { bad = 1; console.log('assets/art/' + n + ' is not what games/art/make_art.mjs writes: run it'); } } else { writeFileSync(out + n, s); console.log(n, s.length); }
  }
  process.exitCode = bad;
}
