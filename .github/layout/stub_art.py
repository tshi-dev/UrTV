#!/usr/bin/env python3
"""The stub apps' own pictures for the layout shots (.github/layout/stubs.sh): a launcher icon (512 px) and a TV banner (320 x 180) in the app's
colour with its name, so the dock in the shots looks like a TV's, never the system's default robot.   stub_art.py OUT_DIR NAME RRGGBB"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

out, name, colour = Path(sys.argv[1]), sys.argv[2], sys.argv[3]
rgb = tuple(int(colour[i:i + 2], 16) for i in (0, 2, 4))
ink = (20, 22, 26) if sum(rgb) > 560 else (255, 255, 255)


def font(size):
    for f in ("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf"):
        if Path(f).is_file():
            return ImageFont.truetype(f, size)
    return ImageFont.load_default()


def centred(img, text, size):
    d = ImageDraw.Draw(img)
    f = font(size)
    while d.textlength(text, font=f) > img.width * 0.84 and size > 10:
        size -= 2
        f = font(size)
    b = d.textbbox((0, 0), text, font=f)
    d.text(((img.width - (b[2] - b[0])) / 2 - b[0], (img.height - (b[3] - b[1])) / 2 - b[1]), text, font=f, fill=ink)


for sub in ("drawable-nodpi", "mipmap-xxxhdpi"):
    (out / sub).mkdir(parents=True, exist_ok=True)
banner = Image.new("RGB", (320, 180), rgb)
centred(banner, name, 44)
banner.save(out / "drawable-nodpi" / "banner.png")
icon = Image.new("RGB", (512, 512), rgb)
centred(icon, name[:1], 300)
icon.save(out / "mipmap-xxxhdpi" / "icon.png")
