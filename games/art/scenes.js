/* The places of the games on the TV (docs/GAMES-LOOK.md): the tent, the domino room, the majlis, and for every game a card and a big scene. Our own drawing.
   A game: c its colour, prop(what stands on the table, in a box of 240 x 190), people [who, x, y, width, expression] in the big scene. No people in quran-verse. */
import { at, cup, dallah, dates, lamp, sadu, stars, tile } from './things.js';
const t = (s, x, y, z, f = '#fff') => `<text x="${x}" y="${y}" font-size="${z}" fill="${f}">${s}</text>`;
const rot = (svg, a, x, y) => `<g transform="rotate(${a} ${x} ${y})">${svg}</g>`;
const block = (s, x, y, c, a, w = 60, h = 76, z = 46, f = '#16140F') => rot(`<rect x="${x}" y="${y + 5}" width="${w}" height="${h}" rx="14" fill="#0003"/><rect x="${x}" y="${y}" width="${w}" height="${h}" rx="14" fill="${c}"/>` + t(s, x + w / 2, y + h / 2 + z * .33, z, f), a, x + w / 2, y + h / 2);
const hex = (l, x, y, c, f) => `<path d="M${x} ${y - 42} ${x + 36} ${y - 21}V${y + 21}L${x} ${y + 42} ${x - 36} ${y + 21}V${y - 21}Z" fill="${c}"/>` + (l ? t(l, x, y + 14, 42, f) : '');
const bubble = (x, y, w, h, c, left) => `<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="22" fill="${c}"/><path d="M${left ? x + 26 : x + w - 26} ${y + h - 6}V${y + h + 26}L${left ? x + 62 : x + w - 62} ${y + h - 6}Z" fill="${c}"/>`;
const smile = (x, y, r, m) => at(`<circle cx="50" cy="50" r="48" fill="#FFD15C"/><path d="M84 18C100 44 92 88 50 98C96 100 112 48 84 18Z" fill="#E0A23A"/>` + m, x - r, y - r, r / 50);
const node = (x, y, c) => `<rect x="${x}" y="${y + 4}" width="58" height="44" rx="12" fill="#0003"/><rect x="${x}" y="${y}" width="58" height="44" rx="12" fill="${c}"/>`;
const house = (x, y, w, h, c) => `<path d="M${x} ${y + h}V${y}H${x + 12}V${y - 10}H${x + 26}V${y}H${x + w - 26}V${y - 10}H${x + w - 12}V${y}H${x + w}V${y + h}Z" fill="${c}"/><path d="M${x + w / 2 - 9} ${y + h}V${y + h - 26}Q${x + w / 2} ${y + h - 38} ${x + w / 2 + 9} ${y + h - 26}V${y + h}Z" fill="#FFD98A"/><rect x="${x + 14}" y="${y + 16}" width="12" height="16" fill="#FFD98A"/>`;
const PROPS = {
  quiz: '<path d="M144 2 56 112H112L90 188 194 74H130Z" fill="#FFD15C" stroke="#17140f" stroke-width="7" stroke-linejoin="round"/>',
  khanat: ['ح', 'ن', 'ج', 'ب', 'ا'].map((l, i) => block(l, 180 - i * 44, 50 + i % 2 * 24, ['#FFD15C', '#7BD88F', '#F2705A', '#5AA9F0', '#FBF8F1'][i], [8, -6, 5, -8, 6][i], 54, 74)).join(''),
  'missing-word': '<rect x="14" y="26" width="212" height="142" rx="20" fill="#0003"/><rect x="14" y="20" width="212" height="142" rx="20" fill="#FBF8F1"/><path d="M118 56H204M36 56H92M172 92H204M60 128H204" stroke="#16140F" stroke-width="11" stroke-linecap="round" fill="none"/><rect x="36" y="72" width="118" height="40" rx="12" fill="#F2A93B" stroke="#16140F" stroke-width="4" stroke-dasharray="9 7"/>' + t('؟', 95, 106, 38, '#16140F'),
  'odd-one': '<path d="M72 190V92C72 26 168 26 168 92V190Z" fill="#17140f"/>' + t('؟', 120, 138, 92),
  charades: '<path d="M48 40Q118 62 188 40Q196 172 118 184Q40 172 48 40Z" fill="#FBF8F1"/><path d="M118 52V184Q196 172 188 40Q152 52 118 52Z" fill="#E9E1CF"/><path d="M70 90Q86 74 102 90M134 90Q150 74 166 90" stroke="#16140F" stroke-width="9" stroke-linecap="round" fill="none"/><path d="M80 118H156Q150 158 118 158T80 118Z" fill="#C8372D"/><path d="M48 46Q18 60 12 96M188 46Q218 60 224 96" stroke="#FFD15C" stroke-width="7" stroke-linecap="round" fill="none"/>',
  'letter-hive': [['ك', 84, 56, '#FBF8F1', '#16140F'], ['م', 160, 56, '#1F7A5C'], ['ن', 46, 122, '#C8372D'], ['ر', 122, 122, '#FBF8F1', '#16140F'], ['س', 198, 122, '#1F7A5C']].map(h => hex(...h)).join(''),
  word5: [['ق', 'م', 'ر'], ['ش', 'ج', 'ر'], ['س', 'ف', 'ر']].map((r, y) => r.map((l, x) => `<rect x="${166 - x * 64}" y="${y * 62 + 4}" width="56" height="54" rx="11" fill="${['#1F9A64', '#F2A93B', '#4a4a52'][(x * 2 + y * y + (y > 1 ? 0 : 2)) % 3]}"/>` + t(l, 194 - x * 64, y * 62 + 44, 36)).join('')).join(''),
  domino: tile(6, 5, 60, 22, 66, 0, -12) + tile(2, 2, 136, 40, 60, 0, 14),
  forehead: rot('<rect x="34" y="42" width="172" height="104" rx="20" fill="#17140f"/><rect x="46" y="54" width="148" height="80" rx="10" fill="#7BE0FF"/>' + t('مين أنا؟', 120, 108, 40, '#16140F'), -7, 120, 94) + '<path d="M22 24 6 10M218 24 234 10M120 26V4" stroke="#FFD15C" stroke-width="8" stroke-linecap="round"/>',
  author: '<path d="M120 48Q74 20 20 34V158Q74 144 120 172Q166 144 220 158V34Q166 20 120 48Z" fill="#FBF8F1"/><path d="M120 48V172" stroke="#C9BFA8" stroke-width="5"/><path d="M44 66Q72 60 98 72M44 94Q72 88 98 100M44 122Q72 116 98 128M142 72Q168 60 196 66M142 100Q160 92 178 92" stroke="#8a8178" stroke-width="6" stroke-linecap="round" fill="none"/><path d="M228 6Q176 36 158 122L150 142 166 126Q222 92 228 6Z" fill="#F2705A"/><path d="M228 6Q186 60 150 142" stroke="#8E2A22" stroke-width="4" fill="none"/>',
  closest: '<circle cx="114" cy="100" r="86" fill="#FBF8F1"/><circle cx="114" cy="100" r="66" fill="#C8372D"/><circle cx="114" cy="100" r="46" fill="#FBF8F1"/><circle cx="114" cy="100" r="25" fill="#C8372D"/><path d="M118 96 206 18" stroke="#17140f" stroke-width="9" stroke-linecap="round"/><path d="M196 4 200 24 222 26 238 8 216 6 214-12Z" fill="#FFD15C"/>',
  liar: bubble(4, 14, 124, 84, '#7BD88F', 1) + '<path d="M44 56 62 74 92 38" stroke="#16140F" stroke-width="12" fill="none" stroke-linecap="round" stroke-linejoin="round"/>' + bubble(112, 76, 124, 84, '#F2705A') + '<path d="M156 100 192 136M192 100 156 136" stroke="#16140F" stroke-width="12" stroke-linecap="round"/>',
  emoji: smile(72, 72, 62, '<path d="M24 44Q32 30 42 44M58 44Q68 30 76 44" stroke="#16140F" stroke-width="6" fill="none" stroke-linecap="round"/><path d="M24 58H76Q72 84 50 84T24 58Z" fill="#7d2b20"/>') + smile(176, 118, 56, '<path d="M50 48C44 34 22 38 28 54L36 62 50 48ZM80 48C74 34 56 38 60 54L68 62 80 48Z" fill="#C8372D"/><path d="M32 70Q50 84 68 70" stroke="#16140F" stroke-width="6" fill="none" stroke-linecap="round"/>'),
  link: '<path d="M46 40H196M46 40 120 148M196 40 120 148" stroke="#FBF8F1" stroke-width="8"/>' + node(16, 18, '#FFD15C') + node(166, 18, '#7BD88F') + node(91, 126, '#F2705A') + '<path d="M34 40H56M184 40H206M109 148H131" stroke="#16140F" stroke-width="7" stroke-linecap="round"/>',
  night: '<path d="M176 8A44 44 0 1 0 214 72 36 36 0 0 1 176 8Z" fill="#FFE9B8"/>' + house(8, 104, 78, 82, '#6B3A3E') + house(150, 112, 80, 74, '#6B3A3E') + house(72, 78, 92, 108, '#8F5236'),
  draw: '<path d="M74 132 48 188M166 132 192 188M120 140V182" stroke="#8A4E22" stroke-width="10" stroke-linecap="round"/><rect x="34" y="4" width="172" height="134" rx="10" fill="#8A4E22"/><rect x="44" y="14" width="152" height="114" rx="5" fill="#FBF8F1"/><path d="M44 104Q84 70 120 96T196 84V123Q196 128 191 128H49Q44 128 44 123Z" fill="#1F7A5C"/><circle cx="164" cy="44" r="16" fill="#F2A93B"/><path d="M66 66Q78 30 96 56T128 46" stroke="#C8372D" stroke-width="7" fill="none" stroke-linecap="round"/>',
  'quran-verse': '<path d="M56 190 146 96 162 110 82 190ZM184 190 94 96 78 110 158 190Z" fill="#7A431A"/><path d="M56 190 146 96 151 100 64 190Z" fill="#A8672F"/><path d="M120 36Q76 8 18 26V112Q76 98 120 126Q164 98 222 112V26Q164 8 120 36Z" fill="#0E5A45"/><path d="M120 34Q78 10 28 24V102Q78 90 120 116Q162 90 212 102V24Q162 10 120 34Z" fill="#FBF8F1"/><path d="M120 34V116" stroke="#C9BFA8" stroke-width="4"/><path d="M42 40Q76 32 106 48V94Q76 80 42 88ZM198 40Q164 32 134 48V94Q164 80 198 88Z" fill="none" stroke="#C98A1E" stroke-width="4"/>',
  maths: block('+', 14, 8, '#FFD15C', -7, 92, 80, 70) + block('×', 128, 2, '#7BD88F', 6, 92, 80, 70) + block('÷', 22, 100, '#5AA9F0', 5, 92, 80, 70) + block('−', 132, 98, '#F2705A', -5, 92, 80, 70),
  logic: '<path d="M120 6C76 6 50 38 50 76C50 108 78 118 84 146H156C162 118 190 108 190 76C190 38 164 6 120 6Z" fill="#FFD15C"/><path d="M100 146 92 88 108 98 120 84 132 98 148 88 140 146" stroke="#A66D12" stroke-width="6" fill="none" stroke-linejoin="round"/><path d="M88 146H152V162H88Z" fill="#C9D1DB"/><path d="M94 166H146L136 184H104Z" fill="#7d848f"/><path d="M20 76H34M206 76H220M44 14 54 24M196 14 186 24" stroke="#FFD15C" stroke-width="8" stroke-linecap="round"/><path d="M72 66Q76 36 104 28" stroke="#fff" stroke-width="7" stroke-linecap="round" fill="none"/>',
  packs: '<rect x="20" y="86" width="100" height="98" rx="10" fill="#E0A23A"/><path d="M20 104H120" stroke="#A66D12" stroke-width="6"/><path d="M62 86H78V184H62Z" fill="#C8372D"/><rect x="128" y="100" width="92" height="84" rx="10" fill="#5AA9F0"/><path d="M168 100H182V184H168Z" fill="#FBF8F1"/><rect x="66" y="10" width="104" height="72" rx="10" fill="#7BD88F"/><path d="M110 10H126V82H110Z" fill="#FBF8F1"/><path d="M118 10Q92-18 86 0T118 10Q144-18 150 0T118 10Z" fill="#FBF8F1"/>',
  other: '<path d="M62 56H178C218 56 236 96 230 146C226 180 196 176 180 142H60C44 176 14 180 10 146C4 96 22 56 62 56Z" fill="#FBF8F1"/><path d="M70 78V122M48 100H92" stroke="#16140F" stroke-width="13" stroke-linecap="round"/><circle cx="160" cy="86" r="10" fill="#C8372D"/><circle cx="186" cy="100" r="10" fill="#1F7A5C"/><circle cx="160" cy="116" r="10" fill="#5AA9F0"/><circle cx="136" cy="100" r="10" fill="#F2A93B"/>',
};
/* who sits in the big scene: three of the people, and never the same three twice in a row */
const P = (a, b, c, e = 'n') => [[a, 150, 72, 210, 'n'], [b, 350, 86, 200, 'n'], [c, 540, 70, 212, e]];
const GAMES = {
  quiz: ['#2F6DB0', '#17396A', '#2A5C96', P('majed', 'reem', 'saad', 'h')], khanat: ['#6A4AA8', '#34205E', '#5A3E92', P('lulwa', 'turki', 'jaddah', 't')],
  'missing-word': ['#1C8077', '#0E4540', '#1C7068', P('jaddah', 'khalid', 'noura', 't')], 'odd-one': ['#B8432E', '#5E1B16', '#9A3524', P('noura', 'lama', 'majed', 't')],
  charades: ['#A8342A', '#4E1410', '#8E2A22', P('aboudi', 'joud', 'turki', 'h')], 'letter-hive': ['#C27F1D', '#5C3A0A', '#A3691A', P('sultan', 'shouq', 'fahd', 't')],
  word5: ['#1F7A5C', '#0C3E2E', '#1B6B50', P('reem', 'jad', 'lulwa', 't')], domino: ['#14735A', '#5A2A1E', '#8A4A2A', P('fahd', 'noura', 'saad', 'h')],
  forehead: ['#C94F78', '#5E1E36', '#A83E62', P('joud', 'aboudi', 'lama', 'h')], author: ['#7A431A', '#3A1E0A', '#6A3A18', P('haya', 'sultan', 'jad', 't')],
  closest: ['#26304D', '#141A30', '#33406A', P('khalid', 'saqr', 'shouq', 'w')], liar: ['#1C8077', '#113A4A', '#1C6A77', P('turki', 'noura', 'qattu', 'w')],
  emoji: ['#C27F1D', '#6A2E0E', '#B8622A', P('lama', 'majed', 'joud', 'h')], link: ['#4B3A7A', '#221A40', '#4B3A7A', P('shouq', 'fahd', 'reem', 't')],
  night: ['#26304D', '#101A3A', '#3A3560', P('jad', 'haya', 'khalid', 't')], draw: ['#2F6DB0', '#173A5E', '#3A7AAE', P('joud', 'saad', 'jamal', 'h')],
  'quran-verse': ['#0E5A45', '#08382B', '#14705A', []], maths: ['#B8432E', '#5A1E12', '#A84A2A', P('aboudi', 'lulwa', 'computer', 'h')],
  logic: ['#6A4AA8', '#2A1C50', '#5A48A0', P('saqr', 'sultan', 'noura', 't')], packs: ['#1F7A5C', '#0C3E2E', '#1F6A5C', P('majed', 'jamal', 'lama', 'h')],
  other: ['#26304D', '#141A30', '#33406A', P('qattu', 'turki', 'computer', 'h')],
};
const rays = '<g fill="#ffffff1f"><path d="M160 130-40-60H60ZM160 130 120-60H200ZM160 130 260-60H380ZM160 130 380 40V130ZM160 130 380 220 340 340ZM160 130 200 340H110ZM160 130 20 340-60 280ZM160 130-40 180V80Z"/></g>';
const ghosts = [[30, 70], [270, 70], [310, 139], [110, 1], [190, 1], [110, 208], [190, 208], [350, 70], [30, 208], [270, 208]].map(([x, y]) => hex('', x, y, '#ffffff24')).join('');
/** the simple look's one flat sign of a game, white and ink, in a box of 200 x 150 (a domino keeps its tile) */
const R = (x, y, w, h, f, r = 8) => `<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${r}" fill="${f}"/>`, W = '#FFFFFF', K = '#16140F', ln = (d, c = W, w = 14) => `<path d="${d}" fill="none" stroke="${c}" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round"/>`;
const SIGNS = {
  quiz: '<path d="M114 0 46 86H94L82 150 154 58H104Z" fill="#FFFFFF"/>',
  khanat: [0, 1, 2, 3, 4].map(i => R(-31 + i * 54, 48, 48, 56, i === 2 ? '#FFD15C' : W, 10)).join(''),
  'missing-word': R(10, 20, 180, 22, W, 11) + R(10, 64, 60, 22, W, 11) + R(82, 56, 108, 38, K, 12) + R(10, 108, 130, 22, W, 11),
  'odd-one': [0, 1, 2, 3, 4, 5].map(i => R(i % 3 * 70, 10 + (i > 2 ? 70 : 0), 60, 60, i === 4 ? K : W, 14)).join(''),
  charades: '<path d="M34 12Q100 32 166 12Q174 132 100 146Q26 132 34 12Z" fill="#FFFFFF"/>' + ln('M58 58Q72 44 86 58M114 58Q128 44 142 58', K, 9) + '<path d="M66 86H134Q128 122 100 122T66 86Z" fill="#16140F"/>',
  'letter-hive': [[55, 42, W], [145, 42, W], [100, 118, K]].map(([x, y, c]) => hex('', x, y, c)).join(''),
  word5: [0, 1, 2, 3, 4, 5, 6, 7, 8].map(i => R(22 + i % 3 * 54, (i / 3 | 0) * 52, 46, 44, i === 4 ? K : i === 2 || i === 6 ? '#FFD15C' : W, 9)).join(''),
  domino: tile(5, 3, 62, -4, 76, 0),
  forehead: R(20, 24, 160, 98, W, 18) + ln('M100 104V104', K, 14) + ln('M80 56Q82 40 100 40T120 58Q120 70 100 82', K, 12),
  author: '<path d="M170 0Q112 22 78 100L60 146 78 134Q160 104 170 0Z" fill="#FFFFFF"/>' + ln('M22 146H60', W, 10) + ln('M150 28Q110 60 80 118', K, 7),
  closest: '<circle cx="100" cy="75" r="74" fill="#FFFFFF"/><circle cx="100" cy="75" r="50" fill="#16140F"/><circle cx="100" cy="75" r="26" fill="#FFFFFF"/>',
  liar: bubble(0, 6, 96, 78, W, 1) + bubble(104, 46, 96, 78, K) + ln('M28 46 42 60 68 30', K, 11) + ln('M134 66 170 102M170 66 134 102', W, 11),
  emoji: '<circle cx="100" cy="75" r="74" fill="#FFFFFF"/>' + ln('M64 62Q74 48 84 62M116 62Q126 48 136 62', K, 10) + '<path d="M62 86H138Q132 124 100 124T62 86Z" fill="#16140F"/>',
  link: ln('M44 32H156L100 118Z', W, 9) + R(14, 8, 60, 48, W, 13) + R(126, 8, 60, 48, W, 13) + R(70, 94, 60, 48, K, 13),
  night: '<path d="M118 10A66 66 0 1 0 162 96A55 55 0 0 1 118 10Z" fill="#FFFFFF"/>',
  draw: R(24, 8, 152, 112, W, 12) + ln('M48 86Q70 34 94 70T152 44', K, 11) + ln('M64 128 54 148M136 128 146 148', W, 10),
  'quran-verse': '<path d="M100 26Q58 4 8 18V116Q58 102 100 128Q142 102 192 116V18Q142 4 100 26Z" fill="#FFFFFF"/>' + ln('M100 30V122', K, 6),
  maths: ln('M22 38H78M50 10V66M126 14 174 62M174 14 126 62M22 112H78') + '<circle cx="50" cy="86" r="8" fill="#FFFFFF"/><circle cx="50" cy="138" r="8" fill="#FFFFFF"/>' + ln('M124 112H176', K),
  logic: '<path d="M100 0C62 0 40 26 40 58C40 84 62 92 68 112H132C138 92 160 84 160 58C160 26 138 0 100 0Z" fill="#FFFFFF"/>' + R(72, 118, 56, 14, K, 7) + R(80, 136, 40, 12, K, 6),
  packs: R(20, 66, 76, 80, W, 10) + R(104, 66, 76, 80, W, 10) + R(62, 6, 76, 54, K, 10),
  other: '<path d="M52 26H148C186 26 200 62 196 106C192 138 164 134 150 104H50C36 134 8 138 4 106C0 62 14 26 52 26Z" fill="#FFFFFF"/>' + ln('M56 50V86M38 68H74', K, 11) + '<circle cx="132" cy="58" r="9" fill="#16140F"/><circle cx="154" cy="78" r="9" fill="#16140F"/>',
};
/** a card's ground, in a box of 352 x 314 */
const ground = { quiz: rays, 'letter-hive': ghosts, 'odd-one': stars(0, 0, 352, 314, 120, .1) + sadu(0, 0, 352, 36), charades: '<path d="M0 0H352V26Q330 60 308 26Q286 60 264 26Q242 60 220 26Q198 60 176 26Q154 60 132 26Q110 60 88 26Q66 60 44 26Q22 60 0 26Z" fill="#6E1812"/><path d="M0 0H46Q50 180 0 314ZM352 0H306Q302 180 352 314Z" fill="#7E2018"/>', night: '<g fill="#fff"><circle cx="40" cy="40" r="3"/><circle cx="96" cy="22" r="2"/><circle cx="292" cy="50" r="3"/><circle cx="318" cy="124" r="2"/><circle cx="24" cy="124" r="2"/></g>' };
export const games = Object.fromEntries(Object.entries(GAMES).map(([id, [c, top, low, people]]) => [id, {
  c, g: [top, low], people, sign: SIGNS[id],
  big: id === 'domino' ? tile(6, 4, 54, 90, 120, 1) + tile(4, 4, 300, 30, 120, 0) + tile(4, 1, 426, 90, 120, 1) : at(SIGNS[id], 160, -4, 1.9),
  card: (ground[id] || stars(0, 0, 352, 314, 110, .13)) + (id === 'domino' ? dallah(26, 64, 92) + tile(6, 5, 158, 40, 70, 0, 12) + tile(2, 2, 244, 74, 62, 0, 24) : id === 'odd-one' ? at(PROPS[id], 162, 52, .78) : at(PROPS[id], 66, 30, .92)),
  faces: id === 'odd-one' ? [['noura', 108, 66, 100, 'n'], ['lama', 24, 84, 96, 'n']] : [],
  back: stars(0, 0, 1728, 440, 150, .06) + sadu(0, 0, 1728, 58) + lamp(60, 70, 64),
  front: `<rect x="-40" y="286" width="940" height="220" rx="60" fill="#8A4E22"/><rect x="-40" y="312" width="940" height="220" rx="50" fill="${id === 'domino' ? '#14735A' : c}"/>` + `<rect x="-40" y="312" width="940" height="220" rx="50" fill="#00000024"/>` + stars(0, 330, 900, 110, 120, .08)
    + (id === 'domino' ? tile(6, 4, 250, 340, 56, 1) + tile(4, 4, 367, 312, 56, 0) + tile(4, 1, 428, 340, 56, 1) : id === 'quran-verse' ? at(PROPS[id], 250, 84, 1.6) : at(PROPS[id], 330, 292, .74))
    + (id === 'quran-verse' ? '' : dallah(84, 262, 100) + cup(620, 316, 60)),
}]));

