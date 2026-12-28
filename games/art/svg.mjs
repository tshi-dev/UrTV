// Turns our own SVG markup (people.js, things.js, scenes.js) into plain drawing steps that the TV's Canvas and the phone's SVG both draw the same way (docs/GAMES-LOOK.md):
// every shape becomes one absolute path of M L Q C Z, every transform is worked into the numbers, every colour is #RRGGBB or #RRGGBBAA.
const NUM = /[+-]?(?:\d+\.?\d*|\.\d+)(?:e[+-]?\d+)?/gi;
const I = [1, 0, 0, 1, 0, 0];
const mul = (a, b) => [a[0] * b[0] + a[2] * b[1], a[1] * b[0] + a[3] * b[1], a[0] * b[2] + a[2] * b[3], a[1] * b[2] + a[3] * b[3], a[0] * b[4] + a[2] * b[5] + a[4], a[1] * b[4] + a[3] * b[5] + a[5]];
const r1 = v => { const x = Math.round(v * 10) / 10; return Object.is(x, -0) ? 0 : x; };
const nums = s => (s.match(NUM) || []).map(Number);

export function transform(s) {
  let m = I;
  for (const [, f, a] of (s || '').matchAll(/(\w+)\(([^)]*)\)/g)) {
    const v = nums(a);
    if (f === 'translate') m = mul(m, [1, 0, 0, 1, v[0], v[1] || 0]);
    else if (f === 'scale') m = mul(m, [v[0], 0, 0, v[1] ?? v[0], 0, 0]);
    else if (f === 'rotate') {
      const t = v[0] * Math.PI / 180, c = Math.cos(t), n = Math.sin(t), x = v[1] || 0, y = v[2] || 0;
      m = mul(mul(mul(m, [1, 0, 0, 1, x, y]), [c, n, -n, c, 0, 0]), [1, 0, 0, 1, -x, -y]);
    } else throw new Error('transform ' + f);
  }
  return m;
}

