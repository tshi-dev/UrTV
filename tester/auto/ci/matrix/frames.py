"""Every picture of a screen recording, one by one (s37_blind_made, R-1770): does the TV show anything that is neither the picture before nor the one after? A soft change from the one to the other is
fine at each moment of it; black, or another photo for a moment, is not.   python3 frames.py film.mp4 [near]"""
import re
import shutil
import subprocess
import sys

W, H = 64, 36
LIMIT = 4.0   # how far (0 to 255, the mean of the picture) a frame may lie outside what is between the two. The film of the owner's TV with the first cure: standing still 0.6, the apps not there yet 6 to 7, black and the other photo 38 to 42


def tool():
    """ffmpeg, put on GitHub's own machine when it is not there"""
    if not shutil.which("ffmpeg"):
        subprocess.run("sudo -n apt-get update -q && sudo -n apt-get install -y -q ffmpeg", shell=True, capture_output=True, timeout=300)
    return shutil.which("ffmpeg")


def read(film):
    """[(second, the picture's bytes)], each frame of the film as it was recorded"""
    r = subprocess.run([tool(), "-hide_banner", "-i", film, "-vf", f"scale={W}:{H}:flags=area,format=rgb24,showinfo", "-vsync", "passthrough", "-f", "rawvideo", "-"], capture_output=True, timeout=120)
    at = [float(x) for x in re.findall(r"\bpts_time:\s*([\d.]+)", r.stderr.decode("utf-8", "replace"))]
    n = W * H * 3
    return [(at[i], r.stdout[i * n:(i + 1) * n]) for i in range(min(len(at), len(r.stdout) // n))]


def outside(p, a, b):
    """how far a picture lies outside what is between two others"""
    return sum(max(0, min(x, y) - z, z - max(x, y)) for z, x, y in zip(p, a, b)) / len(p)


def judge(frames, near=False):
    """(good, how many ms something else stood there, the worst distance, when). near: the film begins with another app; looked at from the first picture that is like the last one"""
    if len(frames) < 2:
        return True, 0, 0.0, 0.0   # nothing moved at all
    last = frames[-1][1]
    if near:
        i = next(i for i, (_, p) in enumerate(frames) if outside(p, last, last) <= LIMIT)
        frames = frames[i:]
    first = frames[0][1]
    ms = worst = when = 0
    for i, (t, p) in enumerate(frames[:-1]):
        d = outside(p, first, last)
        if d > LIMIT:
            ms += (frames[i + 1][0] - t) * 1000
        if d > worst:
            worst, when = d, t
    return ms == 0, round(ms), round(worst, 1), round(when, 2)


if __name__ == "__main__":
    f = read(sys.argv[1])
    print(len(f), "frames", judge(f, "near" in sys.argv[2:]))
