"""For the fake TVs' own build only (s31_slownet): the sound server of this machine (tests/tools/slow_server.py, 10.0.2.2:8124) as one more reciter and four
more stations, and the app may reach it over plain http. Runs after the step that opens 10.0.2.2 in network_security_config.xml. Never on a tree that is released."""
import json

Q = "android/launcher/src/main/assets/quran/"
AT = "http://10.0.2.2:8124"
d = json.load(open(Q + "stations.json", encoding="utf-8"))
for p in ("/radio-128", "/radio-64", "/hls-128/list.m3u8", "/go/radio-128"):
    d["stations"].append({"name": "test " + p, "en": "test " + p, "url": AT + p, "live": True})
json.dump(d, open(Q + "stations.json", "w", encoding="utf-8"), ensure_ascii=False, indent=1)
d = json.load(open(Q + "reciters.json", encoding="utf-8"))
d["reciters"].append({"id": "slownet", "name": "test", "en": "test", "server": AT + "/file-128/", "surahs": 114})
json.dump(d, open(Q + "reciters.json", "w", encoding="utf-8"), ensure_ascii=False, indent=1)
S = "android/launcher/src/main/java/sa/urtv/home/tilawah/StreamUrl.java"
t = open(S, encoding="utf-8").read()
was = 'return h.equals("radiojar.com")'
assert t.count(was) == 1
open(S, "w", encoding="utf-8").write(t.replace(was, 'return h.equals("10.0.2.2") || h.equals("radiojar.com")'))
N = open("android/launcher/src/main/res/xml/network_security_config.xml", encoding="utf-8").read()
assert "10.0.2.2" in N, "run it after the step that opens 10.0.2.2"
print("the slow sound server is in this build")