const lights = (w, y, s, L) => { const st = w / 4; let o = '', p = `M${L} ${y}`; for (let i = 0; i < 4; i++) { p += `Q${L + st * i + st / 2} ${y + s} ${L + st * (i + 1)} ${y}`; for (let k = 1; k < 6; k++) { const u = k / 6, X = L + st * (i + u), Y = y + 2 * u * (1 - u) * s; o += `<circle cx="${X}" cy="${Y + 12}" r="17" fill="#FFD98A22"/><circle cx="${X}" cy="${Y + 12}" r="11" fill="${['#FFD15C', '#F2705A', '#7BD88F', '#FBF8F1'][(i + k) % 4]}"/>`; } } return `<path d="${p}" fill="none" stroke="#17140f" stroke-width="4"/>${o}`; };
const table = (y, h) => `<rect x="-60" y="${y - 14}" width="2040" height="${h}" rx="96" fill="#00000030"/><rect x="-60" y="${y}" width="2040" height="${h}" rx="90" fill="url(#wood)"/><rect x="0" y="${y + 92}" width="1920" height="${h}" rx="64" fill="#0A3B2D"/><rect x="0" y="${y + 102}" width="1920" height="${h}" rx="64" fill="url(#felt)"/>` + stars(0, y + 110, 1920, 1080 - y - 110, 190, .06);
const arch = x => `<g transform="translate(${x} 150)"><path d="M0 380V130Q0 0 130 0T260 130V380Z" fill="#FBE3B8"/><path d="M18 380V134Q18 18 130 18T242 134V380Z" fill="#1B2A55"/><path d="M130 60A46 46 0 1 0 172 126 38 38 0 0 1 130 60Z" fill="#FFE9B8"/><path d="M18 330Q80 280 140 322T242 310V380H18Z" fill="#6B3A3E"/><path d="M130 18V380M18 200H242" stroke="#FBE3B8" stroke-width="10"/></g>`;
const defs = '<linearGradient id="sky" x1="0" y1="0" x2="0" y2="1080"><stop offset="0" stop-color="#101A3A"/><stop offset=".45" stop-color="#2B2E5E"/><stop offset=".78" stop-color="#8A4A5E"/></linearGradient><linearGradient id="wall" x1="0" y1="0" x2="0" y2="486"><stop offset="0" stop-color="#5A2A1E"/><stop offset="1" stop-color="#8A4A2A"/></linearGradient><linearGradient id="room" x1="0" y1="0" x2="0" y2="1080"><stop offset="0" stop-color="#B8432E"/><stop offset="1" stop-color="#8E2A22"/></linearGradient><linearGradient id="wood" x1="0" y1="410" x2="0" y2="1080"><stop offset="0" stop-color="#A8672F"/><stop offset="1" stop-color="#7A431A"/></linearGradient><radialGradient id="felt" cx="960" cy="730" r="980"><stop offset="0" stop-color="#1B8265"/><stop offset=".78" stop-color="#0F5642"/><stop offset="1" stop-color="#0C4C3A"/></radialGradient>';
const cush = (x, y, w, h, c) => `<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${h * .22}" fill="${c}"/><path d="M${x + h * .2} ${y + h * .09}H${x + w - h * .2}" stroke="#ffffff30" stroke-width="${h * .05}" stroke-linecap="round"/><path d="M${x + h * .2} ${y + h * .91}H${x + w - h * .2}" stroke="#0003" stroke-width="${h * .1}" stroke-linecap="round"/>`;
const CUSH = ['#A8342A', '#1F7A5C', '#C27F1D', '#4B3A7A'];
export const places = {
  tent: '<rect width="1920" height="1080" fill="url(#sky)"/>' + Array.from({ length: 60 }, (_, i) => `<circle cx="${i * 397 % 1920}" cy="${i * 211 % 430}" r="${1.5 + i % 3}" fill="#fff" opacity="${.4 + i % 5 * .12}"/>`).join('') + '<path d="M330 60A80 80 0 1 0 398 178 64 64 0 0 1 330 60Z" fill="#FFE9B8"/><g transform="translate(0 520)"><path d="M0 220Q300 60 700 210T1400 160T1920 220V560H0Z" fill="#6B3A3E"/><path d="M0 320Q420 190 900 310T1920 270V560H0Z" fill="#8F5236"/></g><path d="M40 1080V520Q620 60 1240 520V1080Z" fill="#3A1A14"/><path d="M20 540Q620 40 1260 540L1230 560Q620 110 50 560Z" fill="#17140f"/><path d="M50 560Q620 110 1230 560V640Q620 200 50 640Z" fill="#8E2A22"/>' + lights(1160, 560, -150, 60) + sadu(60, 900, 1160, 70) + '<rect x="60" y="970" width="1160" height="110" fill="#6E211B"/>' + dallah(1120, 905, 104) + cup(1040, 985, 50),
  domino: '<rect width="1920" height="1080" fill="url(#wall)"/>' + stars(0, 76, 1920, 420, 160, .1) + sadu(0, 0, 1920, 76) + lamp(90, 120, 84) + lamp(918, 120, 84) + lamp(1746, 120, 84),
  room: '<rect width="1920" height="1080" fill="url(#wall)"/>' + stars(0, 76, 1920, 1004, 160, .1) + sadu(0, 0, 1920, 76) + lamp(60, 120, 84) + lamp(520, 90, 84),
  table: table(410, 700) + dallah(120, 780, 170) + cup(320, 900, 88) + cup(440, 930, 80) + dates(1560, 900, 250),
  hall: '<rect width="1920" height="1080" fill="url(#room)"/>' + stars(0, 76, 1920, 1004, 150, .12) + sadu(0, 0, 1920, 76),
  low: table(196, 1000),
  majlis: '<rect width="1920" height="1080" fill="url(#room)"/>' + stars(0, 76, 1920, 664, 150, .12) + arch(300) + arch(1360) + sadu(0, 0, 1920, 76) + lamp(918, 110, 84) + [0, 1, 2, 3, 4, 5].map(i => cush(i * 326 - 10, 560, 316, 190, CUSH[1 + i % 2])).join(''),
  floor: '<rect y="740" width="1920" height="340" fill="#6E211B"/>' + sadu(0, 740, 1920, 64),
  ghost: '<path d="M14 222C14 176 52 158 82 154V140C48 130 46 52 100 50S152 130 118 140V154C148 158 186 176 186 222Z" fill="#ffffff22" stroke="#fff" stroke-width="5" stroke-dasharray="12 10"/>',
  c0: cush(0, 0, 250, 230, CUSH[0]), c1: cush(0, 0, 250, 230, CUSH[1]), c2: cush(0, 0, 250, 230, CUSH[2]), c3: cush(0, 0, 250, 230, CUSH[3]),
};
export { defs };
