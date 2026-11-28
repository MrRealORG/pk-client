#!/usr/bin/env python3
"""
PK Launcher bridge MOCK — lets you test PK Client's bridge without PK Launcher.

Mirrors the real launcher server (PK-Launcher packages/app-lib/src/api/pk_bridge/{server,protocol}.rs,
protocol 2: pk.profile, pk.players.lookup, client.settings): 127.0.0.1 only, path /pk-client, any Origin header refused, token in ?token= or X-PK-Token,
first message must be `hello` with the same token and client "pk-client" within 5 s, then `hello.ok`.
Unknown types are ignored. It also pushes demo data so every in-game screen has something to show.

  pip install websockets          # tested with websockets 17
  python3 pk_bridge_mock.py       # prints the JVM args / env vars to give the game
  python3 pk_bridge_mock.py --port 47800 --token devtoken

Then start the game with:
  -Dpk.bridge.port=<port> -Dpk.bridge.token=<token>     (or PK_BRIDGE_PORT / PK_BRIDGE_TOKEN env vars)

Type into this terminal while the game is connected:
  coins 1234 | party | noparty | speak <name> | chat <text> | theme <#RRGGBB>
  pk signin|signout | role <owner|admin|mod|creator|member> | level <n> | settings <module> <on|off>
  lookupfail on|off | quit
"""
import functools
import argparse, asyncio, base64, json, secrets, sys, time, struct, zlib
from urllib.parse import urlparse, parse_qs
print = functools.partial(print, flush=True)

from websockets.asyncio.server import serve

PROTOCOL_VERSION = 2
MIN_PROTOCOL_VERSION = 1
FEATURES = ["profile", "skin.get", "skin.apply", "account.list", "account.switch", "theme", "news",
            "quickjoin", "coins", "game.status", "party", "voice.control", "party.chat",
            "pk.profile", "pk.players", "client.settings"]
VOICE_ACTIONS = {"mute", "unmute", "toggle_mute", "deafen", "undeafen", "toggle_deafen",
                 "ptt_down", "ptt_up", "mode_ptt", "mode_open"}
REASON = {
    "too_big": "That skin file is too big.", "bad_base64": "That file isn't a PNG skin.",
    "not_png": "That file isn't a PNG skin.", "missing_png": "That file isn't a PNG skin.",
    "bad_size": "Skins must be 64×64 or 64×32 pixels.", "bad_action": "That voice control isn't supported.",
    "bad_chat": "Party messages must be 1–500 characters.", "bad_uuid": "That account wasn't found.",
    "unknown_account": "That account isn't saved in PK Launcher.",
    "bad_token": "PK Launcher didn't recognise this game.",
    "old_client": "Update PK Client to connect to this PK Launcher.",
    "bad_settings": "Those PK Client settings couldn't be saved.",
    "too_many": "Ask about at most 100 players at a time.",
    "lookup_failed": "Couldn't reach PK servers to look up players. Try again soon.",
}
MAX_SETTINGS = 64 * 1024
API = "https://pk-api.pklauncher.workers.dev"


def norm_uuid(u):
    """Dashed or undashed Minecraft UUID -> undashed lowercase, or None."""
    if not isinstance(u, str): return None
    h = u.replace("-", "").lower()
    dashes = len(u) - len(h)
    if len(h) != 32 or dashes not in (0, 4) or any(c not in "0123456789abcdef" for c in h): return None
    return h


def err(code, for_type, id_=None):
    o = {"type": "error", "for": for_type, "code": code, "message": REASON.get(code, "Something went wrong.")}
    if id_: o["id"] = id_
    return o


def tiny_png(w=64, h=64):
    """A valid all-red 64x64 RGBA PNG so skin/skin.changed carry a real image."""
    raw = b"".join(b"\x00" + b"\xF2\x33\x3F\xFF" * w for _ in range(h))
    def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))


