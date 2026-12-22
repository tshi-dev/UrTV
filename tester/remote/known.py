"""The known good client (tronikos/androidtvremote2, Apache-2.0) against the same fake TV, to compare with RemoteProof.java."""
import asyncio, logging, os, sys
from androidtvremote2 import AndroidTVRemote
logging.basicConfig(level=logging.DEBUG, stream=sys.stdout)

async def main():
    r = AndroidTVRemote("UrTV", "known-cert.pem", "known-key.pem", "127.0.0.1")
    await r.async_generate_cert_if_missing()
    await r.async_start_pairing()
    open("known-ready", "w").close()
    while not os.path.exists("known-go"): await asyncio.sleep(.5)
    await r.async_finish_pairing(open("known-code").read().strip())
    print("PAIRED")
    for i in range(8):
        try:
            await r.async_connect(); print("CONNECTED", r.device_info); break
        except Exception as e: print("try", i + 1, repr(e)); await asyncio.sleep(2)
    else: return
    r.send_key_command("HOME"); await asyncio.sleep(2); print("KEY SENT", r.current_app); r.disconnect()

try: asyncio.run(main())
except BaseException as e: print("FAILED", repr(e))
print("END", flush=True)
