#!/usr/bin/env python3
"""Turns the game's pixel font (PixelFont.java) into site/media/lode.woff2. Needs: pip install fonttools brotli
At font-size 11px one font pixel is one screen pixel, so use multiples of 11px."""
import re
from pathlib import Path

from fontTools.fontBuilder import FontBuilder
from fontTools.pens.ttGlyphPen import TTGlyphPen

ROOT = Path(__file__).resolve().parent.parent
PX, BASE = 100, 7
source = (ROOT / "client/src/main/java/io/worxbend/lodeember/client/gfx/PixelFont.java").read_text()
glyphs = {}
for chars, art in re.findall(r'strip\("((?:\\.|[^"\\])+)", """\n(.*?)"""\);', source, re.S):
    chars = re.sub(r"\\(.)", r"\1", chars)
    rows = [line.split() for line in art.splitlines()]
    for i, char in enumerate(chars):
        glyphs[char] = [row[i] for row in rows]
MISSING = ["####"] + ["#..#"] * 5 + ["####"]


def draw(rows):
    pen = TTGlyphPen(None)
    for y, row in enumerate(rows):
        for run in re.finditer("#+", row):
            x0, x1, top = run.start() * PX, run.end() * PX, (BASE - y) * PX
            pen.moveTo((x0, top - PX)); pen.lineTo((x0, top)); pen.lineTo((x1, top)); pen.lineTo((x1, top - PX))
            pen.closePath()
    return pen.glyph()


names = {c: f"u{ord(c):04X}" for c in glyphs}
fb = FontBuilder(11 * PX, isTTF=True)
fb.setupGlyphOrder([".notdef", "space", *names.values()])
fb.setupCharacterMap({32: "space", 160: "space", **{ord(c): n for c, n in names.items()}})
fb.setupGlyf({".notdef": draw(MISSING), "space": TTGlyphPen(None).glyph(), **{names[c]: draw(g) for c, g in glyphs.items()}})
widths = {".notdef": 5 * PX, "space": 3 * PX, **{names[c]: (len(g[0]) + 1) * PX for c, g in glyphs.items()}}
fb.setupHorizontalMetrics({n: (w, 0) for n, w in widths.items()})
fb.setupHorizontalHeader(ascent=8 * PX, descent=-3 * PX)
fb.setupNameTable({"familyName": "Lode", "styleName": "Regular"})
fb.setupOS2(sTypoAscender=8 * PX, sTypoDescender=-3 * PX, usWinAscent=8 * PX, usWinDescent=3 * PX)
fb.setupPost()
fb.font.flavor = "woff2"
fb.save(ROOT / "site/media/lode.woff2")
print(len(glyphs), "glyphs")
