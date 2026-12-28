"""The built page as a text to look things up in. src/build.py leaves out the spaces beside signs (29 KB of dist/tv.html; tests/js_strip_test.mjs shows that the script stays the same), so a piece
of code is looked for with the spaces beside its signs out too, in the page and in what is asked for: `tight("let A = 1;") in tight(page)`. For looking up only: a text in quotes loses its
spaces here as well, so nothing that a person reads is compared through it."""
import re


def tight(s): return re.sub(r" *([^\w\s$]) *", r"\1", s)
