/* The work on one picture, in a browser page (people_pics.mjs): cut off the white ground, find the skin, one size and place for all, the pictures of the app and what looks wrong. */
const lumOf = (r, g, b) => .3 * r + .59 * g + .11 * b, b64 = async (c, q) => { const u = new Uint8Array(await (await new Promise(ok => c.toBlob(ok, 'image/webp', q))).arrayBuffer()); let s = ''; for (let i = 0; i < u.length; i += 8192) s += String.fromCharCode(...u.subarray(i, i + 8192)); return btoa(s); };
const canvas = (w, h) => { const c = document.createElement('canvas'); c.width = w; c.height = h; const g = c.getContext('2d', { willReadFrequently: true }); g.imageSmoothingQuality = 'high'; return [c, g]; };
/** joined pieces of a yes/no map: [{px, x, y, x0, x1, y0, y1}] and the number of each pixel's piece (from 1) */
function pieces(on, N) {
  const mark = new Int32Array(N * N), all = [], st = [];
  for (let i = 0; i < N * N; i++) {
    if (!on[i] || mark[i]) continue;
    const p = { px: [], x0: N, x1: 0, y0: N, y1: 0, x: 0, y: 0 }; all.push(p); mark[i] = all.length; st.push(i);
    while (st.length) { const j = st.pop(), x = j % N, y = j / N | 0; p.px.push(j); p.x += x; p.y += y; if (x < p.x0) p.x0 = x; if (x > p.x1) p.x1 = x; if (y < p.y0) p.y0 = y; if (y > p.y1) p.y1 = y;
      for (const k of [x ? j - 1 : -1, x < N - 1 ? j + 1 : -1, j - N, j + N]) if (k >= 0 && k < N * N && on[k] && !mark[k]) { mark[k] = all.length; st.push(k); } }
    p.x /= p.px.length; p.y /= p.px.length;
  }
  return { mark, all };
}
/** the ground outside the figure goes, along its line, softly; what is white inside stays. Returns the alpha, 0 to 1; the colours of the soft edge lose the white that was mixed in. */
function cutGround(d, N, fix, warn) {
  const T = 238, white = new Uint8Array(N * N), out = new Uint8Array(N * N), st = [];
  for (let i = 0; i < N * N; i++) { const r = d[4 * i], g = d[4 * i + 1], b = d[4 * i + 2]; if (Math.min(r, g, b) >= T && Math.max(r, g, b) - Math.min(r, g, b) < 12) white[i] = 1; }
  const go = i => { if (white[i] && !out[i]) { out[i] = 1; st.push(i); } };
  for (let k = 0; k < N; k++) { go(k); if (k < N * .97) { go(k * N); go(k * N + N - 1); } }   // from the top and the sides; never from the foot, where the clothes end at the picture's edge
  for (const [x, y] of fix.hole || []) go((y * N | 0) * N + (x * N | 0));
  while (st.length) { const j = st.pop(), x = j % N; if (x) go(j - 1); if (x < N - 1) go(j + 1); if (j >= N) go(j - N); if (j < N * N - N) go(j + N); }
  // hair with the ground showing between its curls: white anywhere outside the face's own box (eyes, teeth) and above the clothes is ground
  if (fix.curls) { const [l, t, r, b, foot] = fix.curls; for (let i = 0; i < foot * N * N; i++) { const x = (i % N) / N, y = i / N / N; if (!(x > l && x < r && y > t && y < b)) go(i); } while (st.length) { const j = st.pop(), x = j % N; if (x) go(j - 1); if (x < N - 1) go(j + 1); if (j >= N) go(j - N); if (j < N * N - N) go(j + N); } }
  // a small light smudge that lies against the ground (the picture's own noise beside a line) is ground too: on a dark page it is a white speck. Cloth is larger, and has its line.
  const pale = new Uint8Array(N * N); for (let i = 0; i < N * N; i++) { const r = d[4 * i], g = d[4 * i + 1], b = d[4 * i + 2]; if (!out[i] && Math.min(r, g, b) >= 222 && Math.max(r, g, b) - Math.min(r, g, b) < 32) pale[i] = 1; }
  for (const p of pieces(pale, N).all) if (p.px.length < N * N * .0002 && p.px.some(j => { const x = j % N; return (x && out[j - 1]) || (x < N - 1 && out[j + 1]) || (j >= N && out[j - N]) || (j < N * N - N && out[j + N]); })) for (const j of p.px) out[j] = 1;
  // loose specks of the ground are no part of anybody
  const fig = new Uint8Array(N * N); for (let i = 0; i < N * N; i++) fig[i] = out[i] ? 0 : 1;
  const parts = pieces(fig, N).all.sort((a, b) => b.px.length - a.px.length);
  for (const p of parts.slice(1)) { if (p.px.length > N * N * .0008) warn.push(`a loose piece at ${(p.x / N).toFixed(2)},${(p.y / N).toFixed(2)} was taken away`); for (const j of p.px) { fig[j] = 0; out[j] = 1; } }
  // white that the figure closes in: an eye, teeth and cloth are right, the ground between an arm and the body is not
  const inside = new Uint8Array(N * N); for (let i = 0; i < N * N; i++) if (fig[i] && Math.min(d[4 * i], d[4 * i + 1], d[4 * i + 2]) >= 253) inside[i] = 1;
  for (const p of pieces(inside, N).all) if (p.px.length > N * N * .002 && p.y1 < N - 2) { let hit = 0; for (const j of p.px) if (d[4 * j] + d[4 * j + 1] + d[4 * j + 2] === 765) hit++; if (hit > p.px.length * .97) warn.push(`is this ground? closed-in white at ${(p.x / N).toFixed(2)},${(p.y / N).toFixed(2)} (a "hole" in fix.json takes it away)`); }
  // the line's outer half: from the ground inward as long as it gets darker
  const a = new Float32Array(N * N).fill(1), L = i => lumOf(d[4 * i], d[4 * i + 1], d[4 * i + 2]); let front = []; const seen = new Uint8Array(N * N), dark = new Float32Array(N * N).fill(255), edge = [];
  for (let i = 0; i < N * N; i++) if (out[i]) { a[i] = 0; seen[i] = 1; const x = i % N; if ((x && fig[i - 1]) || (x < N - 1 && fig[i + 1]) || (i >= N && fig[i - N]) || (i < N * N - N && fig[i + N])) front.push(i); }
  for (let k = 0; k < 5; k++) { const next = []; for (const j of front) { const x = j % N, l = out[j] ? 255 : L(j); for (const n of [x ? j - 1 : -1, x < N - 1 ? j + 1 : -1, j - N, j + N]) if (n >= 0 && n < N * N && !seen[n] && L(n) < l - 2) { seen[n] = 1; next.push(n); edge.push(n); } } front = next; }
  for (const j of edge) { const x = j % N, y = j / N | 0; let m = j; for (let v = -4; v <= 4; v++) for (let u = -4; u <= 4; u++) { const X = x + u, Y = y + v; if (X < 0 || Y < 0 || X >= N || Y >= N) continue; const n = Y * N + X; if (!out[n] && L(n) < L(m)) m = n; } a[j] = Math.max(.02, Math.min(1, (255 - L(j)) / Math.max(1, 255 - L(m)))); dark[j] = m; }
  const col = edge.map(j => [d[4 * dark[j]], d[4 * dark[j] + 1], d[4 * dark[j] + 2]]);
  edge.forEach((j, n) => { if (a[j] < .97) for (let c = 0; c < 3; c++) d[4 * j + c] = col[n][c]; });
  // a figure with a bite out of it: a row in the lower half that is open between its two sides
  let open = 0; for (let y = N * .62 | 0; y < N; y++) { let l = -1, r = -1, n = 0; for (let x = 0; x < N; x++) if (!out[y * N + x]) { if (l < 0) l = x; r = x; n++; } if (l < 0 || (r - l + 1 - n) > (r - l) * .12) open++; }
  if (open > N * .02 && !fix.hole) warn.push(`the clothes have an opening in ${open} rows: is it the ground beside an arm, or did the cut run into white cloth?`);
  return a;
}
/** the skin, 0 to 1: the face, neck and ears by their place, hands by their points; the same rule as the approved sheet (skin.mjs) */
function findSkin(d, a, N, hands, fix, warn, calm) {
  const n = {}; for (let y = N * .24 | 0; y < N * .44; y++) for (let x = N * .4 | 0; x < N * .6; x++) { const i = 4 * (y * N + x), R = d[i], G = d[i + 1], B = d[i + 2]; if (R < 50 || R - B < 18 || R < G) continue; const k = (R >> 3) + ',' + (G >> 3) + ',' + (B >> 3); (n[k] ||= [0, 0, 0, 0]); n[k][0]++; n[k][1] += R; n[k][2] += G; n[k][3] += B; }
  const top = Object.values(n).sort((p, q) => q[0] - p[0])[0]; if (!top || top[0] < 200) { warn.push('no skin found in the face'); return null; }
  const base = [1, 2, 3].map(k => top[k] / top[0]), hue = (R, G, B) => { const M = Math.max(R, G, B), m = Math.min(R, G, B); return M === m ? -99 : M === R ? 60 * (G - B) / (M - m) : 180; }, sat = (R, G, B) => { const M = Math.max(R, G, B); return M ? (M - Math.min(R, G, B)) / M : 0; };
  const h0 = hue(...base), s0 = sat(...base), like = new Uint8Array(N * N), at = (x, y) => (y * N | 0) * N + (x * N | 0);
  for (let i = 0; i < N * N; i++) { const R = d[4 * i], G = d[4 * i + 1], B = d[4 * i + 2]; if (a[i] > .5 && Math.max(R, G, B) > base[0] * .5 && Math.abs(hue(R, G, B) - h0) < (fix.lips ? 26 : 14) && sat(R, G, B) > s0 * .55 && sat(R, G, B) < s0 * (fix.lips ? 2.2 : 1.42)) like[i] = 1; }
  // cloth in the skin's own colour that touches the face (a beige scarf): fix.face is a line around face and neck, no skin outside it
  if (fix.face) { const f = fix.face; for (let i = 0; i < N * N; i++) { if (!like[i]) continue; const x = (i % N) / N, y = (i / N | 0) / N; let on = false; for (let k = 0, j = f.length - 1; k < f.length; j = k++) if ((f[k][1] > y) !== (f[j][1] > y) && x < (f[j][0] - f[k][0]) * (y - f[k][1]) / (f[j][1] - f[k][1]) + f[k][0]) on = !on; if (!on) like[i] = 0; } }
  const { mark, all } = pieces(like, N), near = (x, y) => { for (let r = 0; r < 14; r++) for (let v = -r; v <= r; v++) for (let u = -r; u <= r; u++) { const k = mark[at(x, y) + v * N + u]; if (k) return k; } return 0; };
  const hand = new Set(hands.map(([x, y]) => near(x, y))), cloth = new Set((fix.cloth || []).map(([x, y]) => near(x, y))), keep = new Uint8Array(N * N); let count = 0, wide = [N, 0]; const other = [];
  if (hand.has(0)) warn.push('a hand not found: its point in hands.json lies on no skin');
  all.forEach((p, k) => {
    k++; const x = p.x / N, y = p.y / N, face = p.px.length > N * N * 9e-5 && x > .33 && x < .67 && y > .17 && y < .53;
    if ((face && !cloth.has(k)) || hand.has(k)) { for (const j of p.px) keep[j] = 1; count += p.px.length; if (face) { wide = [Math.min(wide[0], p.x0), Math.max(wide[1], p.x1)]; } if (face && !hand.has(k) && p.y1 > N * .62) warn.push(`the skin reaches ${(p.y1 / N).toFixed(2)} down: is that cloth?`); if (face && (p.x0 < N * .3 || p.x1 > N * .7)) warn.push('the skin is wider than a head: is that cloth?'); }
    else if (p.px.length > N * N * .0025 && !cloth.has(k)) {
      other.push([x, y]);
      // a new face of somebody we know: what has the skin's colour now and had not in the calm picture is a hand
      if (calm && !calm.some(([u, v]) => Math.hypot(u - x, v - y) < .05)) { for (const j of p.px) keep[j] = 1; count += p.px.length; return; }
      warn.push(`something with the skin's colour at ${x.toFixed(2)},${y.toFixed(2)} (${(100 * p.px.length / N / N).toFixed(1)}%): a hand goes into hands.json, cloth into fix.json`);
    }
  });
  if (count < N * N * .012) warn.push(`little skin, ${(100 * count / N / N).toFixed(1)}%`);
  const R2 = Math.round(N / 266), w = new Float32Array(N * N);
  for (let i = 0; i < N * N; i++) { if (!keep[i]) continue; w[i] = 1; const x = i % N, y = i / N | 0; for (let v = -R2; v <= R2; v++) for (let u = -R2; u <= R2; u++) { const X = x + u, Y = y + v, j = Y * N + X; if (X < 0 || Y < 0 || X >= N || Y >= N || keep[j] || w[j]) continue; const R = d[4 * j], G = d[4 * j + 1], B = d[4 * j + 2], h = hue(R, G, B); w[j] = h > -20 && h < 50 ? Math.min(1, sat(R, G, B) / s0) : 0; } }
  return { base: base.map(Math.round), w, other, middle: (wide[0] + wide[1]) / 2 / N, faceWide: (wide[1] - wide[0]) / N };
}
/** the tables that put a tone on a skin: the same few lines are in GameArt.java and in the phone's two pages */
function toneTable(base, tone) { return [0, 1, 2].map(c => Uint8ClampedArray.from({ length: 256 }, (_, v) => v <= base[c] || tone[c] <= base[c] ? v * tone[c] / base[c] : tone[c] + (v - base[c]) * (255 - tone[c]) / (255 - base[c]))); }
const rgb = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16)), hexOf = c => '#' + c.map(v => v.toString(16).padStart(2, '0')).join('').toUpperCase();

