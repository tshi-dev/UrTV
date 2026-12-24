#!/usr/bin/env python3
"""4.5 the iftar cannon (android/launcher/src/main/res/raw/iftar_cannon.ogg): made here, from nothing but numbers, so it is our own and given
away under CC0 1.0. One deep, soft, far boom: a low note that falls from 92 to 46 Hz with its overtones (a TV's small speakers have nothing under 80 Hz),
the air's rumble as filtered noise, a slow start (no crack), and one echo from the hills. Never frightening and quieter than an adhan: its loudest tenth of a
second is at -22 dBFS RMS, no peak over -9 dBFS (tests/iftar_cannon_test.py measures both).

    python3 .github/tools/make_iftar_cannon.py
"""
import subprocess
import sys
import tempfile
import wave
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "android/launcher/src/main/res/raw/iftar_cannon.ogg"
RATE, SECONDS = 32000, 2.5
RMS, PEAK = 10 ** (-22 / 20), 10 ** (-9 / 20)


def soft(x, hz):   # a one pole low pass, twice
    a = 1 - np.exp(-2 * np.pi * hz / RATE)
    for _ in range(2):
        y = np.empty_like(x)
        s = 0.0
        for i, v in enumerate(x):
            s += a * (v - s)
            y[i] = s
        x = y
    return x


def boom(n):
    t = np.arange(n) / RATE
    f = 46 + 46 * np.exp(-t / 0.10)
    turn = 2 * np.pi * np.cumsum(f) / RATE
    body = np.sin(turn) * np.exp(-t / 0.55) + 0.80 * np.sin(2 * turn) * np.exp(-t / 0.46) + 0.45 * np.sin(3 * turn + 0.4) * np.exp(-t / 0.34) + 0.16 * np.sin(4 * turn + 1) * np.exp(-t / 0.24)
    air = soft(np.random.default_rng(1448).standard_normal(n), 300)
    air = air / np.abs(air).max() * np.exp(-t / 0.50)
    return (body + 0.9 * air) * (1 - np.exp(-t / 0.014)) ** 2


def level(x):   # the loudest tenth of a second
    w = RATE // 10
    return max(np.sqrt(np.mean(x[i:i + w] ** 2)) for i in range(0, len(x) - w, w // 4))


def main():
    n = int(RATE * SECONDS)
    x = boom(n)
    far = int(0.34 * RATE)
    x[far:] += 0.20 * soft(boom(n - far), 260)
    x *= np.minimum(1, (n - np.arange(n)) / (0.5 * RATE)) ** 1.5   # to nothing by the end
    x = soft(x, 1100)
    x *= RMS / level(x)
    x *= min(1, PEAK / np.abs(x).max())
    with tempfile.TemporaryDirectory() as tmp:
        wav = Path(tmp) / "c.wav"
        with wave.open(str(wav), "wb") as w:
            w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
            w.writeframes((x * 32767).astype("<i2").tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav), "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", "-c:a", "libvorbis", "-q:a", "3", str(OUT)], check=True)
    print(OUT.relative_to(ROOT), OUT.stat().st_size, "bytes")


if __name__ == "__main__":
    sys.exit(main())