/** an arc as cubics (the SVG note on arcs: from two ends to a centre) */
function arc(x1, y1, rx, ry, turn, large, sweep, x2, y2) {
  const f = turn * Math.PI / 180, c = Math.cos(f), n = Math.sin(f), a = (x1 - x2) / 2, b = (y1 - y2) / 2, u = c * a + n * b, v = c * b - n * a;
  const big = Math.sqrt(u * u / rx / rx + v * v / ry / ry); if (big > 1) { rx *= big; ry *= big; }
  const q = rx * rx * v * v + ry * ry * u * u, k = (large === sweep ? -1 : 1) * Math.sqrt(Math.max(0, (rx * rx * ry * ry - q) / q)), cu = k * rx * v / ry, cv = -k * ry * u / rx;
  const cx = c * cu - n * cv + (x1 + x2) / 2, cy = n * cu + c * cv + (y1 + y2) / 2, t0 = Math.atan2((v - cv) / ry, (u - cu) / rx);
  let d = Math.atan2((-v - cv) / ry, (-u - cu) / rx) - t0; if (sweep && d < 0) d += 2 * Math.PI; if (!sweep && d > 0) d -= 2 * Math.PI;
  const m = Math.ceil(Math.abs(d) / (Math.PI / 2) - 1e-9), h = d / m, l = 4 / 3 * Math.tan(h / 4), pt = (p, r) => [cx + c * p * rx - n * r * ry, cy + n * p * rx + c * r * ry], res = [];
  for (let i = 0; i < m; i++) { const A = t0 + i * h, B = A + h; res.push([...pt(Math.cos(A) - l * Math.sin(A), Math.sin(A) + l * Math.cos(A)), ...pt(Math.cos(B) + l * Math.sin(B), Math.sin(B) - l * Math.cos(B)), ...pt(Math.cos(B), Math.sin(B))]); }
  return res;
}
/** a path's d (M L H V Q T C S A Z, either case) as absolute M L Q C Z through the matrix */
export function path(d, m = I) {
  const out = [], at = (x, y) => r1(m[0] * x + m[2] * y + m[4]) + ' ' + r1(m[1] * x + m[3] * y + m[5]);
  let x = 0, y = 0, sx = 0, sy = 0, px = 0, py = 0, last = '';
  for (const [, c, a] of d.matchAll(/([a-zA-Z])([^a-zA-Z]*)/g)) {
    const u = c.toUpperCase(), rel = c !== u, v = nums(a), n = { M: 2, L: 2, H: 1, V: 1, Q: 4, T: 2, C: 6, S: 4, A: 7, Z: 0 }[u];
    if (n === undefined) throw new Error('path command ' + c);
    if (u === 'Z') { out.push('Z'); x = sx; y = sy; last = 'Z'; continue; }
    if (!v.length || v.length % n) throw new Error('path numbers: ' + c + a);
    for (let i = 0; i < v.length; i += n) {
      const ox = rel ? x : 0, oy = rel ? y : 0, p = v.slice(i, i + n);
      if (u === 'M' && i === 0) { x = p[0] + ox; y = p[1] + oy; sx = x; sy = y; out.push('M' + at(x, y)); last = 'M'; continue; }
      if (u === 'M' || u === 'L') { x = p[0] + ox; y = p[1] + oy; out.push('L' + at(x, y)); }
      else if (u === 'H') { x = p[0] + ox; out.push('L' + at(x, y)); }
      else if (u === 'V') { y = p[0] + oy; out.push('L' + at(x, y)); }
      else if (u === 'Q' || u === 'T') {
        if (u === 'Q') { px = p[0] + ox; py = p[1] + oy; } else if (last === 'Q') { px = 2 * x - px; py = 2 * y - py; } else { px = x; py = y; }
        x = p[n - 2] + ox; y = p[n - 1] + oy; out.push('Q' + at(px, py) + ' ' + at(x, y)); last = 'Q'; continue;
      } else if (u === 'A') {
        const X = p[5] + ox, Y = p[6] + oy;
        for (const q of arc(x, y, p[0], p[1], p[2], p[3], p[4], X, Y)) out.push('C' + at(q[0], q[1]) + ' ' + at(q[2], q[3]) + ' ' + at(q[4], q[5]));
        x = X; y = Y; last = 'A'; continue;
      } else {
        let q;
        if (u === 'C') q = [p[0] + ox, p[1] + oy, p[2] + ox, p[3] + oy]; else q = [last === 'C' ? 2 * x - px : x, last === 'C' ? 2 * y - py : y, p[0] + ox, p[1] + oy];
        px = q[2]; py = q[3]; x = p[n - 2] + ox; y = p[n - 1] + oy;
        out.push('C' + at(q[0], q[1]) + ' ' + at(px, py) + ' ' + at(x, y)); last = 'C'; continue;
      }
      last = u;
    }
  }
  return out.join('');
}
const ell = (cx, cy, rx, ry) => { const k = .5523, a = rx * k, b = ry * k; return `M${cx - rx} ${cy}C${cx - rx} ${cy - b} ${cx - a} ${cy - ry} ${cx} ${cy - ry}C${cx + a} ${cy - ry} ${cx + rx} ${cy - b} ${cx + rx} ${cy}C${cx + rx} ${cy + b} ${cx + a} ${cy + ry} ${cx} ${cy + ry}C${cx - a} ${cy + ry} ${cx - rx} ${cy + b} ${cx - rx} ${cy}Z`; };
const box = (x, y, w, h, r = 0) => { r = Math.min(r, w / 2, h / 2); if (!r) return `M${x} ${y}H${x + w}V${y + h}H${x}Z`; const k = r * .4477, X = x + w, Y = y + h;
  return `M${x + r} ${y}H${X - r}C${X - k} ${y} ${X} ${y + k} ${X} ${y + r}V${Y - r}C${X} ${Y - k} ${X - k} ${Y} ${X - r} ${Y}H${x + r}C${x + k} ${Y} ${x} ${Y - k} ${x} ${Y - r}V${y + r}C${x} ${y + k} ${x + k} ${y} ${x + r} ${y}Z`; };

/** #abc, #abcd, #aabbcc, #aabbccdd and an opacity as #RRGGBB or #RRGGBBAA */
export function colour(c, o = 1) {
  let h = c.slice(1); if (h.length < 5) h = [...h].map(x => x + x).join('');
  const a = Math.round((h.length === 8 ? parseInt(h.slice(6), 16) : 255) * o);
  return '#' + h.slice(0, 6).toUpperCase() + (a === 255 ? '' : a.toString(16).padStart(2, '0').toUpperCase());
}

