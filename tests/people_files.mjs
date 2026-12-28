// The characters' pictures as the TV serves them to a phone (QuizServer /p/NAME.webp, from assets/art/people), for the page tests that have no TV behind them:
// person(pathname) is the file's bytes, or null for a name that is not there.
import { existsSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';
const DIR = join(dirname(fileURLToPath(import.meta.url)), '../assets/art/people');
export const person = pathname => {
  const m = /^\/p\/((small\/)?[a-z]{1,20}(-[a-z])?(\.m)?\.webp)$/.exec(pathname), f = m && join(DIR, m[1]);
  return f && existsSync(f) ? readFileSync(f) : null;
};
/** in the page: every character that is on the screen has its picture drawn */
export const drawn = () => { const v = [...document.querySelectorAll('canvas.man')].filter(e => { const r = e.getBoundingClientRect(); return r.width > 0 && r.bottom > 0 && r.top < innerHeight; }); return v.length > 0 && v.every(e => e.dataset.on); };
