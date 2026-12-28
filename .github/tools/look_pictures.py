#!/usr/bin/env python3
"""The pictures of «أشكال جاهزة» (LooksPage), made again from whole screens.

    python3 .github/tools/look_pictures.py SCREENS_DIR --photo couch=night.jpg

SCREENS_DIR holds one 1920 x 1080 screen a look, named by its key (tv.png, couch.png, tvos.png, sport.png, family.png, calm.png, clean.png): the home itself as the app
draws it once `optimize/saver.sh preset KEY` is on. All seven at one moment (17:46, 17 degrees and clear, the same five apps, one example match), Arabic, nothing of a real
person on them, no hint or notice over them; an emulator's or a TV's screenshot does, or the app's own views drawn on a computer. Each becomes
  assets/presets/KEY.jpg      1120 x 630, the size it has on the page of a 1080p TV
  assets/presets/bg-KEY.jpg   640 x 360, the photo alone, its brightest parts quieter, for behind the page (there it is under a 68 % veil)
The photo of a look is PHOTOS' (photos/ID.jpg, docs/PHOTO-CREDITS.md) unless --photo gives a file: couch is the scene pack's «night»; sport stands on
the app's own Riyadh (SPORT), as its screen does, until a stadium photo with a clear licence is in.
Prints the sizes; together they stay under LIMIT (tests/presets_test.py)."""
import argparse
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "android/app/src/main/assets/presets"
PHOTOS = {"tv": "t3dlLOhdEzs", "tvos": "LAj90eAXOZA", "family": "01u4zLK54tE", "calm": "uqAUg1zvMXQ", "clean": "WpOMM4uE-F8"}
SPORT = ROOT / "android/launcher/src/main/assets/scenes/saudi/riyadh.jpg"
KEYS = ["tv", "couch", "tvos", "sport", "family", "calm", "clean"]
SIZE, BEHIND, LIMIT, QUIET = (1120, 630), (640, 360), 700 * 1024, 122


def main():
    from PIL import Image, ImageOps
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("screens", type=Path)
    ap.add_argument("--photo", action="append", default=[], metavar="KEY=FILE")
    a = ap.parse_args()
    given = dict(p.split("=", 1) for p in a.photo)
    for key in KEYS:
        screen = a.screens / f"{key}.png"
        if screen.is_file():
            im = Image.open(screen).convert("RGB")
            assert im.size == (1920, 1080), f"{screen}: a whole 1920 x 1080 screen is needed, this is {im.size}"
            im.resize(SIZE, Image.LANCZOS).save(OUT / f"{key}.jpg", quality=82, optimize=True, progressive=False)
        photo = Path(given[key]) if key in given else ROOT / "photos" / f"{PHOTOS[key]}.jpg" if key in PHOTOS else SPORT if key == "sport" else None
        if photo and photo.is_file():
            im = Image.open(photo).convert("RGB")
            if photo == SPORT:   # its towers and sky only: lower down a shop sign shines through behind the names
                im = im.crop((im.width // 6, 0, im.width, im.height * 5 // 6))
            im = ImageOps.fit(im, BEHIND, Image.LANCZOS)
            grey = sorted(im.convert("L").resize((160, 90), Image.BOX).tobytes())
            bright = grey[len(grey) * 98 // 100]   # a bright sky is brought down: the quiet names stand on it (4.5 to 1 under the page's veil, any colour of the settings)
            if bright > QUIET:
                im = im.point(lambda v: v * QUIET // bright)
            im.save(OUT / f"bg-{key}.jpg", quality=62, optimize=True, progressive=False)
    all_ = sorted(OUT.glob("*.jpg"))
    for f in all_:
        print(f"{f.stat().st_size / 1024:7.1f} KB  {f.name}")
    total = sum(f.stat().st_size for f in all_)
    print(f"{total / 1024:7.1f} KB  together ({'ok' if total < LIMIT else 'TOO MUCH'}, at most {LIMIT // 1024})")


if __name__ == "__main__":
    main()