class Mock:
    def __init__(self, port, token):
        self.port, self.token = port, token
        self.clients = set()
        self.coins = 250
        self.accounts = [
            {"uuid": "61699b2ed3274a019f1e0ea8c3f06bc6", "name": "PKDev", "type": "microsoft", "active": True},
            {"uuid": "069a79f444e94726a5befca90e38aaf5", "name": "Notch", "type": "microsoft", "active": False},
        ]
        self.theme = {"tokens": {"accent": "#F2333F", "background": "#1B1D21", "panel": "#24272C",
                                 "text": "#FFFFFF", "muted": "#9AA0A6"}, "reduceMotion": False}
        self.you = {"inVoice": True, "muted": False, "deafened": False, "mode": "open"}
        self.in_party = True
        self.members = [
            {"name": "PKDev", "host": True, "me": True, "speaking": False, "mic": "on", "deafened": False, "screen": False},
            {"name": "Ayyan", "host": False, "me": False, "speaking": True, "mic": "on", "deafened": False, "screen": False},
            {"name": "Rohxama", "host": False, "me": False, "speaking": False, "mic": "muted", "deafened": False, "screen": True},
        ]
        self.chat = [{"name": "Ayyan", "body": "join bedwars?", "ts": int(time.time() * 1000)}]
        # ---- protocol 2 ----
        self.pk_signed_in = True
        self.pk = {"pkUsername": "PKDev_01", "role": "owner", "level": 7, "seasonLevel": 3, "badges": ["founder"],
                   "skinUrl": f"{API}/v1/u/PKDev_01/skin", "skinPng": None, "slim": False,
                   "mcUuid": self.accounts[0]["uuid"],
                   "party": [
                       {"pkUsername": "Ayyan_PK", "mcUuid": "853c80ef3c3749fdaa49938b674adae6", "mcName": "Ayyan", "role": "mod", "leader": True},
                       {"pkUsername": "Rohxama", "mcUuid": "4566e69fc90748ee8d71d7ba5aa00d20", "mcName": "Rohxama", "role": "creator", "leader": False},
                   ]}
        # Minecraft UUID -> public PK player (what POST /v1/players/lookup would answer)
        self.pk_players = {
            "853c80ef3c3749fdaa49938b674adae6": {"pkUsername": "Ayyan_PK", "role": "mod", "level": 12, "slim": False,
                                                 "skinUrl": f"{API}/v1/u/Ayyan_PK/skin"},
            "4566e69fc90748ee8d71d7ba5aa00d20": {"pkUsername": "Rohxama", "role": "creator", "level": 4, "slim": True,
                                                 "skinUrl": None},
            "069a79f444e94726a5befca90e38aaf5": {"pkUsername": "NotchPK", "role": "admin", "level": 99, "slim": False,
                                                 "skinUrl": None},
        }
        self.settings = {"version": 1, "preset": "pvp",
                         "modules": {"fps_counter": {"enabled": True, "settings": {"showLow": True}},
                                     "pk_nametags": {"enabled": True}},
                         "keybinds": {"pk_menu": "RIGHT_SHIFT", "smooth_zoom": "C"},
                         "hud": {"fps_counter": {"x": 0.02, "y": 0.03, "scale": 1.0, "enabled": True}}}
        self.lookup_fail = False
        self.lookups = 0

    # ---- launcher -> client payloads (shapes copied from protocol.rs / pk-client.js / party.js) ----
    def party_state(self):
        if not self.in_party:
            return {"type": "party.state", "inParty": False, "size": 0, "max": 5, "members": [],
                    "you": self.you, "chat": [], "overlay": {"fps": True, "ping": True, "party": True, "chat": True, "corner": "tl"}}
        return {"type": "party.state", "inParty": True, "size": len(self.members), "max": 5, "members": self.members,
                "you": self.you, "chat": self.chat[-5:],
                "overlay": {"fps": True, "ping": True, "party": True, "chat": True, "corner": "tl"}}

    def shared(self, t):
        return {
            "theme.get": dict(type="theme", **self.theme),
            "news.list": {"type": "news.list", "items": [{"title": "PK Client mock is running", "date": time.strftime("%Y-%m-%d")}]},
            "quickjoin.list": {"type": "quickjoin.list", "servers": [{"name": "Hypixel", "address": "mc.hypixel.net"}]},
            "coins.get": {"type": "coins", "balance": self.coins},
            "party.get": self.party_state(),
            "pk.profile.get": self.pk_profile(),
            "client.settings.get": self.client_settings(),
        }.get(t)

    def pk_profile(self, changed=False):
        t = "pk.profile.changed" if changed else "pk.profile"
        if not self.pk_signed_in: return {"type": t, "signedIn": False}
        return {"type": t, "signedIn": True, **self.pk}

    def client_settings(self):
        return {"type": "client.settings", "settings": self.settings}

    async def push(self, msg):
        for ws in list(self.clients):
            try: await ws.send(json.dumps(msg))
            except Exception: pass

    # ---- handshake gate (check_upgrade + instance_for_token) ----
    def gate(self, connection, request):
        u = urlparse(request.path)
        if u.path != "/pk-client" or "Origin" in request.headers:
            return connection.respond(403, "Forbidden\n")
        host = request.headers.get("Host")
        if host and host.lower() not in (f"127.0.0.1:{self.port}", f"localhost:{self.port}", f"[::1]:{self.port}"):
            return connection.respond(403, "Forbidden\n")
        tok = request.headers.get("X-PK-Token") or (parse_qs(u.query).get("token") or [None])[0]
        if not tok or not secrets.compare_digest(tok, self.token):
            return connection.respond(403, "Forbidden\n")
        return None

    async def handler(self, ws):
        try:
            raw = await asyncio.wait_for(ws.recv(), 5)
            hello = json.loads(raw)
        except Exception:
            hello = {}
        if not (hello.get("type") == "hello" and hello.get("client") == "pk-client"
                and secrets.compare_digest(str(hello.get("token", "")), self.token)):
            await ws.send(json.dumps(err("bad_token", "hello"))); await ws.close(); return
        proto = hello.get("protocol", 1)
        if proto < MIN_PROTOCOL_VERSION:
            await ws.send(json.dumps(err("old_client", "hello"))); await ws.close(); return
        print(f"[mock] connected: PK Client {hello.get('version')} on MC {hello.get('minecraft')} (protocol {proto})")
        await ws.send(json.dumps({"type": "hello.ok", "protocol": PROTOCOL_VERSION, "minProtocol": MIN_PROTOCOL_VERSION,
                                  "launcher": "pk-launcher", "launcherVersion": "mock-0.0.0",
                                  "instanceId": "mock-instance", "features": FEATURES}))
        self.clients.add(ws)
        # the real launcher pushes the shared settings right after a game connects
        await ws.send(json.dumps(self.client_settings()))
        try:
            async for raw in ws:
                for reply in self.dispatch(raw, ws):
                    await ws.send(json.dumps(reply))
        finally:
            self.clients.discard(ws)
            print("[mock] disconnected")

    def dispatch(self, raw, sender=None):
        if len(raw) > 1024 * 1024: return []
        try: m = json.loads(raw)
        except Exception: return []
        if not isinstance(m, dict) or not isinstance(m.get("type"), str): return []
        t, id_ = m["type"], m.get("id")
        s = self.shared(t)
        if s is not None: return [s]
        if t == "ping": return [{"type": "pong", **({"id": id_} if id_ else {})}]
        if t == "profile.get":
            a = self.accounts[0]
            return [{"type": "profile", "name": a["name"], "uuid": a["uuid"], "accountType": "microsoft", "online": True,
                     "skinUrl": None, "slim": False, "capeUrl": None, "capes": []}]
        if t == "skin.get":
            return [{"type": "skin", "png": base64.b64encode(tiny_png()).decode(), "slim": False, "name": "PKDev"}]
        if t == "account.list": return [{"type": "account.list", "accounts": self.accounts}]
        if t == "skin.apply":
            b64 = str(m.get("png", "")).removeprefix("data:image/png;base64,")
            try: png = base64.b64decode(b64, validate=True)
            except Exception: return [err("bad_base64", t, id_)]
            if len(png) > 256 * 1024: return [err("too_big", t, id_)]
            if png[:8] != b"\x89PNG\r\n\x1a\n" or png[12:16] != b"IHDR": return [err("not_png", t, id_)]
            w, h = struct.unpack(">II", png[16:24])
            if (w, h) not in ((64, 64), (64, 32)): return [err("bad_size", t, id_)]
            asyncio.get_event_loop().create_task(self.push(
                {"type": "skin.changed", "png": base64.b64encode(png).decode(), "slim": bool(m.get("slim")), "name": "PKDev"}))
            return [{"type": "skin.apply.result", "id": id_, "ok": True, "message": "Skin changed. Others see it after you rejoin."}]
        if t == "account.switch":
            u = str(m.get("uuid", "")).replace("-", "").lower()
            acc = next((a for a in self.accounts if a["uuid"] == u), None)
            if not acc: return [err("unknown_account", t, id_)]
            for a in self.accounts: a["active"] = a is acc
            return [{"type": "account.switch.result", "id": id_, "ok": True, "relaunchRequired": True, "name": acc["name"],
                     "message": f"Switched to {acc['name']} in PK Launcher. Restart the game to play as them."}]
        if t == "game.status":
            print(f"[mock] game.status server={m.get('server')} fps={m.get('fps')} screen={m.get('screen')} ping={m.get('ping')}")
            return []
        if t == "voice.control":
            a = m.get("action")
            if a not in VOICE_ACTIONS: return [err("bad_action", t, id_)]
            y = self.you
            if a in ("mute", "unmute", "toggle_mute"): y["muted"] = a == "mute" or (a == "toggle_mute" and not y["muted"])
            if a in ("deafen", "undeafen", "toggle_deafen"): y["deafened"] = a == "deafen" or (a == "toggle_deafen" and not y["deafened"])
            if a in ("mode_ptt", "mode_open"): y["mode"] = "ptt" if a == "mode_ptt" else "open"
            print(f"[mock] voice.control {a}")
            asyncio.get_event_loop().create_task(self.push(self.party_state()))
            return []
        if t == "party.chat":
            body = str(m.get("body", "")).strip()
            if not body or len(body) > 500: return [err("bad_chat", t, id_)]
            self.chat.append({"name": "PKDev", "body": body, "ts": int(time.time() * 1000)})
            asyncio.get_event_loop().create_task(self.push(self.party_state()))
            return []
        if t == "pk.players.lookup":
            uuids = m.get("uuids")
            if not isinstance(uuids, list) or not uuids: return [err("bad_uuid", t, id_)]
            if len(uuids) > 100: return [err("too_many", t, id_)]
            asked = []
            for u in uuids:
                n = norm_uuid(u)
                if n and n not in asked: asked.append(n)
            if not asked: return [err("bad_uuid", t, id_)]
            self.lookups += 1
            print(f"[mock] pk.players.lookup {len(asked)} uuids (request {self.lookups})")
            if self.lookup_fail: return [err("lookup_failed", t, id_)]
            players = [{"uuid": u, **self.pk_players[u]} for u in asked if u in self.pk_players]
            return [{"type": "pk.players", **({"id": id_} if id_ else {}), "players": players}]
        if t == "client.settings.set":
            st = m.get("settings")
            if not isinstance(st, dict) or len(json.dumps(st).encode()) > MAX_SETTINGS: return [err("bad_settings", t, id_)]
            self.settings = st
            print(f"[mock] client.settings.set {json.dumps(st, sort_keys=True)}")
            # no echo to the sender; every other running game gets the new object
            for ws in list(self.clients):
                if ws is not sender:
                    asyncio.get_event_loop().create_task(ws.send(json.dumps(self.client_settings())))
            return []
        return []  # unknown types are ignored on purpose

    async def console(self):
        loop = asyncio.get_event_loop()
        while True:
            line = (await loop.run_in_executor(None, sys.stdin.readline)).strip()
            if not line: continue
            cmd, _, arg = line.partition(" ")
            if cmd == "quit": raise SystemExit
            if cmd == "coins": self.coins = int(arg or 0); await self.push({"type": "coins.changed", "balance": self.coins})
            elif cmd == "party": self.in_party = True; await self.push(self.party_state())
            elif cmd == "noparty": self.in_party = False; await self.push(self.party_state())
            elif cmd == "speak":
                for mbr in self.members: mbr["speaking"] = mbr["name"] == arg
                await self.push(self.party_state())
            elif cmd == "chat": self.chat.append({"name": "Ayyan", "body": arg, "ts": int(time.time() * 1000)}); await self.push(self.party_state())
            elif cmd == "theme": self.theme["tokens"]["accent"] = arg; await self.push(dict(type="theme.changed", **self.theme))
            elif cmd == "pk": self.pk_signed_in = arg != "signout"; await self.push(self.pk_profile(True))
            elif cmd == "role": self.pk["role"] = arg; await self.push(self.pk_profile(True))
            elif cmd == "level": self.pk["level"] = int(arg or 0); await self.push(self.pk_profile(True))
            elif cmd == "settings":
                mod, _, val = arg.partition(" ")
                self.settings.setdefault("modules", {})[mod] = {"enabled": val != "off"}
                await self.push(self.client_settings())
            elif cmd == "lookupfail": self.lookup_fail = arg != "off"; print(f"[mock] lookupfail={self.lookup_fail}")
            else: print("commands: coins N | party | noparty | speak NAME | chat TEXT | theme #RRGGBB | pk signin|signout |"
                        " role R | level N | settings MODULE on|off | lookupfail on|off | quit")


async def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--port", type=int, default=0)
    ap.add_argument("--token", default=None)
    ap.add_argument("--no-console", action="store_true")
    a = ap.parse_args()
    token = a.token or secrets.token_hex(32)
    mock = Mock(a.port, token)
    async with serve(mock.handler, "127.0.0.1", a.port, process_request=mock.gate, max_size=1024 * 1024) as server:
        mock.port = server.sockets[0].getsockname()[1]
        print(f"[mock] PK bridge mock on ws://127.0.0.1:{mock.port}/pk-client")
        print(f"[mock] JVM args: -Dpk.bridge.port={mock.port} -Dpk.bridge.token={token}")
        print(f"[mock] env:      PK_BRIDGE_PORT={mock.port} PK_BRIDGE_TOKEN={token}", flush=True)
        if a.no_console: await asyncio.Future()
        else: await mock.console()

if __name__ == "__main__":
    try: asyncio.run(main())
    except (KeyboardInterrupt, SystemExit): pass
