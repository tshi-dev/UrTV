// R-1368 (the owner, 29 Dec 2026: every word in our letters): what on this page is drawn in another font than ours, for the tests that open pages (phone_bars.test.mjs, our_letters.test.mjs).
// Two questions: is our family the first of every element that has words (the hidden ones too), and, in Chromium, which font really drew what is seen.
export const OURS = ['Thmanyah', 'ThmanyahDisplay', 'Th', 'UthmanicHafs', 'NotoMarks', 'MarksOnly'];   // Th: Thmanyah on the games' phone pages; the last two: the Quran's own letters and its marks, by their licence
/** The last ways out that are right: drawings Thmanyah does not have, so the phone or the TV draws them itself, and the point of an Arabic number («٫» «٬»: Thmanyah has no such sign). A letter or a digit is never one. */
export const DRAWN = /[\u066B\u066C\u2190-\u21FF\u2300-\u23FF\u2500-\u27BF\u2900-\u2BFF\u{1F000}-\u{1FAFF}\uFE0F\u200D\u200E\u200F\u2066-\u2069\u00A0]/gu;   // arrows, ticks, keys, shapes, small pictures; and what has no ink
export async function foreign(p) {
  const marked = await p.evaluate(({ OURS }) => {
    const bad = [], seen = []; let n = 0;
    for (const e of document.querySelectorAll('body, body *')) {
      if (/^(SCRIPT|STYLE|TITLE|TEMPLATE|OPTION|NOSCRIPT)$/.test(e.tagName) || e.closest('noscript')) continue;
      const field = /^(INPUT|TEXTAREA|SELECT)$/.test(e.tagName) && !/^(checkbox|radio|range|color|hidden|file)$/.test(e.type), own = [...e.childNodes].filter(x => x.nodeType === 3 && x.data.trim()).map(x => x.data).join(' ');
      if (!field && !own) continue;
      const first = getComputedStyle(e).fontFamily.split(',')[0].replace(/["']/g, '').trim(), name = e.tagName.toLowerCase() + (e.id ? '#' + e.id : '') + ' «' + (own || e.placeholder || '').trim().slice(0, 24) + '»';
      if (!OURS.includes(first)) bad.push(name + ' asks for ' + first);
      if (own && e.getClientRects().length && getComputedStyle(e).visibility !== 'hidden') { e.setAttribute('data-letters', n++); seen.push([name, own]); }
    }
    return { bad, seen };
  }, { OURS });
  await p.evaluate(() => document.fonts.ready);
  let cdp; try { cdp = await p.context().newCDPSession(p); } catch (e) { return marked.bad; }   // only Chromium tells which font drew a letter
  await cdp.send('DOM.enable'); await cdp.send('CSS.enable');
  const { root } = await cdp.send('DOM.getDocument', { depth: 0 }), { nodeIds } = await cdp.send('DOM.querySelectorAll', { nodeId: root.nodeId, selector: '[data-letters]' });
  for (const id of nodeIds) try {
    const { attributes: a } = await cdp.send('DOM.getAttributes', { nodeId: id }), [name, own] = marked.seen[+a[a.indexOf('data-letters') + 1]], { fonts } = await cdp.send('CSS.getPlatformFontsForNode', { nodeId: id });
    const other = fonts.filter(f => !f.isCustomFont), glyphs = other.reduce((s, f) => s + f.glyphCount, 0);
    if (glyphs && own.replace(DRAWN, '').length === own.length || glyphs > (own.match(DRAWN) || []).length) marked.bad.push(name + ' drawn in ' + other.map(f => f.familyName + ' x' + f.glyphCount).join(', '));
  } catch (e) { /* the page drew itself again meanwhile */ }
  await cdp.detach(); await p.evaluate(() => { for (const e of document.querySelectorAll('[data-letters]')) e.removeAttribute('data-letters'); });
  return marked.bad;
}
/** the same question at every page a test opens, answered once at its end */
export const heard = new Set();
export async function hear(p) { for (const x of await foreign(p)) heard.add(x); }