/** the same picture for the small place, without what the head's cut would slice (a card held up): `away` is taken out, `cloth` with its line `ink` is the shoulder that was behind it */
function without(from, { away, cloth, line, ink }, black) {
  const N = from.width, [c, g] = canvas(N, N), way = (pts, open) => { g.beginPath(); pts.forEach(([x, y], k) => g[k ? 'lineTo' : 'moveTo'](x * N, y * N)); if (!open) g.closePath(); }; g.drawImage(from, 0, 0);
  way(away); g.globalCompositeOperation = black ? 'source-over' : 'destination-out'; g.fillStyle = '#000'; g.fill(); g.globalCompositeOperation = 'source-over';
  if (cloth) { way([...line, [line.at(-1)[0], away.at(-1)[1]], away.at(-2)]); g.fillStyle = cloth; g.fill();
    way([[line[0][0], line[0][1] + .006], away.at(-3), away.at(-2)], true); g.strokeStyle = cloth; g.lineWidth = N * .008; g.stroke(); way(line, true); g.strokeStyle = ink; g.lineWidth = N * .004; g.lineJoin = 'round'; g.stroke(); }   // the seam, then the line
  return c;
}
async function cutPerson({ src, hands, fix, skin, tones, cuts, back, small, stand, calm }) {
  const img = new Image(); img.src = src; await img.decode(); const N = 1024, warn = [], [c, g] = canvas(N, N); g.fillStyle = '#fff'; g.fillRect(0, 0, N, N); g.drawImage(img, 0, 0, N, N);
  if (img.naturalWidth !== img.naturalHeight) warn.push(`not square: ${img.naturalWidth} x ${img.naturalHeight}`);
  const im = g.getImageData(0, 0, N, N), d = im.data, a = cutGround(d, N, fix, warn), s = skin && fix.skin !== false ? findSkin(d, a, N, hands, fix, warn, calm) : null;
  // one place for every head: the face's middle and the figure's top; a small step is put right here, a big one is a wrong picture
  let top = 0; for (let y = 0, n = 0; y < N && !top; y++) { n = 0; for (let x = 0; x < N; x++) if (a[y * N + x] > .5) n++; if (n > 12) top = y / N; }
  let mid = fix.eyes ? fix.eyes[0] : s ? s.middle : .5; if (s && s.faceWide < .12) mid = .5; const dx = Math.abs(mid - .5) > .008 ? .5 - mid : 0;
  if (Math.abs(dx) > .05) warn.push(`the head stands ${(dx * 100).toFixed(0)}% beside the middle`); if (!stand && (top < .02 || top > .14)) warn.push(`the head's top is at ${top.toFixed(2)} (the others .06 to .12)`);
  let foot = 0; for (let x = 0; x < N; x++) if (a[(N - 3) * N + x] > .5) foot++; if (foot < N * .3) warn.push('the figure does not reach the picture\'s foot');
  for (let i = 0; i < N * N; i++) d[4 * i + 3] = Math.round(a[i] * 255); g.clearRect(0, 0, N, N); g.putImageData(im, 0, 0);
  const move = (from, size, q, cut, clear) => { const w = size, h = cut ? Math.round(size * cut[3] / cut[2]) : size, r = cut || [0, 0, 1, 1], [k, x] = canvas(w, h); if (!clear) { x.fillStyle = '#000'; x.fillRect(0, 0, w, h); } x.drawImage(from, (r[0] - dx) * N, r[1] * N, r[2] * N, r[3] * N, 0, 0, w, h); return k; };
  const halve = (from, size, cut, clear) => { let f = from; return move(f, size, 0, cut, clear); };
  const pic = halve(c, 576, null, true), res = { warn, pic: await b64(pic, .66) }; let m = null;
  if (s) { const [k, x] = canvas(N, N), im2 = x.createImageData(N, N); for (let i = 0; i < N * N; i++) { im2.data[4 * i] = im2.data[4 * i + 1] = im2.data[4 * i + 2] = Math.round(s.w[i] * 255); im2.data[4 * i + 3] = 255; } x.putImageData(im2, 0, 0); m = k; res.base = hexOf(s.base); res.mask = await b64(halve(m, 256), .6); }
  if (small) { const [f, k] = fix.small ? [without(c, fix.small), m && without(m, { away: fix.small.away }, true)] : [c, m]; res.small = await b64(halve(f, 240, cuts.s, true), .78); if (k) res.smallMask = await b64(halve(k, 120, cuts.s), .6); }
  res.other = s ? s.other : []; res.wide = false;   // a hand beside the head: the head's cut would show a slice of it
  if (!fix.small) for (const e of [cuts.s[0] + .004, cuts.s[0] + cuts.s[2] - .004]) for (let y = N * .08 | 0; y < N * .48; y++) if (a[y * N + ((e - dx) * N | 0)] > .5) res.wide = true;
  res.sheet = await look(pic, s && halve(m, 576), s, tones, cuts, back, warn);
  return res;
}
/** one row of the sheet to look at: on three grounds, where the skin was found, the six tones, the three cuts */
async function look(pic, mask, s, tones, cuts, back, warn) {
  const H = 300, [c, g] = canvas(H * 12, H), cell = (k, col) => { g.fillStyle = col; g.fillRect(k * H, 0, H, H); };
  ['#FFFFFF', '#101A3A', back].forEach((b, k) => { cell(k, b); g.drawImage(pic, k * H, 0, H, H); });
  cell(3, '#777'); g.drawImage(pic, 3 * H, 0, H, H);
  if (s) {
    const [t, x] = canvas(576, 576); x.drawImage(pic, 0, 0); const P = x.getImageData(0, 0, 576, 576), M = mask.getContext('2d').getImageData(0, 0, 576, 576).data, put = (k, fn, b) => { const q = new ImageData(new Uint8ClampedArray(P.data), 576, 576); for (let i = 0; i < M.length; i += 4) if (M[i]) fn(q.data, i, M[i] / 255); x.putImageData(q, 0, 0); cell(k, b); g.drawImage(t, k * H, 0, H, H); };
    put(3, (q, i, w) => { q[i] += (0 - q[i]) * w; q[i + 1] += (255 - q[i + 1]) * w; q[i + 2] += (90 - q[i + 2]) * w; }, '#777');
    tones.forEach((h, k) => { const T = toneTable(s.base, rgb(h)); put(4 + k, (q, i, w) => { for (let u = 0; u < 3; u++) q[i + u] += (T[u][q[i + u]] - q[i + u]) * w; }, back); });
  }
  const box = (r, x, w) => g.drawImage(pic, r[0] * 576, r[1] * 576, r[2] * 576, r[3] * 576, x, 10, w, w * r[3] / r[2]); cell(10, '#FBF8F1'); cell(11, '#101A3A'); box(cuts.b, 10 * H + 8, 160); box(cuts.s, 10 * H + 180, 96); box(cuts.s, 10 * H + 195, 60); box(cuts.b, 11 * H + 8, 160); box(cuts.s, 11 * H + 180, 96); 
  if (warn.length) { g.fillStyle = '#D00'; g.fillRect(0, 0, 14, 14); }
  return c.toDataURL('image/png').split(',')[1];
}
async function sheetOf(rows) { const [c, g] = canvas(3600, 300 * rows.length); for (let i = 0; i < rows.length; i++) { const m = new Image(); m.src = 'data:image/png;base64,' + rows[i]; await m.decode(); g.drawImage(m, 0, 300 * i); } return c.toDataURL('image/png').split(',')[1]; }
