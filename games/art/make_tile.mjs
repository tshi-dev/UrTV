#!/usr/bin/env node
// The picture of «الألعاب» on the TV's home (its tile among the apps) and on the control centre's block: three of our own drawn characters
// (people.js) at the table, nobody real, with the coffee pot, the letters and the cup before them, every one of them whole. Writes two SVGs; the
// app carries them as android/launcher/src/main/res/drawable-nodpi/games_wide.webp (732 x 543) and games_square.webp (320 x 320), taken with
// Chromium at that size and packed with ffmpeg -c:v libwebp -quality 82. The app itself draws them quieter and fades them into its plum ground.
// The home's low tile shows the part from y 46 to the table's foot (GamesArt.java): the people stay inside it.
//   node games/art/make_tile.mjs OUT_DIR
import { writeFileSync } from 'node:fs';
import { PEOPLE } from './people.js';
import { PATTERNS, cup, dallah, stars } from './things.js';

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

const letter = (l, x, y, c, turn) => `<g transform="rotate(${turn} ${x + 25} ${y + 31})"><rect x="${x}" y="${y + 4}" width="50" height="62" rx="11" fill="#0004"/><rect x="${x}" y="${y}" width="50" height="62" rx="11" fill="${c}"/><text x="${x + 25}" y="${y + 43}" font-size="38" font-family="Thmanyah, sans-serif" text-anchor="middle" fill="#16140F">${l}</text></g>`;
export const wide = () => page(732, 543, person('lulwa', 'n', 8, 58, 1.24) + person('turki', 'n', 253, 64, 1.21) + person('jaddah', 't', 484, 54, 1.24)
  + '<rect y="338" width="732" height="32" fill="#8A4F22"/><rect y="338" width="732" height="6" fill="#A9672F"/>'
  + dallah(66, 388, 104) + ['ح', 'ن', 'ج', 'ب', 'ا'].map((l, i) => letter(l, 440 - i * 47, 408 + i % 2 * 24, ['#FFD15C', '#7BD88F', '#F2705A', '#5AA9F0', '#FBF8F1'][i], [6, -5, 4, -6, 5][i])).join('') + cup(576, 392, 82));
export const square = () => page(320, 320, person('turki', 'n', 36, 34, 1.24) + '<rect y="296" width="320" height="24" fill="#8A4F22"/>');

const out = process.argv[2];
if (out) { writeFileSync(out + '/games_wide.svg', wide()); writeFileSync(out + '/games_square.svg', square()); }
