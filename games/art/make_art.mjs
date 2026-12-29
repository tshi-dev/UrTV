#!/usr/bin/env node
// Writes assets/art/people.json (the list of the 52 characters and their pictures, for the TV and the phones) and assets/art/scenes.json (the TV's places) from people.js, people_pics.json,
// things.js and scenes.js. The pictures themselves come from people_pics.mjs, which runs before it.
//   node games/art/make_art.mjs          writes both     --check    only says whether they are up to date
import { createHash } from 'node:crypto';
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { CUTS, PEOPLE, TONES } from './people.js';
import { games, places, defs } from './scenes.js';
import { steps } from './svg.mjs';
import { PATTERNS } from './things.js';

const out = fileURLToPath(new URL('../../assets/art/', import.meta.url));
const pat = Object.fromEntries(Object.entries(PATTERNS).map(([k, p]) => [k, { size: p.size, turn: p.turn, o: steps(p.svg) }]));

/** what the TV and the phones know of the people: their names, which faces have a picture (m), the skin's own colour in the calm one (s) and in the others where it differs (t), the
    faces with a hand up beside the head (u: a small place then shows head and chest), the tones, the cuts, and v, which changes with every new picture (a phone keeps the ones it has) */
export function people() {
  const pics = JSON.parse(readFileSync(new URL('./people_pics.json', import.meta.url), 'utf8')), v = createHash('sha256').update(JSON.stringify(pics)).digest('hex').slice(0, 8);
  return { v, tones: TONES, cuts: CUTS, pat: { sadu: pat.sadu, stars: pat.stars, sand: pat.sand }, people: PEOPLE.map(p => {
    const x = pics[p.id]; if (!x) throw new Error('no picture of ' + p.id + ': games/art/people_pics.mjs');
    return { id: p.id, n: p.n, en: p.en, b: p.b, ...(p.g ? { g: p.g } : {}), m: x.m, ...(x.u ? { u: x.u } : {}), ...(x.s ? { s: x.s } : {}), ...(x.t ? { t: x.t } : {}) };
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
