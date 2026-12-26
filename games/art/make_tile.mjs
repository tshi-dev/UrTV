#!/usr/bin/env node
// The picture of «الألعاب» on the TV's home (its tile among the apps) and on the control centre's first block: three of our own drawn characters
// (people.js) at the table, nobody real. Writes two SVGs; the app carries them as android/launcher/src/main/res/drawable-nodpi/games_wide.webp
// (1264 x 480) and games_square.webp (320 x 320), taken with Chromium at that size and packed with ffmpeg -c:v libwebp -quality 82.
//   node games/art/make_tile.mjs OUT_DIR
import { writeFileSync } from 'node:fs';
import { PEOPLE } from './people.js';
import { PATTERNS, stars } from './things.js';

const PURPLE = ['#37225F', '#523A8A'];
/** a pattern named as @shemagh, or @stars13 (its strength, in hundredths) */
const paint = svg => {
  const used = new Map();
  const body = svg.replace(/fill="@([a-z]+)(\d*)"/g, (_, n, o) => { const id = n + o; used.set(id, n); return `fill="url(#${id})"` + (o ? ` opacity="${o / 100}"` : ''); });
  return `<defs>${[...used].map(([id, n]) => `<pattern id="${id}" width="${PATTERNS[n].size}" height="${PATTERNS[n].size}" patternUnits="userSpaceOnUse"${PATTERNS[n].turn ? ` patternTransform="rotate(${PATTERNS[n].turn})"` : ''}>${PATTERNS[n].svg}</pattern>`).join('')}
<linearGradient id="g" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${PURPLE[0]}"/><stop offset="1" stop-color="${PURPLE[1]}"/></linearGradient></defs>` + body;
};
const person = (id, face, x, y, k) => {
  const p = PEOPLE.find(q => q.id === id), r = p.d(p.s, face);
  return `<g transform="translate(${x} ${y}) scale(${k})"><g fill="#fff" stroke="#fff" stroke-width="9" stroke-linejoin="round">${r.sil}</g>${r.det}</g>`;
};
const page = (w, h, body) => `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}">` + paint(`<rect width="${w}" height="${h}" fill="url(#g)"/>` + stars(0, 0, w, h, 200, .14) + body) + '</svg>';

export const wide = () => page(1264, 480, person('lulwa', 'n', 24, 18, 1.94) + person('turki', 'n', 446, 30, 1.86) + person('jaddah', 't', 846, 14, 1.96) + '<rect y="446" width="1264" height="34" fill="#8A4F22"/><rect y="446" width="1264" height="6" fill="#A9672F"/>');
export const square = () => page(320, 320, person('turki', 'n', 36, 34, 1.24) + '<rect y="296" width="320" height="24" fill="#8A4F22"/>');

const out = process.argv[2];
if (out) { writeFileSync(out + '/games_wide.svg', wide()); writeFileSync(out + '/games_square.svg', square()); }
