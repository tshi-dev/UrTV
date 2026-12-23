#!/usr/bin/env python3
"""Cuts the games' short sound effects out of the free recordings of docs/SOUNDS.md and writes assets/sounds/*.ogg.

  python3 -I games/sounds/make_sounds.py <folder with the downloaded recordings> [--out assets/sounds]

Needs numpy and ffmpeg. The recordings are not in the repo; docs/SOUNDS.md has the page of each. Every effect: one channel, 32 kHz, no rumble below its
own low cut, faded in and out, and one loudness (the loudest 100 ms at -20 dBFS RMS, no peak above -3 dBFS). No music, nothing made by a service.
"""
import subprocess, sys, tempfile
from pathlib import Path
import numpy as np

SR = 32000
LOUD, PEAK = -20.0, -3.0
# name: (file, [(from, to[, speed]) seconds, joined with a crossfade], crossfade, fade in, fade out, low cut Hz)
CUTS = {
    "tile1":    ("fs/197867.ogg", [(2.30, 2.62)], 0, .004, .12, 90),
    "tile2":    ("fs/197867.ogg", [(5.43, 5.78)], 0, .004, .12, 90),
    "tile3":    ("fs/197867.ogg", [(7.39, 7.72)], 0, .004, .12, 90),
    "shuffle":  ("fs/197868.ogg", [(8.60, 10.10)], 0, .06, .30, 90),
    "draw":     ("fs/197868.ogg", [(0.28, 0.80)], 0, .02, .15, 90),
    "howl":     ("fs/500646.ogg", [(40.52, 41.75, .94), (45.75, 48.00)], .50, .10, .45, 200),
    "crickets": ("crickets/crickets_1.mp3", [(4.0, 5.7)], 0, .30, .60, 1200),
    "rooster":  ("fs/435508.ogg", [(0.0, 2.1)], 0, .01, .20, 200),
    "flip":     ("casino/Audio/card-place-1.ogg", [(0.0, 0.40)], 0, .002, .10, 120),
    "tap":      ("fs/369710.ogg", [(0.0, 0.30)], 0, .004, .12, 90),
}


def load(path):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-nostdin", "-i", str(path), "-ac", "1", "-ar", str(SR), "-f", "f32le", "-"], capture_output=True, check=True).stdout
    return np.frombuffer(raw, "<f4").astype(float)


def low_cut(x, hz):
    """a soft high-pass in the frequency domain: nothing below hz/2, all of it above hz"""
    n = len(x) + SR // 2
    f = np.fft.rfftfreq(n, 1 / SR)
    return np.fft.irfft(np.fft.rfft(x, n) * np.clip((f - hz / 2) / (hz / 2), 0, 1), n)[:len(x)]


def loudest(x):
    w = min(len(x), SR // 10)
    e = np.convolve(x * x, np.ones(w) / w, "valid")
    return 10 * np.log10(e.max() + 1e-12)


def peak(x):
    return 20 * np.log10(np.abs(x).max() + 1e-12)


def level(x):
    x = x * 10 ** ((LOUD - loudest(x)) / 20)
    top = 10 ** (PEAK / 20)
    if np.abs(x).max() > top:            # a sharp hit: its first milliseconds are rounded off, the rest keeps the loudness
        knee = top * .6
        a = np.abs(x)
        x = np.where(a > knee, np.sign(x) * (knee + (top - knee) * np.tanh((a - knee) / (top - knee))), x)
    return x


def make(src, name):
    file, parts, cross, fade_in, fade_out, hz = CUTS[name]
    x = low_cut(load(src / file), hz)
    out = None
    for a, b, *speed in parts:
        p = x[int(a * SR):int(b * SR)]
        if speed:       # the wolf's first note falls a little before the long middle that is left out: played this much slower it meets the last part's pitch
            p = np.interp(np.arange(0, len(p) - 1, speed[0]), np.arange(len(p)), p)
        if out is None:
            out = p
            continue
        n = int(cross * SR)
        t = np.linspace(0, np.pi / 2, n)
        out = np.concatenate([out[:-n], out[-n:] * np.cos(t) + p[:n] * np.sin(t), p[n:]])
    out = out.copy()
    i, o = int(fade_in * SR), int(fade_out * SR)
    out[:i] *= np.linspace(0, 1, i) ** 2
    out[-o:] *= np.linspace(1, 0, o) ** 2
    return level(out)


def write(path, x):
    with tempfile.NamedTemporaryFile(suffix=".f32") as t:
        t.write(np.clip(x, -1, 1).astype("<f4").tobytes()); t.flush()
        subprocess.run(["ffmpeg", "-v", "error", "-nostdin", "-y", "-f", "f32le", "-ar", str(SR), "-ac", "1", "-i", t.name, "-map_metadata", "-1", "-c:a", "libvorbis",
                        "-q:a", "3", "-fflags", "+bitexact", "-flags:a", "+bitexact", str(path)], check=True)


def main():
    src = Path(sys.argv[1]).resolve()
    out = Path(sys.argv[sys.argv.index("--out") + 1]) if "--out" in sys.argv else Path(__file__).resolve().parents[2] / "assets/sounds"
    out.mkdir(parents=True, exist_ok=True)
    total = 0
    print("%-9s %7s %8s %9s %7s" % ("name", "seconds", "peak dB", "loud dB", "bytes"))
    for name in CUTS:
        write(out / (name + ".ogg"), make(src, name))
        y = load(out / (name + ".ogg")); size = (out / (name + ".ogg")).stat().st_size; total += size
        print("%-9s %7.2f %8.1f %9.1f %7d" % (name, len(y) / SR, peak(y), loudest(y), size))
    print("total", total)


if __name__ == "__main__":
    main()