/** the markup as steps: {d, f?, s?, w?, c?, j?, k?} or {t, x, y, z, f, i? (x, y is the middle of its ink)}; a paint is a colour, or {p: pattern, m} or {g: 'l' | 'r', v, s: stops, m} */
export function steps(svg, base = '') {
  const defs = {}, out = [], stack = [{ m: I, fill: '#000', o: 1, width: 1 }];
  let def = null, text = null;
  const paint = (v, m, o) => {
    if (!v || v === 'none') return null;
    const u = /^url\(#(.+)\)$/.exec(v);
    if (!u) return v[0] === '@' ? { p: v.slice(1), m: m.map(x => Math.round(x * 1e4) / 1e4) } : colour(v, o);
    const g = defs[u[1]]; if (!g) throw new Error('no paint ' + v);
    return { g: g.g, v: g.v, s: g.s.map(([a, c]) => [a, colour(c, o)]), m: m.map(x => Math.round(x * 1e4) / 1e4) };
  };
  const put = (d, a, st) => {
    const f = paint(st.fill, st.m, st.o), s = paint(st.stroke, st.m, st.o); if (!f && !s) return;
    const e = { d: path(d, st.m) };
    if (f) e.f = f;
    if (s) { e.s = s; e.w = r1(st.width * Math.sqrt(Math.abs(st.m[0] * st.m[3] - st.m[1] * st.m[2]))); if (st.cap === 'round') e.c = 1; if (st.join === 'round') e.j = 1; if (st.dash) e.k = nums(st.dash); }
    out.push(e);
  };
  for (const [, close, tag, attrs, self, chars] of (base + svg).matchAll(/<(\/?)([a-zA-Z]+)((?:\s+[\w-]+="[^"]*")*)\s*(\/?)>([^<]*)/g)) {
    const a = Object.fromEntries([...attrs.matchAll(/([\w-]+)="([^"]*)"/g)].map(x => [x[1], x[2]])), up = stack[stack.length - 1];
    if (close) { if (tag === 'g') stack.pop(); else if (/Gradient/.test(tag)) def = null; continue; }
    if (tag === 'linearGradient' || tag === 'radialGradient') { def = defs[a.id] = { g: tag[0], v: tag[0] === 'l' ? [a.x1, a.y1, a.x2, a.y2].map(Number) : [a.cx, a.cy, a.r].map(Number), s: [] }; continue; }
    if (tag === 'stop') { def.s.push([Number(a.offset), a['stop-color']]); continue; }
    const st = { m: a.transform ? mul(up.m, transform(a.transform)) : up.m, fill: a.fill ?? up.fill, stroke: a.stroke ?? up.stroke, width: Number(a['stroke-width'] ?? up.width), cap: a['stroke-linecap'] ?? up.cap, join: a['stroke-linejoin'] ?? up.join, dash: a['stroke-dasharray'] ?? up.dash, o: up.o * Number(a.opacity ?? 1) };
    if (tag === 'g') { if (!self) stack.push(st); continue; }
    const n = k => Number(a[k] || 0);
    if (tag === 'path') put(a.d, a, st);
    else if (tag === 'circle') put(ell(n('cx'), n('cy'), n('r'), n('r')), a, st);
    else if (tag === 'ellipse') put(ell(n('cx'), n('cy'), n('rx'), n('ry')), a, st);
    else if (tag === 'rect') put(box(n('x'), n('y'), n('width'), n('height'), n('rx')), a, st);
    else if (tag === 'text') { const z = Number(a['font-size']), k = Math.hypot(st.m[0], st.m[1]), t = Math.atan2(st.m[1], st.m[0]) * 180 / Math.PI; const [x, y] = [st.m[0] * n('x') + st.m[2] * n('y') + st.m[4], st.m[1] * n('x') + st.m[3] * n('y') + st.m[5]]; out.push({ t: chars, x: r1(x), y: r1(y), z: r1(z * k), r: r1(t), f: colour(st.fill, st.o), ...(a.mid ? { i: 1 } : {}) }); }
    else throw new Error('tag ' + tag);
  }
  if (stack.length !== 1) throw new Error('a <g> is not closed');
  return out;
}
