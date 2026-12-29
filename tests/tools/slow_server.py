#!/usr/bin/env python3
"""A sound server for one line's troubles (tests/radio_join_test.py, tester/auto/ci/matrix/s31_slownet.py): the same endless or long sound at a chosen speed.
  python3 tests/tools/slow_server.py PORT        (0: any port; it prints «PORT n»)
The sound is made here: MP3 frames of silence, each with its own number in the bytes no player reads, so a test sees a frame that is missing or comes
twice. With SOUND=file.mp3 (a tone by ffmpeg, 44.1 kHz, no tags) that sound goes round instead. Never a recitation.
  /file-128.mp3?secs=1800 (or /file-128/001.mp3)   a file with a length and byte ranges      /radio-128   an endless station, the last BURST seconds sent again to each new listener
  /hls-128/list.m3u8       four-second pieces, a window of twelve seconds      /go/radio-128   an http redirect to it
The line, for everything at once, by /set?…  (nothing named: as it was; /set?reset=1: a good line)
  kbps=64          speed of the line (0: no limit)     swing=30        the speed goes from this to kbps and back every 10 s
  first=8          seconds before the first byte       stop=20         the line is silent for so many seconds from now, connections stay
  cut=1            every connection is cut now         down=20         cut, and no connection for so many seconds
  early=200000     the next file answer ends after so many bytes, though it promised more
/state: what was asked, as JSON."""
import json
import os
import re
import socket
import struct
import sys
import threading
import time
import urllib.parse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

BURST = float(os.environ.get("BURST", "8"))
QUEUE = 512 * 1024   # a listener further behind than this is let go, as Icecast does
RATES = {64: 5, 128: 9, 48: 3, 96: 7}
SAMPLES, HZ = 1152, 44100
SOUND = open(os.environ["SOUND"], "rb").read() if os.environ.get("SOUND") else None
T0 = time.monotonic() - 3600   # the station has been on for an hour
LOCK = threading.Condition()
GOOD = dict(kbps=0.0, swing=0.0, first=0.0, stop=0.0, down=0.0, early=0, era=0)
L = dict(GOOD)
LOG = []
bucket = [0.0, time.monotonic()]


def frame_bytes(kbps, i):
    """where frame i begins (the padding keeps the rate exact)"""
    return i * 144 * kbps * 1000 // HZ


def frame(kbps, i):
    size = frame_bytes(kbps, i + 1) - frame_bytes(kbps, i)
    pad = size - 144 * kbps * 1000 // HZ
    head = bytes([0xFF, 0xFB, RATES[kbps] << 4 | pad << 1, 0xC4])   # one channel, 44.1 kHz; 17 zero bytes of side information: silence
    return (head + bytes(17) + b"URTV" + struct.pack(">I", i)).ljust(size, b"\x55")


