"""A TV's own adb for an emulator whose adbd talks to the computer only (Android 11 and older images): the TV's port 5555 (adb reverse) ends here, and every
«shell:» or «exec:» the app opens goes to the same TV through the computer's adb, as the same shell user. Only the «Allow USB debugging?» question is missing."""
import socket
import struct
import subprocess
import threading

CNXN, OPEN, OKAY, CLSE, WRTE = 0x4e584e43, 0x4e45504f, 0x59414b4f, 0x45534c43, 0x45545257
HERE, SERVER = 5556, 5037


def recv(s, n):
    b = b""
    while len(b) < n:
        d = s.recv(n - len(b))
        if not d:
            raise EOFError
        b += d
    return b


def service(name):
    """a service of the TV through the computer's adb server"""
    s = socket.create_connection(("127.0.0.1", SERVER))
    for q in ("host:transport-any", name):
        b = q.encode()
        s.sendall(b"%04x" % len(b) + b)
        if recv(s, 4) != b"OKAY":
            s.close()
            return None
    return s


def client(c):
    lock, streams, acks = threading.Lock(), {}, {}

    def send(cmd, a, b, data=b""):
        with lock:
            c.sendall(struct.pack("<6I", cmd, a, b, len(data), sum(data) & 0xffffffff, cmd ^ 0xffffffff) + data)

    def pump(me, peer, s):
        try:
            while True:
                d = s.recv(4096)
                if not d:
                    break
                acks[me].clear()
                send(WRTE, me, peer, d)
                acks[me].wait(60)
        except OSError:
            pass
        try:
            send(CLSE, me, peer)
        except OSError:
            pass
        streams.pop(me, None)

    n = 0
    try:
        while True:
            cmd, a, b, size, _, _ = struct.unpack("<6I", recv(c, 24))
            data = recv(c, size)
            if cmd == CNXN:
                send(CNXN, 0x01000001, 256 * 1024, b"device::\0")
            elif cmd == OPEN:
                s = service(data.rstrip(b"\0").decode())
                if s is None:
                    send(CLSE, 0, a)
                    continue
                n += 1
                streams[n], acks[n] = s, threading.Event()
                send(OKAY, n, a)
                threading.Thread(target=pump, args=(n, a, s), daemon=True).start()
            elif cmd == WRTE and b in streams:
                streams[b].sendall(data)
                send(OKAY, b, a)
            elif cmd == OKAY and b in acks:
                acks[b].set()
            elif cmd == CLSE and b in streams:
                streams.pop(b).close()
    except (EOFError, OSError):
        pass
    for s in list(streams.values()):
        s.close()
    c.close()


def up():
    """the TV's port leads here (again after every start of the TV)"""
    subprocess.run(["adb", "reverse", "tcp:5555", f"tcp:{HERE}"], capture_output=True, timeout=30)


def start():
    l = socket.socket()
    l.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    l.bind(("127.0.0.1", HERE))
    l.listen(8)

    def loop():
        while True:
            threading.Thread(target=client, args=(l.accept()[0],), daemon=True).start()
    threading.Thread(target=loop, daemon=True).start()
    up()