def sound(kbps, at, n):
    if SOUND:
        at %= len(SOUND)
        return (SOUND[at:] + SOUND * (n // len(SOUND) + 1))[:n]
    i = at * HZ // (144 * kbps * 1000)
    while frame_bytes(kbps, i) > at:
        i -= 1
    out, start = b"", frame_bytes(kbps, i)
    while len(out) < at - start + n:
        out += frame(kbps, i)
        i += 1
    return out[at - start:at - start + n]


def speed(now):
    k = L["kbps"]
    if L["swing"] and int(now / 10) % 2:
        k = L["swing"]
    return k * 125


class Cut(Exception):
    pass


def line(n, era):
    """waits until the line may carry up to n bytes; the one line is shared by all connections"""
    with LOCK:
        while True:
            now = time.monotonic()
            if L["era"] != era:
                raise Cut
            v = speed(now)
            if now >= L["stop"]:
                if not v:
                    return n
                bucket[0] = min(v / 5, bucket[0] + (now - bucket[1]) * v)
                bucket[1] = now
                if bucket[0] >= min(n, 256):
                    k = int(min(n, bucket[0]))
                    bucket[0] -= k
                    return k
            else:
                bucket[0], bucket[1] = 0.0, now
            LOCK.wait(0.02)


class Door(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, *a):
        pass

    def setup(self):
        self.request.setsockopt(socket.SOL_SOCKET, socket.SO_SNDBUF, 8192)   # what this machine holds for the line would hide its speed
        self.request.setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)
        super().setup()

    def give(self, kind, length, more, code=200, **h):
        self.send_response(code)
        self.send_header("Content-Type", kind)
        if length is None:
            self.send_header("Connection", "close")
            self.close_connection = True
        else:
            self.send_header("Content-Length", str(length))
        for k, v in h.items():
            self.send_header(k.replace("_", "-"), v)
        self.end_headers()
        if more and self.command != "HEAD":
            more()

    def send(self, data):
        while data:
            k = line(min(len(data), 1024), self.era)
            self.wfile.write(data[:k])
            data = data[k:]

    def do_HEAD(self):
        self.do_GET()

    def do_GET(self):
        u = urllib.parse.urlparse(self.path)
        q = {k: v[0] for k, v in urllib.parse.parse_qs(u.query).items()}
        if u.path == "/set":
            now = time.monotonic()
            with LOCK:
                if "reset" in q:
                    L.update({k: v for k, v in GOOD.items() if k != "era"})
                    LOG.clear()
                for k in ("kbps", "swing", "first"):
                    if k in q:
                        L[k] = float(q[k])
                if "stop" in q:
                    L["stop"] = now + float(q["stop"])
                if "early" in q:
                    L["early"] = int(q["early"])
                if "down" in q:
                    L["down"] = now + float(q["down"])
                if "cut" in q or "down" in q:
                    L["era"] += 1
                LOCK.notify_all()
            return self.give("text/plain", 0, None)
        if u.path == "/state":
            data = json.dumps(LOG).encode()
            return self.give("application/json", len(data), lambda: self.wfile.write(data))
        self.era = L["era"]
        LOG.append([round(time.monotonic() - T0, 2), self.command, self.path, self.headers.get("Range", ""), self.headers.get("Icy-MetaData", "")])
        try:
            if time.monotonic() < L["down"]:
                raise Cut
            if L["first"]:
                time.sleep(L["first"])
            self.play(u.path, q)
        except (Cut, OSError):
            self.close_connection = True
            try:
                self.connection.shutdown(socket.SHUT_RDWR)
            except OSError:
                pass

    def play(self, path, q):
        if path.startswith("/go/"):
            return self.give("text/plain", 0, None, 302, Location=path[3:])
        m = re.fullmatch(r"/(file|radio|hls)-(\d+)(\.mp3|/list\.m3u8|/(\d+)\.mp3)?", path)
        if not m or int(m[2]) not in RATES:
            return self.give("text/plain", 0, None, 404)
        kbps = int(m[2])
        bps = kbps * 125
        head = lambda: int((time.monotonic() - T0) * bps)
        if m[1] == "file":
            size = frame_bytes(kbps, int(float(q.get("secs", 1800)) * HZ / SAMPLES))
            r = re.fullmatch(r"bytes=(\d+)-(\d*)", self.headers.get("Range", ""))
            a = int(r[1]) if r else 0
            if a >= size:
                return self.give("text/plain", 0, None, 416, Content_Range=f"bytes */{size}")
            z = min(size, int(r[2]) + 1 if r and r[2] else size)
            early, L["early"] = L["early"], 0

            def body(at=a):
                end = min(z, a + early) if early else z
                while at < end:
                    d = sound(kbps, at, min(8192, end - at))
                    self.send(d)
                    at += len(d)
                if early:
                    raise Cut
            h = dict(Accept_Ranges="bytes")
            if r:
                h["Content_Range"] = f"bytes {a}-{z - 1}/{size}"
            return self.give("audio/mpeg", z - a, body, 206 if r else 200, **h)
        if m[1] == "radio":
            def body():
                at = head() - int(BURST * bps)
                while True:
                    n = head() - at
                    if n > QUEUE:
                        raise Cut
                    if n < 512:
                        with LOCK:
                            if L["era"] != self.era:
                                raise Cut
                        time.sleep(0.02)
                        continue
                    d = sound(kbps, at, min(n, 2048))
                    self.send(d)
                    at += len(d)
            return self.give("audio/mpeg", None, body, icy_br=str(kbps))
        per = 4 * HZ // SAMPLES + 1   # frames of one piece
        now = int((time.monotonic() - T0) * HZ / SAMPLES) // per
        if m[4]:
            i = int(m[4])
            if not now - 4 <= i < now:
                return self.give("text/plain", 0, None, 404)
            a = frame_bytes(kbps, i * per)
            d = sound(kbps, a, frame_bytes(kbps, (i + 1) * per) - a)
            return self.give("audio/mpeg", len(d), lambda: self.send(d))
        secs = per * SAMPLES / HZ
        d = ("#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-TARGETDURATION:5\n#EXT-X-MEDIA-SEQUENCE:%d\n" % (now - 3) + "".join(f"#EXTINF:{secs:.3f},\n{i}.mp3\n" for i in range(now - 3, now))).encode()
        self.give("application/vnd.apple.mpegurl", len(d), lambda: self.send(d))


if __name__ == "__main__":
    s = ThreadingHTTPServer(("127.0.0.1" if os.environ.get("LOCAL", "1") == "1" else "0.0.0.0", int(sys.argv[1]) if len(sys.argv) > 1 else 0), Door)
    s.daemon_threads = True
    print("PORT", s.server_address[1], flush=True)
    s.serve_forever()
