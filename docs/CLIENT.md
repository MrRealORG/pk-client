# PK Client — product, UI/UX and connection spec (CLIENT.md)

> **OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.**
> Applies to every person and agent working on PK Launcher or PK Client.

| | |
|---|---|
| Repo | github.com/MrRealORG/pk-client (Fabric, Java 21, Yarn mappings, package `gg.pk.client`) |
| This doc | `docs/CLIENT.md` on branch `feat/party-menu`. Written 2026-11-27 against pk-client `main` 473babb + `feat/party-menu` 66d818a, and PK-Launcher `feat/pk-style` e8ff06737 (which contains `feat/party`) |
| Supersedes | Nothing. `docs/SPEC.md` (product scope 3.0) and `docs/BRIDGE.md` (wire protocol) stay valid. Where they disagree, this file wins for **in-game UI** and **bridge additions**; BRIDGE.md stays the wire-level source of truth and is updated in both repos together |
| Audience | The owner building PK Client by hand, or another engineer/AI. Every "must" is a requirement |

Status words used everywhere: **exists** = in the repo and checked in game; **partial** = code exists but is unfinished, unverified or missing parts; **new** = not started.

---

## 0. Start here (owner checklist)

Do these in order. Each step has a "you know it works when" check.

### 0.1 Tools
1. Install **JDK 21** (Temurin). `java -version` shows 21.
2. Install **IntelliJ IDEA Community** + the **Minecraft Development** plugin (optional but helps with mixins).
3. Install **Python 3.10+** and `pip install websockets` (for the mock launcher, step 0.4).
4. For the real launcher (step 0.5): Rust stable, Node 20+, pnpm 10.

### 0.2 Get the code and build
```bash
git clone https://github.com/MrRealORG/pk-client.git
cd pk-client
git checkout feat/party-menu          # or main
./gradlew build                       # Gradle 9.6.1 wrapper, Loom 1.17.1 (needs Gradle 9.5+)
```
Works when: `build/libs/pk-client-0.5.1-mc1.21.4.jar` exists. Tests run as part of `build` (`src/test/java/...`).
Notes:
- Only **Minecraft 1.21.4** builds from the repo today. `build.gradle` lists version-family folders (`java121`, `java122`, `java125`, `java128`, `java129`, `java1299x`, `java12911`, `java-legacy-screens`, `java-skin-old`, `resources-legacy`, `resources-modern`) that were never committed; Gradle skips missing folders, so 1.21.4 compiles from `src/main/java` alone. `docs/VERSIONS.md` describes a 12-version build that came from a zip, not from this repo.
- `feat/party-menu` head 66d818a ("party: bridge party state … uncompiled WIP") has **not been compiled**. Build it first; fix anything it breaks before adding UI.

### 0.3 Run the game from the IDE
```bash
./gradlew runClient                   # Loom dev client, offline name "Player"
```
Works when: the PK loading screen (Mojang logo + PK co-brand) shows, then the PK title screen. Right Shift opens the PK Menu, Right Ctrl the HUD editor.

### 0.4 Test the bridge with the mock launcher (no PK Launcher needed)
The mock is a faithful copy of the launcher's bridge server rules (path, Origin refusal, token, hello timing, error codes, feature list) plus demo party/coins/theme data. File: `tools/pk_bridge_mock.py` (committed with this doc).
```bash
python3 tools/pk_bridge_mock.py --port 47800 --token devtoken
# prints: -Dpk.bridge.port=47800 -Dpk.bridge.token=devtoken
```
Give the dev client those JVM args. In `build.gradle` add (local only, do not commit the token):
```groovy
loom { runs { client { vmArgs "-Dpk.bridge.port=47800", "-Dpk.bridge.token=devtoken" } } }
```
or set env vars `PK_BRIDGE_PORT=47800 PK_BRIDGE_TOKEN=devtoken` in the IntelliJ run config.
Works when: the mock prints `[mock] connected: PK Client 0.5.1-mc1.21.4 on MC 1.21.4 (protocol 1)` and every ~10 s `[mock] game.status server=... fps=...`. In game, the PK Coins chip shows 250. Type into the mock terminal to push changes:
`coins 999` · `party` · `noparty` · `speak Ayyan` · `chat hello` · `theme #3AA0FF` · `quit`.

Quick protocol check without Minecraft (uses the skeleton in §2.11):
```bash
javac -cp gson-2.11.0.jar -d out MiniBridge.java
java  -cp gson-2.11.0.jar:out -Dpk.bridge.port=47800 -Dpk.bridge.token=devtoken gg.pk.client.bridge.MiniBridge
```
Works when: it prints `hello.ok`, `theme`, `profile`, `coins`, `party.state`, `pong`, then a `party.state` with `"muted":true` (from `voice.control toggle_mute`) and one with your chat line. (Checked against the mock on 2026-11-27.)

### 0.5 Test against the real PK Launcher
1. `cd PK-Launcher && pnpm install` then `cd apps/app && pnpm dev` (Tauri dev; `beforeDevCommand` starts `apps/pk-launcher-ui` dev server).
2. In the launcher: create a **Fabric 1.21.4** instance. On its page, the PK Client strip offers **Add jar** → pick your `build/libs/pk-client-*.jar` (saved as the local jar for 1.21.4; launcher copies it into `mods/` before each launch).
3. Press Play. The launcher adds `-Dpk.bridge.port/-Dpk.bridge.token` and `PK_BRIDGE_*` itself (`packages/app-lib/src/api/instance/run.rs`).
4. Works when: the instance page shows **"PK Client connected"**; in game the coins chip, news and Quick Join cards fill in; PK Menu → Skins → Apply changes the skin (Microsoft account only).
5. Party: join a party in the launcher (needs pk-backend running, see §2.10). In game the party overlay should list members; mute from the game should flip the launcher's mic button.

### 0.6 Before every push
- `./gradlew build` green (CI "Build Latest JAR" runs on push to `main`, `fix/**`, `feat/**`).
- Never push `main` from an agent; open a PR.
- After a release build: `tools/publish_jar.sh` updates `download/pk-client-latest-mc1.21.4.jar` (existing practice). The launcher auto-installs only from a **GitHub release** asset named `pk-client-<ver>-mc<mc>.jar` (`jar.rs RELEASES_API` = `api.github.com/repos/MrRealORG/pk-client/releases/latest`); with no release it shows "PK Client: coming soon".

---

## 1. Goals, non-goals, versions, budgets

### 1.1 Goals
1. The in-game UI looks as polished as the best commercial clients' (Millida, Lunar, Feather/Dawn, Badlion): a Right-Shift mod menu with a **big icon tile grid**, instant toggles, per-mod settings, search, favourites and presets.
2. Feature parity with Millida's in-game modules (feature list only, see §5) plus the top-client extras, plus PK-only features (launcher bridge, party overlay, Studio clips, themes, honest FPS tools).
3. It is visibly the same product as PK Launcher: **PK Pixel** look (§3), launcher theme sync.
4. It always connects to PK Launcher when launched from it, and works fully offline when not.
5. Legit only. Nothing that gives an unfair advantage; server-risky features default off on servers.

### 1.2 Non-goals
- No cheats: no X-ray, ESP/radar of entities, auto-clicker, reach/velocity changes, kill aura, auto-totem, macros that act faster than a human.
- No copying of other clients' code, art, icons, sounds or text (Millida is GPL-3.0; Hotwire is PolyForm Strict and forbids clients from using or even studying it; CreamyKeys is All Rights Reserved). Feature ideas only. All art is drawn by us.
- No tokens in the game: Microsoft/Minecraft access tokens and PK account tokens never enter the JVM (§2.10).
- No sold capes. Capes in game are only the official capes the Minecraft account owns. PK cosmetics are not capes (§4.10).
- No Forge/NeoForge build (Fabric only). No 1.8.9 until P1/P2 versions are stable (SPEC §2).

### 1.3 Versions and loaders
| Priority | Minecraft | State today |
|---|---|---|
| P0 | 1.21.4 | Builds from repo, tested in game |
| P1 | 1.21, 1.21.1, 1.21.2, 1.21.3, 1.21.5–1.21.11 | Family folders missing from repo; restore with Stonecutter (§6.6) |
| P2 | 1.20–1.20.6 (Java 17 for ≤1.20.4) | new |
| P3 | 26.x | blocked: no Yarn mappings yet (VERSIONS.md); consider Mojang mappings |
Loader: Fabric Loader ≥0.16, Fabric API required. A feature that can't run on a version shows **"Not on this version"** on its tile, never silently missing.

### 1.4 Performance budget (hard limits, measured with the built-in frame-time graph on 1.21.4, GUI scale 2, 1080p, mid-range GPU)
| Item | Budget |
|---|---|
| Opening the mod menu | ≤ 1 frame hitch (no frame > 2× the median frametime). All atlases, fonts and the widget tree prebuilt on resource reload / first title screen, not on key press |
| HUD (all default modules on) | ≤ 0.3 ms CPU per frame |
| Allocations per frame | **Zero** in HUD and world render hooks. Text values refreshed at most 4 Hz into cached `String`/`OrderedText`; numbers formatted into a reused `char[]`; no streams, lambdas capturing per frame, boxing, `String.format` |
| Menu idle | 60+ FPS UI; nothing animates when idle (no redraw of static panels if the API allows; otherwise cheap) |
| All features off | < 1 % FPS cost, < 150 MB extra RAM, < 1.5 s added startup (SPEC 3.0) |
| Bridge | Never blocks the render thread; all socket work on the "PK Bridge" daemon thread |

---

## 2. Connection: PK Launcher ↔ PK Client ↔ pk-backend

This is the part that must work first. Everything below is read from the real code (paths in §2.9). Items marked **NEW** do not exist yet in either repo; they are the agreed design for the next protocol additions.

### 2.1 Topology
```
 ┌──────────────── player's PC ─────────────────────────────────────┐
 │                                                                  │
 │  PK Launcher (Tauri)                         Minecraft + PK Client│
 │  ┌──────────────────────┐   ws://127.0.0.1:<port>/pk-client      │
 │  │ theseus::pk_bridge   │◀═══════ JSON text frames ═══════▶ PkBridge (daemon thread)
 │  │  server.rs/protocol.rs│   per-launch token, loopback only      │
 │  └─────────┬────────────┘                                        │
 │   Tauri plugin "pk-bridge" (apps/app/src/api/pk_bridge.rs)        │
 │   events ▲  │ invoke(pk_bridge_publish)                           │
 │  ┌─────────┴────────────┐                                        │
 │  │ launcher UI (JS)     │── HTTPS / WSS (PK token, OS keychain) ──┼──▶ pk-backend (Cloudflare Workers,
 │  │ pk-client.js party.js│                                        │     Durable Objects: Gateway, Party)
 │  └──────────────────────┘── Minecraft Services API (MS token) ───┼──▶ api.minecraftservices.com
 └──────────────────────────────────────────────────────────────────┘
```
Rule: **the game only ever talks to the launcher.** The launcher talks to pk-backend and Mojang and forwards results. The game never opens a connection to pk-backend and never holds a PK or Microsoft token.

### 2.2 How the launcher starts the game
For every Java launch, `packages/app-lib/src/api/instance/run.rs` calls `crate::pk_bridge::launch_ticket(instance_id)`:
1. `ensure_started()` starts the bridge once per launcher run: `TcpListener::bind(127.0.0.1:0)` (OS picks the port).
2. `Bridge::issue_ticket(instance_id)` makes a **ticket** = `{port, token, instance_id}`. Token = 32 random bytes from `OsRng`, hex (64 chars). An older ticket for the same instance is dropped (a token only belongs to the newest launch). Max 32 live tickets.
3. `ticket.java_args()` and `ticket.env_vars()` are appended:
```
-Dpk.bridge.port=53117 -Dpk.bridge.token=9f2c…(64 hex)
PK_BRIDGE_PORT=53117   PK_BRIDGE_TOKEN=9f2c…
```
4. The token is never written to disk or logged (`Ticket`'s `Debug` prints `<redacted>`).

Client side (`PkBridge.start`): read `System.getProperty("pk.bridge.port"/"pk.bridge.token")` first, then the env vars. Port must be 1–65535, token non-blank. If either is missing → state `NOT_LAUNCHED_BY_PK`, no connection attempts, launcher-only features show "Open PK Launcher to use this."

### 2.3 Handshake (exact sequence)
```
Game                                             Launcher
 │ TCP connect 127.0.0.1:<port>                    │  (non-loopback peers dropped)
 │ GET /pk-client?token=<tok>  Upgrade: websocket  │
 │   X-PK-Token: <tok>   (no Origin header!)       │  check_upgrade(): path == /pk-client,
 │                                                 │  Origin present → 403, Host must be
 │                                                 │  127.0.0.1:<port>|localhost:<port>|[::1]:<port>,
 │                                                 │  token = X-PK-Token header, else ?token=,
 │                                                 │  1..128 chars, must match a live ticket
 │◀──────────────── 101 Switching Protocols ───────│  (constant-time compare)   else 403
 │ {"type":"hello",...}   ← FIRST frame, ≤ 5 s     │  same token + client=="pk-client"
 │                                                 │  else error{bad_token} + close
 │                                                 │  protocol < MIN_PROTOCOL_VERSION(1)
 │                                                 │  → error{old_client} + close
 │◀──────────────── {"type":"hello.ok",...} ───────│  session added (max 16), "PK Client
 │                                                 │  connected" shown in launcher
 │ requests …  ⇄  answers / pushes …               │
```
Upgrade + hello together must finish within **5 s** (`HANDSHAKE_TIMEOUT`). Frames > **1 MiB** are refused (`MAX_MESSAGE_BYTES`). `java.net.http.WebSocket` sends no `Origin`, which is why it is allowed; a browser always would be refused.

The existing client sends `theme.get`, `news.list`, `quickjoin.list`, `skin.get`, `coins.get` right after `hello` without waiting; this is fine because the server reads `hello` first and processes the rest in order. Requests that depend on a feature flag (`profile.get`, `account.list`, `party.get`) are sent after `hello.ok`.

### 2.4 Message format
- One JSON object per text frame, with a string `"type"`.
- Requests that want a specific answer may carry `"id"` (string ≤ 64 chars); the answer echoes it.
- **Unknown types and unknown fields are ignored on both sides.** Adding a type or optional field never needs a protocol bump.
- Errors: `{"type":"error","id":"r1","for":"skin.apply","code":"bad_size","message":"Skins must be 64×64 or 64×32 pixels."}`. `message` is plain words to show the player; `code` is for code.
- Strings are length-limited by the launcher (names 32, server 255, screen 32, chat 500).

### 2.5 Message reference — client → launcher (protocol 1, all exist)

| type | fields | answer | feature flag |
|---|---|---|---|
| `hello` | `token`, `client:"pk-client"`, `version`, `minecraft`, `protocol` (missing = 1) | `hello.ok` or `error` | — |
| `theme.get` | — | `theme` (only if the launcher window has published one) | `theme` |
| `news.list` | — | `news.list` | `news` |
| `quickjoin.list` | — | `quickjoin.list` | `quickjoin` |
| `coins.get` | — | `coins` | `coins` |
| `party.get` | — | `party.state` (only if published) | `party` |
| `profile.get` | — | `profile` or `error{no_account}` | `profile` |
| `skin.get` | — | `skin` (if the account has a texture on textures.minecraft.net) | `skin.get` |
| `skin.apply` | `id`, `png` (base64 or `data:image/png;base64,…`, 64×64 or 64×32, ≤ 256 KiB), `slim` | `skin.apply.result`; on success every game also gets `skin.changed` | `skin.apply` |
| `account.list` | — | `account.list` | `account.list` |
| `account.switch` | `id`, `uuid` (32 hex, dashes optional) | `account.switch.result` | `account.switch` |
| `game.status` | `server`, `fps`, `screen`, `ping` (all optional) | none (launcher UI event `game_status`) | `game.status` |
| `voice.control` | `action` ∈ `mute unmute toggle_mute deafen undeafen toggle_deafen ptt_down ptt_up mode_ptt mode_open` | none; launcher pushes a new `party.state` | `voice.control` |
| `party.chat` | `body` (1–500 chars after trim) | none; arrives back inside `party.state.chat` | `party.chat` |
| `ping` | `id` | `pong` | — |

Examples:
```json
{"type":"hello","token":"9f2c…","client":"pk-client","version":"0.5.1-mc1.21.4","minecraft":"1.21.4","protocol":1}
{"type":"theme.get"}
{"type":"skin.apply","id":"r7","png":"iVBORw0KGgoAAAANSUhEUgAAAEAAAABA…","slim":true}
{"type":"account.switch","id":"r8","uuid":"069a79f444e94726a5befca90e38aaf5"}
{"type":"game.status","server":"mc.hypixel.net","fps":143,"screen":"world","ping":42}
{"type":"game.status","server":"Singleplayer","fps":240,"screen":"world"}
{"type":"game.status","fps":60,"screen":"menu"}
{"type":"voice.control","action":"toggle_mute"}
{"type":"voice.control","action":"ptt_down"}
{"type":"party.chat","body":"bedwars in 2?"}
{"type":"ping","id":"p1"}
```
`game.status` today: sent every 10 s while connected (`PkClient.java`); `server` = `"Singleplayer"`, the server address, or omitted in menus; `ping` from the tab list, omitted when unknown (`BridgeMessages.gameStatus(..., ping)` only adds it when ≥ 0). Send it also immediately on join/leave world. The launcher uses it for the party "playing on" line, Discord RPC and the in-launcher FPS/ping overlay (`party.js onBridge`).

`ptt_down`/`ptt_up`: send on key press/release of the in-game push-to-talk key (default **V**, §4.7). Send `ptt_up` also when the window loses focus or a screen opens, so the mic never sticks open.

### 2.6 Message reference — launcher → client (protocol 1, all exist)

```json
{"type":"hello.ok","protocol":1,"minProtocol":1,"launcher":"pk-launcher","launcherVersion":"0.30.0",
 "instanceId":"a1b2…","features":["profile","skin.get","skin.apply","account.list","account.switch",
 "theme","news","quickjoin","coins","game.status","party","voice.control","party.chat"]}

{"type":"theme","tokens":{"accent":"#F2333F","background":"#1B1D21","panel":"#24272C","text":"#FFFFFF","muted":"#9AA0A6"},"reduceMotion":false}
{"type":"theme.changed", …same body…}                       // pushed when the launcher theme changes

{"type":"news.list","items":[{"title":"PK Launcher 0.30 is out","date":"2026-11-26"}]}       // ≤ 10
{"type":"quickjoin.list","servers":[{"name":"Hypixel","address":"mc.hypixel.net"}]}        // ≤ 8
{"type":"coins","balance":250}
{"type":"coins.changed","balance":300}

{"type":"profile","name":"Ahmad","uuid":"61699b2ed3274a019f1e0ea8c3f06bc6","accountType":"microsoft",
 "online":true,"skinUrl":"https://textures.minecraft.net/texture/…","slim":false,
 "capeUrl":"https://textures.minecraft.net/texture/…",
 "capes":[{"id":"…","name":"Migrator","url":"https://textures.minecraft.net/texture/…","active":true}]}

{"type":"skin","png":"<base64 PNG>","slim":false,"name":"Ahmad"}
{"type":"skin.changed","png":"<base64 PNG>","slim":true,"name":"Ahmad"}       // pushed to every game
{"type":"skin.apply.result","id":"r7","ok":true,"message":"Skin changed. Others see it after you rejoin."}
{"type":"skin.apply.result","id":"r7","ok":false,"code":"not_microsoft","message":"Skins can only be changed on a Microsoft account."}

{"type":"account.list","accounts":[{"uuid":"6169…","name":"Ahmad","type":"microsoft","active":true}]}   // ≤ 20
{"type":"account.switch.result","id":"r8","ok":true,"relaunchRequired":true,"name":"Notch",
 "message":"Switched to Notch in PK Launcher. Restart the game to play as them."}

{"type":"party.state","inParty":true,"size":3,"max":5,
 "members":[{"name":"Ahmad","host":true,"me":true,"speaking":false,"mic":"on","deafened":false,"screen":false},
            {"name":"Ayyan","host":false,"me":false,"speaking":true,"mic":"on","deafened":false,"screen":false},
            {"name":"Rohxama","host":false,"me":false,"speaking":false,"mic":"muted","deafened":false,"screen":true}],
 "you":{"inVoice":true,"muted":false,"deafened":false,"mode":"open"},
 "chat":[{"name":"Ayyan","body":"join bedwars?","ts":1795740664700}],
 "overlay":{"fps":true,"ping":true,"party":true,"chat":true,"corner":"tl"}}
{"type":"party.state","inParty":false,"size":0,"max":5,"members":[],"you":{…},"chat":[],"overlay":{…}}

{"type":"pong","id":"p1"}
{"type":"error","id":"r7","for":"skin.apply","code":"bad_size","message":"Skins must be 64×64 or 64×32 pixels."}
```
`party.state` notes (from `party.js publishBridge` and `BridgeMessages.party`): published only when it changes; `mic` ∈ `on|muted|off`; `mode` ∈ `open|ptt`; `chat` = last 5 lines, `ts` in ms; `overlay` = the player's launcher settings for what the game should draw (`fps`, `ping`, `party`, `chat` booleans, `corner` ∈ `tl|tr|bl|br`). The client caps members at 5 and names at 32 chars. `theme`, `news`, `quickjoin`, `coins`, `party` are **cached by the launcher** (`Bridge::publish` → `shared`), so a `*.get` right after connect returns the latest value, and every change is pushed to all connected games.

### 2.7 Feature negotiation and versions
- `PROTOCOL_VERSION = 1`, `MIN_PROTOCOL_VERSION = 1` (launcher `protocol.rs`; client `BridgeMessages.PROTOCOL_VERSION`).
- Client sends its `protocol`; launcher refuses `< minProtocol` with `old_client`.
- The client decides by **features**, not by version: `bridge.hasFeature("party")` etc. A menu item whose feature is missing is hidden or shows "Update PK Launcher for this".
- Bump the protocol only when a message changes meaning. New messages in §2.10 are added as new feature strings; no bump.
- `hello.ok.instanceId` lets the client store per-instance settings (e.g. the launcher instance's HUD profile) without guessing the folder.

### 2.8 Reconnect, lifecycle and threading
- On socket error/close the client reconnects with backoff **0.5 s, doubling to 10 s** (protocol 2 client, owner spec 2026-11-28); reset on `hello.ok`. One pending reconnect at a time (`AtomicBoolean`). If `hello.ok` doesn't arrive within **5 s** of the socket opening, the socket is dropped and retried. `error {code:"old_client"}` stops retrying. (BRIDGE.md §6 still says 2 s → 30 s for the client; the launcher doesn't care either way.)
- The ticket survives disconnects; only a **new launch of the same instance** invalidates it. So reconnects work while the launcher runs. If the launcher restarts, its port and tokens change: the old game can't reconnect (403) and keeps retrying quietly; it says "PK Launcher closed — reopen it and restart the game to reconnect" on bridge pages after 3 failed tries.
- States: `NOT_LAUNCHED_BY_PK → CONNECTING → CONNECTED ⇄ DISCONNECTED`; **CONNECTED only after `hello.ok`**. `hello` info and features are cleared on every non-connected state. The menu chip reads `PkBridge.status()` / `Pk.status()`: `CONNECTED` or `OFFLINE`.
- All socket I/O on the single daemon thread "PK Bridge". Every listener callback is posted to the game thread (`MinecraftClient.getInstance()::execute`). UI reads only game-thread copies (immutable records/lists).
- On game exit: `sendClose(NORMAL_CLOSURE)` then shut the executor.
- The launcher pushes over a broadcast channel (64 deep); a slow client that lags just skips old pushes — always treat pushes as "latest state", never as deltas.

### 2.9 Where the code lives

**PK-Launcher** (MrRealORG/PK-Launcher). Note: the Tauri side is one file, `apps/app/src/api/pk_bridge.rs`, not a folder; the server is in theseus.
| Path | What |
|---|---|
| `packages/app-lib/src/api/pk_bridge/protocol.rs` | constants (`PROTOCOL_VERSION`, `FEATURES`, `VOICE_ACTIONS`, limits), `parse_client_message`, `check_upgrade`, token, all reply builders, `shared_message` kinds `theme news quickjoin coins party`, plain-words error texts. Unit tests inside |
| `packages/app-lib/src/api/pk_bridge/server.rs` | loopback WebSocket server, tickets, sessions, handshake, dispatch of shared kinds / ping / game.status / voice.control / party.chat, push broadcast |
| `packages/app-lib/src/api/pk_bridge/mod.rs` | `launch_ticket`, `ensure_started`, `publish`, `status`; `TheseusHandler` for `profile.get`, `skin.get`, `skin.apply` (`minecraft_skins::add_and_equip_custom_skin` + `flush_pending_skin_change`), `account.list`, `account.switch` (`minecraft_auth::set_default_user`); PK Client jar status/install/enable |
| `packages/app-lib/src/api/pk_bridge/jar.rs` | jar naming, supported versions (Fabric 1.20–1.20.6, 1.21–1.21.11), GitHub release lookup |
| `packages/app-lib/src/api/instance/run.rs` (~line 122) | adds ticket JVM args + env vars to every launch |
| `apps/app/src/api/pk_bridge.rs` | Tauri plugin `pk-bridge`: commands `pk_bridge_status`, `pk_bridge_publish`, `pk_client_status`, `pk_client_install`, `pk_client_import_local`, `pk_client_set_enabled`; forwards bridge events as Tauri event **`pk-bridge`** |
| `apps/app/src/main.rs` (`.plugin(api::pk_bridge::init())`), `apps/app/build.rs`, `apps/app/capabilities/plugins.json` (`pk-bridge:default`) | registration |
| `apps/pk-launcher-ui/src/features/pk-client.js` | `publishBridgeData()` (theme tokens from CSS vars, news, quick join, coins from `S.activeUser.wallet.balance`), launch hook, instance strip "PK Client connected", Add jar |
| `apps/pk-launcher-ui/src/party/party.js` | `publishBridge()` → kind `party`; `onBridge()` handles events `game_status`, `voice_control`, `party_chat` |
| `apps/pk-launcher-ui/src/party/settings.js` | `overlay` defaults `{fps, ping, party, chat, corner:'tl'}` |
| `apps/pk-launcher-ui/tests/v210-pk-client-bridge.test.js`, `tests/v300-party.test.js` | UI tests |
| `docs/BRIDGE.md` | protocol doc, identical in both repos |

Launcher UI events (Tauri `pk-bridge`, payload `kind`): `status` (`{running, port, protocol, clients:[{instanceId, clientVersion, minecraft, protocol, connectedAt, server, fps}]}`), `game_status`, `voice_control`, `party_chat`, `skin_changed`, `account_switched`.

**pk-client**
| Path | What |
|---|---|
| `src/main/java/gg/pk/client/bridge/PkBridge.java` | full client: start, connect, backoff, send helpers (`applySkin`, `switchAccount`, `sendGameStatus`, `voiceControl`, `partyChat`), `Listener` callbacks incl. `onParty` |
| `src/main/java/gg/pk/client/bridge/BridgeMessages.java` | parse/build every message, records (`HelloOk`, `Profile`, `Cape`, `Account`, `Result`, `ErrorMsg`, `Theme`, `NewsItem`, `QuickJoin`, `Skin`, `PartyMember`, `PartyChat`, `PartyState`), validation (PNG size, uuid, voice action, chat length) |
| `src/main/java/gg/pk/client/PkClient.java` | creates the bridge, listener → caches (`news`, `launcherServers`, `coins`, `profile`, `accounts`), 10 s `game.status`, theme → `PkTheme` |
| `src/test/java/gg/pk/client/BridgeProtocolTest.java` | protocol unit tests |
| `tools/pk_bridge_mock.py` (added with this doc) | mock launcher |
Gap: `PkClient`'s listener does not override `onParty` yet, so `party.state` is parsed and dropped. Wiring it is Phase A (§7).

### 2.9.1 Protocol 2 in PK Client (implemented 2026-11-28, branch feat/bridge-v2)

| Spec item | Where | Notes |
|---|---|---|
| Connect, hello protocol 2, 5 s hello timeout, backoff 0.5→10 s, `Status {CONNECTED, OFFLINE}` | `bridge/PkBridge.java` | `-Dpk.bridge.port/-Dpk.bridge.token`, env fallback; token in `?token=`, `X-PK-Token` and `hello` |
| First requests after `hello.ok` | `PkBridge.INITIAL_REQUESTS` | `profile.get`, `pk.profile.get`, `theme.get`, `coins.get`, `news.list`, `quickjoin.list`, `client.settings.get`, `skin.get` (+ `account.list`, `party.get` when offered) |
| Parsing `pk.profile(.changed)`, `pk.players`, `client.settings`; building `pk.players.lookup`, `client.settings.set` | `bridge/BridgeMessages.java` | records `PkProfile`, `PkPartyMember`, `PkPlayer`, `PkPlayers`; unknown fields (sessions, tokens) never kept |
| PK identity, players, views, party set, built-in settings applier | `pk/PkSocial.java` | game thread only; offline = vanilla |
| Lookup batching (≤ 1 request / 5 s, ≤ 100 UUIDs, nearby first then tab list) and 10-min cache (hits + misses), `lookup_failed` → 30 s pause | `pk/PkLookup.java` | pure Java, `PkLookupTest` |
| Nametag line above PK players: role badge (owner `♛ OWNER` gold on #F2333F, admin orange #E8590C, mod #22B8CF, creator #2FA35A, member grey `PK`) + PK name + `Lv N` | `pk/PkSocial.drawNametag`, `pk/PkRoles.java`, `mixin/PlayerEntityRendererPkMixin`, `mixin/PlayerEntityRenderStatePkMixin` | drawn only where the vanilla name is drawn and not through walls; vanilla name line (team colours) untouched; text built once per player |
| Tab list: `⚡` PK mark + role badge; your own row shows your PK name | `mixin/PlayerListHudPkMixin`, `PkSocial.tabName` | |
| PK skins on model + tab head | `pk/PkSkins.java`, `pk/SkinCheck.java`, `mixin/PlayerListEntryPkMixin` | https only, public host names only, ≤ 16 KB, PNG + IHDR 64×64/64×32, downloaded and decoded on thread "PK Skins", texture registered on the render thread; 64×32 converted, base layer forced opaque; any failure = vanilla skin. Own skin: `pk.profile.skinPng`/`skinUrl`, and `skin.changed` updates your model at once |
| Party outline (green #51CF66, your PK party only, toggle `party_outline`) | `mixin/PartyOutlinePkMixin`, `mixin/PartyOutlineColorPkMixin` | uses the game's glow outline, so it shows through walls (teammates only) |
| Party HUD data (names, same server, distance, health) | `pk/PkPartyHud.java` | 8 preallocated slots, updated every 10 ticks; the PK HUD draws it |
| Party chat | `Pk.partyChat` → `party.chat` (BRIDGE.md §4) | |
| Settings sync | `pk/PkSettingsSync.java` | incoming `client.settings` → appliers (no echo); local changes → `client.settings.set`, debounced 250 ms, only when changed, ≤ 64 KiB |
| `game.status` every 10 s | `PkClient` tick | `server`, `fps`, `screen` (`menu`/`world`), `ping` (tab-list latency, multiplayer only) |

**API for the PK Menu / HUD (`gg.pk.client.pk.Pk`, game thread):** `status()`, `connected()`, `hasPkFeatures()`,
`profile()` (`BridgeMessages.PkProfile`, `SIGNED_OUT` when not signed in), `self()` / `player(uuid)` (`PkSocial.View`:
`pkUsername`, `role`, `level`), `revision()`, `partyCount()` / `party(i)` (`PkPartyHud.Member`), `partyChat(text)`,
`moduleChanged(id, enabled, settingsOrNull)`, `publishSettings(json)`, `settings()`, `onSettings(applier)`.
Toggles owned by the bridge side (synced as module ids): `pk_nametags`, `pk_tab`, `pk_skins`, `party_outline`
(`PkSocial.setNametags/setTabMarks/setPkSkins/setPartyOutline`). The built-in applier also flips any `Modules.all()`
toggle whose id appears in `client.settings.modules`.

Glue for the menu's `gg.pk.client.link.PkLink` seam (add once both are on main):
`PkLink.setBridgeStatus(Pk::connected)`, `PkLink.setProfileSource(() -> Pk.self() == null ? null : new PkLink.PkProfile(Pk.self().pkUsername, Pk.self().roleId(), Pk.self().level == null ? 0 : Pk.self().level))`,
`PkLink.setPartySource(...)` from `Pk.party(i)`, and `PkLink.setSettingsSync(json -> ...)` mapping the menu's config to
`Pk.moduleChanged(...)` / `Pk.publishSettings(...)` (the launcher expects the §5.2 shape, not the raw config file).

**Mock:** `tools/pk_bridge_mock.py` speaks protocol 2: `pk.profile` (owner, level 7, party of 2), `pk.players.lookup`
(3 demo PK players, `too_many` / `bad_uuid` / `lookup_failed`), `client.settings` pushed on connect and forwarded to the
other games on `client.settings.set` (never echoed). Console: `pk signin|signout`, `role R`, `level N`,
`settings MODULE on|off`, `lookupfail on|off`. `MockBridgeIntegrationTest` runs it end to end when python3 has
`websockets` (`pip install websockets`); otherwise that test is skipped.

**Needs an in-game check (not verifiable headless here):** badge line position/readability, tab marks, PK skins on other
players and own model in F5, party outline colour, party HUD values on a real server with two PK accounts.

### 2.10 Backend features through the launcher (friends, presence, party, cosmetics, coins)

pk-backend (MrRealORG/pk-backend, Cloudflare Workers + Durable Objects Gateway/Party; not deployed yet) is reached **only by the launcher** through its vendored `@pk/client` SDK (`apps/pk-launcher-ui/src/party/sdk/`). The PK account token lives in the launcher's token store; the Microsoft token in the launcher's OS-protected credentials. PK Client gets **data**, never credentials, and asks the launcher to **act**.

Rules:
1. No HTTP from the game to pk-backend or to Mojang for account actions. (Allowed direct network from the game: Modrinth API for Discover, server list pings, textures.minecraft.net reads.)
2. Every backend action is a bridge request; the launcher checks it, calls the backend, and answers with a result + a fresh pushed state.
3. Data the game shows is published by the launcher as a cached shared kind (like `party`), so a reconnecting game gets the latest value with one `*.get`.
4. Rate limits and moderation (chat filter, blocks) are enforced by the backend; the game shows the plain-words `message` from errors.

What exists today: **coins** (read), **party** (read state + voice control + party chat). Everything else below is **NEW** and needs launcher work in `protocol.rs` (`FEATURES`, parse, `shared_message` kind), `mod.rs`/`party.js`/a new `social.js` publisher, plus the client parser. Add them as feature strings; protocol stays 1.

| NEW feature | Client → launcher | Launcher → client (cached kind / reply) |
|---|---|---|
| `presence` | `presence.get`; `presence.set {status:"online"\|"away"\|"busy"\|"invisible"}` | `presence {me:{status}, friends:[{name, uuid?, status, activity, server?, partyOpen}]}` ≤ 100, pushed on change |
| `friends.invite` | `friends.invite {id, name}` (send friend request by PK username) | `friends.invite.result {id, ok, message, code?}` |
| `party.invite` | `party.invite {id, name}` (friend name; host only), `party.join {id, partyId}` (from a toast or friend list), `party.leave {id}` | `party.result {id, ok, message, code?}` then `party.state` |
| `party.joinServer` | — | `party.joinServer {address, by}` pushed when the host clicks "Bring party" in launcher; client shows a toast "Ayyan wants you on mc.hypixel.net — Join" (never auto-connects) |
| `cosmetics` | `cosmetics.get`; `cosmetics.equip {id, slot, itemId\|null}`; `cosmetics.players {uuids:[…≤64]}` (who near me has PK cosmetics) | `cosmetics {owned:[{itemId, slot, name, icon, rarity}], equipped:{slot:itemId}, coins}`; `cosmetics.players {players:[{uuid, equipped:{slot:itemId}, badge?}]}`; `cosmetics.equip.result {id, ok, message}` |
| `cosmetics.assets` | `cosmetics.asset {id, itemId}` | `cosmetics.asset {id, itemId, model:<json>, png:<base64 ≤256 KiB>}` (game caches in `config/pk-client/cache/`) |
| `notify` | — | `notify {kind:"friend_online"\|"dm"\|"party_invite"\|"reward"\|"system", title, body, action?:{label, type, payload}}` pushed; client shows a toast |
| `dm` | `dm.send {id, to, body}` (≤ 500) | `dm.result {id, ok, message}`; incoming via `notify kind:"dm"` |
| `clip` | `clip.save {id, seconds?}` (Studio replay buffer; same as Alt+F10 in launcher) , `screenshot.share {id, path}` | `clip.result {id, ok, message, path?}` |
| `instance` | `instance.info` | `instance.info {name, minecraft, loader, mods:[{id, version, enabled}], dir}` (for Mods page sync) |
| `content.changed` | `content.changed {kinds:["mods"\|"resourcepacks"\|"shaderpacks"]}` after an in-game install | launcher → `content.changed` pushed when the launcher changed content |
| `server.policy` | — | `server.policy {address, disable:[moduleId…]}` (launcher-side list from backend, §5.3) |

Example flows:

*Party overlay + voice (exists):* launcher joins party via pk-backend Party DO → `party.js` `changed()` → `publishBridge()` → `pk_bridge_publish{kind:"party"}` → `Bridge::publish` caches + pushes `party.state` → `PkBridge.handle` → `Listener.onParty` → overlay redraws. Player presses **M** in game → `voice.control{toggle_mute}` → server emits Tauri event `voice_control` → `party.js voiceControl()` mutes WebRTC mic → state changes → new `party.state` → overlay shows muted.

*Cosmetics (NEW):* game enters a world → collects UUIDs of visible players every 5 s (only new ones) → `cosmetics.players` → launcher asks pk-backend (batched, cached 5 min) → reply → game renders only items for players in the reply. Equip in the in-game Wardrobe → `cosmetics.equip` → launcher → backend → `cosmetics` pushed to all games.

### 2.11 Minimal working bridge client (Java skeleton)
Self-contained, JDK + Gson only (Minecraft ships Gson). Checked against the mock on 2026-11-27 (handshake, theme, profile, coins, party.state, voice.control round trip, party.chat, ping, bad token, Origin refusal). Full file: `tools/MiniBridge.java`. The production class `PkBridge.java` is the same design with typed records.
```java
package gg.pk.client.bridge;

import com.google.gson.*;
import java.net.URI; import java.net.URLEncoder; import java.net.http.*;
import java.nio.charset.StandardCharsets; import java.time.Duration;
import java.util.*; import java.util.concurrent.*; import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public final class MiniBridge {
    public static final int PROTOCOL = 1;
    private final Executor gameThread; private final Consumer<JsonObject> onMessage;
    private final String clientVersion, mcVersion;
    private final ScheduledExecutorService io = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "PK Bridge"); t.setDaemon(true); return t; });
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final AtomicBoolean reconnectPending = new AtomicBoolean();
    private volatile WebSocket ws; private volatile Set<String> features = Set.of();
    private volatile boolean closed; private long backoffMs = 2000; private int port; private String token;

    public MiniBridge(Executor gameThread, Consumer<JsonObject> onMessage, String clientVersion, String mcVersion) {
        this.gameThread = gameThread; this.onMessage = onMessage; this.clientVersion = clientVersion; this.mcVersion = mcVersion; }

    /** false = not launched by PK Launcher; run without the bridge. */
    public boolean start() {
        String p = first(System.getProperty("pk.bridge.port"), System.getenv("PK_BRIDGE_PORT"));
        String t = first(System.getProperty("pk.bridge.token"), System.getenv("PK_BRIDGE_TOKEN"));
        if (p == null || t == null) return false;
        try { port = Integer.parseInt(p); } catch (NumberFormatException e) { return false; }
        if (port <= 0 || port > 65535) return false;
        token = t; io.execute(this::connect); return true;
    }
    public boolean has(String feature) { return features.contains(feature); }
    public void send(JsonObject msg) {                       // fire-and-forget, dropped when offline
        WebSocket s = ws; if (s == null) return; String text = msg.toString();
        io.execute(() -> s.sendText(text, true).exceptionally(e -> null).toCompletableFuture().join());
    }
    public static JsonObject msg(String type) { JsonObject o = new JsonObject(); o.addProperty("type", type); return o; }
    public void close() { closed = true; WebSocket s = ws; if (s != null) s.sendClose(WebSocket.NORMAL_CLOSURE, "game closing"); io.shutdownNow(); }

    private void connect() {
        if (closed) return; reconnectPending.set(false);
        URI uri = URI.create("ws://127.0.0.1:" + port + "/pk-client?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8));
        http.newWebSocketBuilder().header("X-PK-Token", token).connectTimeout(Duration.ofSeconds(3))
            .buildAsync(uri, new Listener()).whenComplete((s, err) -> { if (err != null) reconnect(); });
    }
    private void reconnect() {
        if (closed || !reconnectPending.compareAndSet(false, true)) return;
        ws = null; features = Set.of(); long wait = backoffMs; backoffMs = Math.min(30_000, backoffMs * 2);
        io.schedule(this::connect, wait, TimeUnit.MILLISECONDS);
    }
    private void handle(String raw) {
        JsonObject o; try { o = JsonParser.parseString(raw).getAsJsonObject(); } catch (RuntimeException e) { return; }
        if (!o.has("type") || !o.get("type").isJsonPrimitive()) return;
        if (o.get("type").getAsString().equals("hello.ok")) {
            Set<String> f = new HashSet<>();
            if (o.has("features") && o.get("features").isJsonArray()) o.getAsJsonArray("features").forEach(e -> f.add(e.getAsString()));
            features = Set.copyOf(f); backoffMs = 2000;
            if (has("theme")) send(msg("theme.get")); if (has("profile")) send(msg("profile.get"));
            if (has("coins")) send(msg("coins.get")); if (has("party")) send(msg("party.get"));
        }
        gameThread.execute(() -> onMessage.accept(o));      // consumer ignores unknown types
    }
    private final class Listener implements WebSocket.Listener {
        private final StringBuilder buf = new StringBuilder();
        @Override public void onOpen(WebSocket s) {
            ws = s; JsonObject h = msg("hello");             // MUST be first, within 5 s
            h.addProperty("token", token); h.addProperty("client", "pk-client");
            h.addProperty("version", clientVersion); h.addProperty("minecraft", mcVersion); h.addProperty("protocol", PROTOCOL);
            s.sendText(h.toString(), true); s.request(1);
        }
        @Override public CompletionStage<?> onText(WebSocket s, CharSequence d, boolean last) {
            buf.append(d); if (buf.length() > 1_048_576) buf.setLength(0);
            if (last) { String m = buf.toString(); buf.setLength(0); handle(m); }
            s.request(1); return null;
        }
        @Override public CompletionStage<?> onClose(WebSocket s, int code, String reason) { reconnect(); return null; }
        @Override public void onError(WebSocket s, Throwable error) { reconnect(); }
    }
    private static String first(String a, String b) {
        if (a != null && !a.isBlank()) return a.trim(); return b != null && !b.isBlank() ? b.trim() : null; }
}
```
Wiring in `ClientModInitializer.onInitializeClient()`:
```java
MiniBridge bridge = new MiniBridge(MinecraftClient.getInstance()::execute, msg -> {
    switch (msg.get("type").getAsString()) {
        case "party.state" -> PartyOverlay.update(msg);                // parse once, store immutable record
        case "coins", "coins.changed" -> Coins.set(msg.get("balance").getAsLong());
        case "theme", "theme.changed" -> PkTheme.apply(msg.getAsJsonObject("tokens"));
        case "error" -> Toasts.error(msg.get("message").getAsString());
        default -> {}                                                  // newer launcher: ignore
    }
}, version, SharedConstants.getGameVersion().getName());
bridge.start();
ClientLifecycleEvents.CLIENT_STOPPING.register(c -> bridge.close());
```

### 2.12 Testing the connection
| Test | How |
|---|---|
| Unit | `BridgeProtocolTest`: parse every launcher message above (copy the JSON examples verbatim as fixtures), reject bad PNG/uuid/voice action/chat length, unknown type ignored |
| Mock | `tools/pk_bridge_mock.py` + dev client (§0.4). Script: connect, check coins chip = 250, `party` overlay shows 3 members, press M → mock prints `voice.control toggle_mute` and overlay shows muted, send chat → appears in overlay, `quit` mock → client goes DISCONNECTED and retries (2,4,8…30 s), restart mock with same port/token → reconnects |
| Real launcher | Launcher Rust tests (`cargo test -p theseus pk_bridge`), then §0.5 by hand |
| Bad paths | wrong token → 403 and quiet retries; no args → NOT_LAUNCHED_BY_PK and launcher pages say "Open PK Launcher to use this" |

### 2.13 Known gaps to fix (found while writing this)
1. `docs/BRIDGE.md` still lists only protocol-1 basics; it lacks `party.get`, `party.state`, `voice.control`, `party.chat`, `game.status.ping` and features `party`, `voice.control`, `party.chat`. Update it in **both** repos (copy §2.5–2.6).
2. The Tauri command doc comment says `pk_bridge_publish` kinds are `theme|news|quickjoin|coins`; `party` is also accepted (`protocol::shared_message`). Fix the comment.
3. `PkClient` doesn't consume `onParty` yet (§2.9).
4. Freelook currently defaults to **allowed on servers** (`freelookServers = true`). This spec requires server-risky modules off on servers by default (§5.3).

---

## 3. Visual system: PK Pixel for Minecraft rendering

Same design language as the launcher's PK Pixel restyle (`pk-pixel.css`, feat/pk-style), translated to `DrawContext`.

### 3.1 Principles
- **Blocky and crisp**: everything on whole GUI pixels; stepped "pixel" corners; hard offset shadows; inventory-slot insets and Minecraft-style bevels.
- **No gradients, no blur, no glow, no green status dots, no purple-blue "AI" colours.** Dim behind menus is a solid colour at alpha, not blur (menu blur is an *option* for the world, §5).
- **Plain words**: no mod ids, JSON or stack traces on normal screens ("Advanced" reveals details).
- **Quiet**: motion is short and stepped, sounds are soft, nothing moves when idle.

### 3.2 Fonts
| Use | Font | Source |
|---|---|---|
| Titles, tile labels, buttons, numbers, HUD values | **PK Blockletter** bitmap atlas (`textures/font/blockletter.png`, `font/block.json`, OFL; zero glyph = open rectangle, no slash) | exists |
| Body text, descriptions, settings help | Inter Semibold rasterised per GUI scale (`font/ui_1..6.json`), Inter ExtraBold (`bold_1..12`) for emphasis | exists (`PkFont`) |
| Fallback | Vanilla font when a glyph is missing (Urdu/Hindi, emoji) or the player turns "PK fonts" off | rule |
Sizes in GUI pixels at scale 2: page title 16, tile label 8 (Blockletter), body 9 (Inter), caption 7. All text has a 1-px hard shadow (`#000` 60 %) only on busy backgrounds (HUD), none on panels.

### 3.3 Colour tokens
Defaults = PK Launcher defaults; replaced live by `theme` tokens from the bridge when "Sync with launcher theme" is on (default on).
| Token | Default | Bridge field | Use |
|---|---|---|---|
| `accent` | `#F2333F` PK red | `tokens.accent` | on-state, selection, primary button, focus |
| `accentDark` | derived: accent × 0.62 | — | pressed, bevel bottom, hard drop under red |
| `bg` | `#1B1D21` | `tokens.background` | screen dim base (alpha 0.86 in world, 1.0 on title) |
| `obsidian` | `#14151A` (bg × 0.75) | — | wells, tiles off, slots |
| `panel` | `#24272C` | `tokens.panel` | panels, cards |
| `panelHi` | panel + 8 % white | — | hover, bevel top |
| `text` | `#FFFFFF` | `tokens.text` | primary text |
| `muted` | `#9AA0A6` | `tokens.muted` | secondary text, off icons |
| `warn` | `#FFB224` | — | server-risky badge only |
| `danger` | accent | — | destructive confirm |
Contrast: text on panel ≥ 4.5:1; if a theme fails it, fall back to `#FFFFFF`/`#9AA0A6`. Colour is never the only signal: on/off also differs by tile frame and the ON/OFF tag.

### 3.4 Shapes (all drawn with `fill`, no textures needed; or a 9-slice sprite sheet in `textures/gui/pk/`)
- **Stepped corner**: corners cut by 1 px at scale ≥2 (2 px at scale 4 effectively via GUI px). `PkDraw.stepRect(x,y,w,h,r=1..2)`.
- **Panel**: stepped rect `panel`, 1-px bevel (top/left `panelHi`, bottom/right `obsidian`), hard shadow 2 px down-right `#000` 50 %.
- **Slot/well**: inverted bevel (dark top/left, light bottom/right), fill `obsidian`.
- **Button**: block with 2-px bottom lip (`accentDark` for primary); pressed = moves down 1 px and lip disappears (dip).
- **Toggle**: 2-slot hotbar pill (16×8): off = obsidian with grey knob left; on = accent with white knob right; knob steps in 3 frames.
- **Slider**: slot track + square knob; filled part accent.
- **Selection frame**: 1-px white frame + 1-px accent outer frame (like the launcher's selected hotbar slot).
- **Tag**: tiny stepped label (ON, NEW, BETA, SERVER-RISKY) in Blockletter 6 px.
- **Pixel rule**: dashed 2-on/1-off line for section headings.

### 3.5 Icons
- Own pixel icons, drawn by us: **16×16** (menus, list rows, HUD) and **32×32** (mod tiles). One atlas each: `textures/gui/icons16.png` (existing `icons.png` is 512×16 = 32 icons; extend) and `textures/gui/icons32.png` (new, 32 per row).
- Style: 1-px dark outline, max 4 tones per icon + accent, light from top-left, no anti-aliasing, no dithering gradients. Off state = icon drawn in `muted` silhouette (single tint pass), on state = full colour.
- One icon per module in §5 (`icon` column = atlas id). Generated sheet source kept in `tools/icons/` (PNG layers + `gen_icons.py`).

### 3.6 Motion
| Event | Animation | Time |
|---|---|---|
| Menu open | dim fades in 0→alpha in 3 steps; panel slides up 6 px in `steps(3)` | 150 ms |
| Menu close | reverse | 120 ms |
| Tab/category switch | content cross-cut (no fade): old out 1 frame, new in with 2-px slide | 90 ms |
| Tile hover | lifts 1 px, hard shadow grows 1 px | 60 ms |
| Toggle | knob 3-step move, tile frame flashes accent once | 120 ms |
| Toast in/out | slide from edge in 4 steps | 160 ms |
| Speaking ring (party) | ring ticks accent/white every 250 ms | while speaking |
Reduce motion (local setting or bridge `reduceMotion`): every animation becomes instant; speaking ring is static.
Implementation: one `Ease.steps(t, n)` helper; animation time from `Util.getMeasuringTimeMs()`, never per-frame allocations.

### 3.7 Sounds
Own short UI sounds (`sounds/ui/`), ≤ 0.15 s, −18 LUFS: `ui.click` (tile/button), `ui.toggle_on`, `ui.toggle_off`, `ui.open`, `ui.close`, `ui.toast`, `ui.error`. Played on the vanilla MASTER×UI channel; off when "UI sounds" is off or master volume is 0. Key Sounds (existing) are separate.

### 3.8 Scaling (GUI scale 1–4 and Auto)
- Design unit = 1 GUI px. Layouts are computed from `width/height` in GUI px every `init()`; nothing hard-coded to screen px.
- Breakpoints by GUI width: **compact** < 420 (sidebar collapses to icons only, 3-column grid), **normal** 420–640 (4–5 columns), **wide** > 640 (6–7 columns, settings panel docks right instead of replacing the grid).
- Tile size: 52×56 GUI px (32 px icon + label) at normal; 44×48 compact.
- Fonts: Inter atlas chosen per scale (exists); Blockletter is pixel art and scales by integer GUI scale only.
- Must pass at 1280×720 scale 2/3, 1920×1080 scale 2/3/4, 2560×1440 Auto, 3840×2160 scale 4: no clipped or overlapping text (screenshot check in §7).

### 3.9 Theming with the launcher
- `theme` / `theme.changed` → `PkTheme.applyLauncher(tokens)`; derived tokens recomputed once (not per frame).
- Precedence: player's custom accent/background in PK Client (Settings) > launcher theme > PK defaults (existing `PkTheme.baseAccent()` rule: PK Red tile always paints PK red).
- Menu backgrounds: existing animated pixel themes (`ThemeBackground`, `ExtraThemes`, 11 themes, Theme Store). Title/pause use them; the in-world mod menu uses the dimmed world, never a moving background (performance + readability).
- "PK Pixel style" off → classic PK look (rounded 2-px, existing `PkButton`/`GlassButton`) to match the launcher's toggle (`pk.ui.pixel`). NEW: read it from `theme.style` when the launcher adds that field.

---

## 4. Screens (with wireframes)

All wireframes are at "normal" width. `▣` = 32×32 icon, `■` = 16×16 icon, `[ ]` = button, `(●)` toggle on, `(○)` off.

### 4.1 Mod Menu (Right Shift) — the core screen
Opens over the world (world keeps running in multiplayer; pauses in singleplayer like the pause menu). Status: **partial** (`PkModsScreen` grid with categories All/HUD/PvP/Visual/Utility/Get exists; this is the redesign).
```
┌──────────────────────────────────────────────────────────────────────────────┐
│ [P] PK CLIENT   ⌕ Search mods and settings…   Ctrl+F        ◆ 250   ■ ■  ✕  │ ← header: coins chip, Edit HUD, Settings, close
├────────────┬─────────────────────────────────────────────────────────────────┤
│ ★ Favourites│ PRESETS: [Clean] [PvP●] [BedWars] [Survival] [Streaming] [+ Save]│ ← preset chips (playstyle)
│ ▦ All      │ SPEED:   [Potato] [Most FPS] [Balance●] [Pretty]                 │ ← speed presets
│ ▤ HUD      ├─────────────────────────────────────────────────────────────────┤
│ ⚔ PvP      │ ┌──────┐ ┌──────┐ ┌──────┐ ┌──────┐ ┌──────┐ ┌──────┐            │
│ ◐ Visual   │ │  ▣   │ │  ▣   │ │  ▣   │ │  ▣   │ │  ▣ ⚠ │ │  ▣   │            │
│ ✦ Utility  │ │ FPS  │ │ CPS  │ │KEYSTR│ │ZOOM  │ │FREELK│ │CROSSH│            │
│ ☰ Chat     │ │ ON ⚙ │ │ OFF ⚙│ │ ON ⚙ │ │ ON ⚙ │ │ OFF ⚙│ │ ON ⚙ │            │
│ ♪ Social   │ └──────┘ └──────┘ └──────┘ └──────┘ └──────┘ └──────┘            │
│ ⚡ Speed    │ ┌──────┐ ┌──────┐ …   (big icon tiles, 6 per row)               │
│ ⬇ Get mods │                                                                 │
│ ─────────  │                                                                 │
│ ■ Waypoints│                                                                 │
│ ■ Wardrobe │                                                                 │
│ ■ Party    │                                                                 │
├────────────┴─────────────────────────────────────────────────────────────────┤
│ 23 of 87 on · Server: mc.hypixel.net · 2 mods off here (why?)   [All off] [Edit HUD]│ ← footer
└──────────────────────────────────────────────────────────────────────────────┘
```
Behaviour:
- **Tile**: 32×32 icon, name (Blockletter, 1 line, ellipsis), state tag ON/OFF, gear in the corner. Left-click tile = toggle. Right-click or gear = open settings (§4.2). Middle-click or `F` with hover = favourite (star drawn top-left). Hover shows a tooltip (Inter): one sentence + keybind + "Server-risky" line if applicable.
- Tile states: on (accent frame + full-colour icon), off (obsidian + muted icon), **blocked here** (striped dim + padlock + tooltip "Off on this server: the server asked" or "…not on this version"), install-type tiles (Get mods: "GET" button, progress bar in tile while downloading).
- **Search**: typing anywhere starts search (`/` or Ctrl+F focuses). Searches module names, keywords, each setting's label, PK pages. Results: tiles first, then a "Settings" list (`■ Zoom › Smooth zoom`) that jumps into the setting with a 1 s accent flash. Existing `util/Search` (fuzzy) reused.
- **Categories** (sidebar): Favourites, All, HUD, PvP, Visual, Utility, Chat, Social (party, voice, wardrobe, friends), Speed (FPS presets + perf toggles), Get mods (Modrinth installs). Counts on the right of each row ("12").
- **Preset chips**: apply a playstyle preset (§4.4) with a 1-line undo toast. Active chip = accent; "Custom" appears when the player has changed anything since.
- **Footer**: count of active modules, current server + how many modules are blocked there (click → explains), **All off** (panic toggle; second click restores), Edit HUD.
- Keyboard: arrows move focus across tiles, Space toggles, Enter opens settings, Tab cycles sidebar/grid/search, Esc closes (from settings: back to grid). Controller via vanilla navigation.
- Close: Esc or Right Shift; state of category/scroll remembered for the session.

### 4.2 Per-mod settings panel
Wide: docks on the right (grid shrinks). Normal/compact: replaces the grid with a back arrow.
```
┌─ ← CROSSHAIR ─────────────────────────────────── (●) ON ┐
│ ┌────────── preview ──────────┐  Style   [Cross][Dot][Circle][T][X]…│
│ │       live preview on       │  Size    ■■■■■■□□□□  5              │
│ │   world snapshot / sky      │  Gap     ■■□□□□□□□□  2              │
│ └─────────────────────────────┘  Colour  [■ #FFFFFF] [swatches…]    │
│ ── Hit colour ─────────────────  Outline (●)   Dot (○)              │
│ ── Block outline ──────────────  Highlight target (●)  [■ #F2333F]  │
│ Keybind: none [Set]   Show on servers: Always ▾                      │
│ [Reset to default]                         [Copy share code]         │
└──────────────────────────────────────────────────────────────────────┘
```
Rules: every module's settings are declared in its schema (§6.2) and rendered by one generic panel: toggle, slider (int/float with unit), choice chips, colour (swatches from theme + hex + alpha), keybind, text, list editor (e.g. quick phrases), position link ("Move on screen" → HUD editor focused on this element). Modules with a big custom editor (Crosshair, Waypoints, HUD) open their own screen from a "Open editor" button. Changes apply live; config saves debounced 500 ms off-thread.

### 4.3 HUD Editor (Right Ctrl, or Edit HUD)
Status: **partial** (`HudEditorScreen` drag + `HudLayout` collision step exist; missing snapping guides, per-element scale, profiles, right-click settings).
```
┌──────────────────────────────────────────────────────────────────────┐
│ ┌FPS 143┐                      ┌── N ─ NE ─ E ──┐        ┌PING 42┐   │
│ └───────┘                         ┆ (center guide)        └───────┘   │
│ ┌W ┐┌LMB┐                                                             │
│ │A S D││RMB│      ┌ drag box, blue? NO → accent frame ┐               │
│ └─────┘└───┘      │ TARGET  Steve ♥ 14  ⛨ 3          │ ← selected     │
│                   └ ◢ scale handle ┘                   x 412 y 233    │
│ ┌ ⛨ armor ┐                                                          │
├──────────────────────────────────────────────────────────────────────┤
│ Profile: [Default ▾] [+] [Rename] [Delete]   Grid (●) 4px   Snap (●)  │
│ [+ Add element]  [Reset layout]  [Undo] [Redo]      [Done]            │
└──────────────────────────────────────────────────────────────────────┘
```
- Drag with left mouse; **snap** to screen edges, centre lines, and other elements' edges/centres within 4 GUI px (accent guide lines while snapping); hold Shift to disable snapping; arrow keys nudge 1 px (Shift = 10).
- **Scale**: mouse wheel over an element or drag the corner handle: 50–300 % in 10 % steps.
- Right-click element → small popover: Settings (opens §4.2), Hide, Background on/off, Text shadow, Colour, Align (left/centre/right anchoring).
- Anchors: position stored as anchor (9-point) + offset so layouts survive resolution and GUI-scale changes.
- **Profiles**: named layouts; can be bound to a server address ("Use on mc.hypixel.net") and auto-switch; per launcher instance default via `hello.ok.instanceId`. Share code = base64 of the profile JSON (≤ 4 KB), Import from clipboard.
- Undo/redo 50 steps. Invisible elements shown as dashed ghosts in the editor only.
- Party overlay, voice indicator, Dynamic Island and toasts are movable HUD elements too.

### 4.4 Playstyle presets
Chips in the Mod Menu + a page "Presets" in PK Menu Settings. A preset is a partial config (list of module on/off + chosen settings + HUD profile name); applying shows "PvP preset on · Undo".
| Preset | On | Off / changed |
|---|---|---|
| **Clean** | FPS (small), Direction bar off, minimal crosshair, toggle sprint | most HUD; no keystrokes; chat compact |
| **PvP** | Keystrokes, CPS, Combo, Reach display (where allowed), Armor, Potions, Custom crosshair, Hit colour, Low fire, Low shield, Hitboxes (singleplayer), No hurt-cam shake, 1.7 animations, Target HUD (where allowed), FOV fixed | Motion blur off, Dynamic lights off, Item physics off |
| **BedWars** | PvP set + Item counter (wool, iron, gold, diamonds, emeralds), TNT timer, Team view-safe nametags, Quick phrases list "gg / go mid", Scoreboard tweaks (hide numbers), Bed-break toast | Freelook off by default |
| **Survival** | Coordinates + biome + day, Waypoints + death waypoint, Light level overlay key, Chunk borders key, Armor durability %, Saturation HUD, Clock, Shulker preview, Item physics, Dynamic lights | PvP HUD off |
| **Streaming** | Streamer mode (hide coords, server IP, nicks, party chat bodies), Clean HUD, Clip button visible, Chat timestamps | Coordinates off, server address off, DMs toasts without text |
Player can **Save current as preset** (named, max 10) and share via code.

### 4.5 Speed presets (FPS)
Chips under Presets and on PK Menu → Performance. Status: **partial** (Light/Ultra installs of Sodium/Lithium/FerriteCore/ImmediatelyFast/Entity Culling exist in Performance page).
| Preset | What it changes (vanilla options + installed mods' configs where present) |
|---|---|
| **Potato** | render distance 6, simulation 5, graphics Fast, clouds off, particles Minimal, entity distance 50 %, biome blend 0, mipmaps 0, smooth lighting off, entity shadows off, max FPS = refresh, VSync off, PK visual modules off (motion blur, dynamic lights, item physics), menu theme static |
| **Most FPS** | Potato but render distance 8 and Fast leaves; suggests installing Sodium + Lithium + Entity Culling + ImmediatelyFast + FerriteCore + ModernFix + MoreCulling (one click, Modrinth, version-aware) |
| **Balance** | render 12, Fancy, particles Decreased, clouds Fast, smooth lighting on, mipmaps 2 |
| **Pretty** | render 16+, Fancy/Fabulous where stable, all particles, clouds Fancy, biome blend 5, dynamic lights + shaders allowed |
Rules: show a before/after **measured** FPS (30 s fixed sample using the existing FPS monitor) — never invented multipliers. "Restore my settings" snapshot taken before the first preset. Mod installs need restart unless live switching exists ("Applies after restart" + Restart now via launcher).

### 4.6 Party overlay, party chat, voice controls
Data: `party.state` (exists in protocol). Voice audio runs **in the launcher** (WebRTC), the game only shows state and sends controls.
```
HUD (corner from overlay.corner, movable):     Party panel (Mod Menu → Social → Party, or key P):
┌ PARTY 3/5 ───────────┐                        ┌─ PARTY ─────────────────────────────── 3/5 ┐
│ [☻]▹ Ahmad  ♛  ■mic  │  ▹ = speaking ring     │ [☻] Ahmad (you, host)   mic ON   [Mute]    │
│ [☻]  Ayyan     ■mic  │                        │ [☻] Ayyan                 speaking          │
│ [☻]  Rohxama  ✕mic ▣ │  ▣ = sharing screen    │ [☻] Rohxama   mic muted   sharing screen    │
├──────────────────────┤                        │ ─ chat ──────────────────────────────────── │
│ Ayyan: join bedwars? │  last 5 lines, fade    │ Ayyan: join bedwars?                        │
└──────────────────────┘  after 10 s            │ [Type a message…                 ] [Send]   │
                                                │ Voice: [Mic ●] [Deafen ○] Mode: [Open|PTT]  │
                                                │ (Invite friends / Leave: in PK Launcher)    │
                                                └─────────────────────────────────────────────┘
```
- Heads: player's skin face from the name (cached; `?` block when unknown). Speaking ring = 1-px stepped ring around the head, ticks when `speaking`.
- Keys (rebindable, category "PK Client"): **V** push-to-talk (only in PTT mode, sends `ptt_down/ptt_up`), **M** toggle mute, **N** toggle deafen (SPEC 3.0 keys), **P** party panel, **Y** open party chat line (types into a PK chat box; Enter sends `party.chat`, never to the server). Party chat lines are clearly prefixed `[PARTY]` in accent and never go to server chat.
- Respect `overlay.party/chat/fps/ping` from the launcher; local toggles override.
- Not in a party: HUD element hidden; panel shows "Not in a party — open PK Launcher → Party to start one" (+ NEW `party.invite` buttons when the feature exists).
- Streamer mode hides chat bodies ("Ayyan sent a message").

### 4.7 Waypoints screen
Status: **exists** (`WaypointsScreen`, key B, beams, death waypoint). Redesign to PK Pixel:
```
┌─ WAYPOINTS · Overworld · this world ───────────────── [+ Add here] ┐
│ ⌕ Search                                  Show: [All][Overworld][Nether][End] │
│ ■ Home        123 / 64 / -88     52 m   (●) beam  [■ colour] [⋯]  │
│ ■ Nether hub  …                         …                         │
│ ☠ Last death  …   auto-removed when you get within 3 blocks       │
├────────────────────────────────────────────────────────────────────┤
│ Beams (●)  Labels (●)  Death waypoint (●)  Max distance [■■■□] 2k │
└────────────────────────────────────────────────────────────────────┘
```
Add: name, colour, icon (16 own icons), dimension auto, coords prefilled; "Share to party chat" (NEW, sends coords text via `party.chat`); "Copy as text". Saved per world/server in `config/pk-client-waypoints.json` (exists). Server-risky: none (no entity info).

### 4.8 Cosmetics / Wardrobe preview (key **K** by default; M is mute)
Launcher-owned cosmetics only (feature `cosmetics`, NEW).
```
┌─ WARDROBE ───────────────────────────────────────────────────────────┐
│ ┌──────────────┐  Slots: [Hat] [Back] [Aura] [Emote] [Badge]          │
│ │  3D player   │  ┌──┐┌──┐┌──┐┌──┐┌──┐   owned items as inventory slots│
│ │  drag=rotate │  │▣ ││▣ ││▣ ││▣ ││LK│   locked = "Get in PK Launcher"   │
│ │  (own skin)  │  └──┘└──┘└──┘└──┘└──┘   (last slot = locked item)     │
│ └──────────────┘  Cape: official capes this account owns ▾ (Mojang)    │
│                   Wavy cape (●)   Show others' cosmetics (●)           │
│ [Equip] [Unequip]                         ◆ 250  [Open store in launcher]│
└──────────────────────────────────────────────────────────────────────┘
```
Rules: buying happens only in PK Launcher's store; the game shows owned items and an "Open store in launcher" button (NEW message `ui.open {page:"store"}`). **No capes are sold or given by PK**; the Cape row lists only official capes from `profile.capes` and changing it is done by the launcher via the official API (NEW `cape.select {id, capeId}`). Wavy cape animates the official cape client-side only. Cosmetics are visible only to PK Client users (client-side render) and never affect hitboxes or visibility. Before launch, re-check the current Minecraft Usage Guidelines for cosmetics/monetisation.

### 4.9 Title screen and pause screen
Title (**exists**, `PkTitleScreen`; restyle to PK Pixel):
```
┌──────────────────────────────────────────────────────────────────────┐
│ [P] PK CLIENT           ◆ 250   ☻ Ahmad ▾               ⚙  ✕          │
│                                                                      │
│  ┌──────────────────────┐           ┌──────────────────────────────┐ │
│  │ ▶ CONTINUE           │           │      3D own-skin bust        │ │
│  │   "My Survival" · 2h │           │   on red block stage,        │ │
│  ├──────────────────────┤           │   head follows mouse         │ │
│  │ ■ Singleplayer       │           │   "Playing as Ahmad"         │ │
│  │ ■ Multiplayer        │           └──────────────────────────────┘ │
│  │ ■ Realms             │  QUICK JOIN  [▣ Hypixel 41k] [▣ …]         │
│  │ ■ PK Menu            │  NEWS        PK Launcher 0.30 is out       │
│  └──────────────────────┘  PARTY       3/5 · Ayyan speaking          │
├──────────────────────────────────────────────────────────────────────┤
│ Options · Mods · Skins · Accounts · Language · Accessibility · Quit   │
│ Minecraft 1.21.4 · Fabric · PK Client 0.5.1     Not affiliated with Mojang│
└──────────────────────────────────────────────────────────────────────┘
```
Pause (**exists**, `PkPauseScreen`): dimmed world, left column Back to game / Options / Advancements / Statistics / Open to LAN / PK Menu / Save and quit; right "tools" column Waypoints, Screenshots, Clip last 30 s, Party, HUD editor, Mod menu. "Classic" toggles for both exist and stay.

### 4.10 Loading screen
**Exists** (`SplashOverlayMixin`, `PkSplash`): Mojang Studios logo kept, PK co-brand smaller, real progress bar in accent, plain step text, "Classic Mojang loading screen" toggle. Restyle: segmented pixel bar (blocks fill one by one), Blockletter step text. Must never hide Mojang's logo.

### 4.11 Server list with PK Quick Join
Replaces/extends vanilla Multiplayer (toggle "Classic server list").
```
┌─ MULTIPLAYER ───────────── ⌕ Search ── [Add server] [Direct] [Refresh] ┐
│ QUICK JOIN (from PK Launcher)                                          │
│  [▣ Hypixel  41,203 ▮▮▮▮ 38ms] [▣ …] [▣ …]   ← real ping & counts      │
│ YOUR SERVERS                                                           │
│  ▣ My SMP        12/20   ▮▮▮▯ 64ms   MOTD line…      [Join] [⋯]        │
│  ▣ LAN: Ayyan's world …                                                │
│ PARTY: Ayyan is on mc.hypixel.net  [Join them]       (needs presence)   │
└────────────────────────────────────────────────────────────────────────┘
```
Rules: Quick Join comes from `quickjoin.list`; pings via vanilla `MultiplayerServerListPinger` off-thread; server icons from the ping; filters (NEW): All / PvP / Survival / Minigames from the launcher's category data when available. All vanilla actions (edit, delete, reorder, resource-pack prompt) still work.

### 4.12 Notifications / toasts
- One toast system (`PkToasts`) for: module blocked by server, preset applied (with Undo), install progress/done, skin/account results, party join/leave, party chat while menu closed (optional), friend online / DM / party invite / reward (NEW `notify`), clip saved, screenshot taken.
- Look: panel 160×32 GUI px, 16 px icon left, title Blockletter, body Inter 1 line, action button optional (Undo / Join / Open). Corner configurable (default top-right), stacked max 3, 4 s (8 s with action). Movable in HUD editor. Never cover the hotbar or chat input. Silent when the game is in a "do not disturb" state (Streaming preset or DND toggle).

### 4.13 Screenshot and Clip button
- **Screenshot**: F2 as vanilla; toast with thumbnail: [Open] [Copy] [Share to party] (NEW `screenshot.share`). Gallery screen exists (`ScreenshotsScreen`).
- **Clip** (Studio): **Alt+F10** is captured globally by PK Launcher's Studio replay buffer (launcher side, Win32 hotkey). In game: a "Clip last 30 s" button on the pause menu and a rebindable in-game key (unbound by default, to avoid double-firing with the global hotkey) send NEW `clip.save {id, seconds}`; result toast "Clip saved — open in Studio" (button sends NEW `ui.open {page:"studio"}`). Show a small REC dot HUD element while the launcher reports the buffer is on (NEW field in `game`/`clip` state).

### 4.14 PK Menu (existing 13-page app)
Stays as the "big" menu (Home, Mods, Shaders, Resource Packs, Skins, Accounts, Visuals, Performance, HUD, PvP, Voice, Friends, Settings). The Mod Menu (§4.1) is the fast toggle surface; PK Menu pages hold install flows, skin/account, shaders/packs. Both share widgets, tokens and search index. Restyle every page to PK Pixel (Phase B).

---

## 5. Feature catalogue

### 5.1 Legend
- **Safety**: **S** = safe everywhere. **R** = server-ban-risky: default **off on multiplayer servers**, on in singleplayer/LAN; turns on for a server only when the player adds it to the allow-list **and** the server has not disabled it (§5.3). **X** = singleplayer/LAN only.
- **Status** as of 2026-11-27: exists / partial / new.
- **Priority**: P0 = first release of the redesign; P1 = next; P2 = later.
- Default = default in the "Clean"-equivalent first-run config.

### 5.2 Catalogue

| # | Module | Cat | What it does | Default | Safety | Status | Pri |
|---|---|---|---|---|---|---|---|
| **HUD** |||||||
| 1 | FPS | HUD | FPS, optional 1% low | on | S | exists | P0 |
| 2 | Ping | HUD | Server ping from tab list | on | S | exists | P0 |
| 3 | Coordinates | HUD | XYZ, facing, optional nether-equivalent | on | S | exists | P0 |
| 4 | Direction bar | HUD | Compass strip at top | on | S | exists | P0 |
| 5 | Biome | HUD | Current biome | off | S | exists | P1 |
| 6 | Clock | HUD | Real time 12/24 h | off | S | exists | P0 |
| 7 | Day counter | HUD | Minecraft day | off | S | exists | P1 |
| 8 | Memory | HUD | RAM used/max | off | S | exists | P1 |
| 9 | Server address | HUD | Current server (hidden in Streamer mode) | off | S | exists | P1 |
| 10 | Speed | HUD | Blocks/second | off | S | exists | P1 |
| 11 | Potion effects | HUD | Effects with time; replaces vanilla icons | on | S | exists | P0 |
| 12 | Armor status | HUD | Armor + held item durability (%, bar) | on | S | exists | P0 |
| 13 | Item counter | HUD | Arrows, totems; NEW configurable items (wool, pearls, gapples, iron…) | off | S | partial | P0 |
| 14 | Playtime / session | HUD | Session time | off | S | new | P1 |
| 15 | Stopwatch | HUD | Start/stop by key | off | S | new | P2 |
| 16 | Saturation | HUD | Hunger saturation + exhaustion overlay | off | S | new | P1 |
| 17 | Pack display | HUD | Active resource pack name | off | S | new | P2 |
| 18 | Hotkeys | HUD | Shows modules that have keys and their state | off | S | new | P2 |
| 19 | Dynamic Island | HUD | Top pill: time/FPS/ping, expands for clip, party speaking, music | off | S | new | P1 |
| 20 | Boss bar | HUD | Move/scale/hide boss bar | on | S | new | P1 |
| 21 | Scoreboard | HUD | Move/scale, hide red numbers, background | on | S | new | P0 |
| 22 | Tab list | HUD | Ping as number, heads, hide header | off | S | new | P2 |
| 23 | Titles | HUD | Scale/position of titles | off | S | new | P2 |
| 24 | Cooldowns | HUD | Item cooldowns (pearl, shield) | off | S | new | P1 |
| 25 | TNT timer | HUD | Countdown over primed TNT | off | S | new | P1 |
| 26 | Target HUD | PvP | Name, head, armor, distance of the player you're fighting; health only when the server already shows it | off | R | new | P1 |
| **PvP** |||||||
| 27 | Keystrokes | PvP | WASD/space/LMB/RMB with CPS | off | S | exists | P0 |
| 28 | CPS | PvP | Clicks per second | off | S | exists | P0 |
| 29 | Combo counter | PvP | Hits in a row | off | S | exists | P0 |
| 30 | Reach display | PvP | Distance of your last hit (display only) | off | R | exists | P0 |
| 31 | Toggle sprint / sneak | PvP | Vanilla toggle options + HUD state | off | S | exists | P0 |
| 32 | Custom crosshair | PvP | 7 shapes, size/gap/thickness/colour/outline/dot, target highlight | off | S | exists | P0 |
| 33 | Hit colour | PvP | Damage tint colour/opacity | off | S | partial (not verified by eye) | P0 |
| 34 | Block outline | Visual | Colour, thickness, fill | off | S | exists | P0 |
| 35 | 1.7 animations | PvP | Old sword-block/rod/bow/eat/hit animations (client visual only) | off | S | new | P1 |
| 36 | Low fire | PvP | Lower fire overlay | off | S | new | P0 |
| 37 | Low shield | PvP | Lower/hide offhand shield | off | S | new | P0 |
| 38 | Hitboxes | PvP | Entity hitbox outlines, colours, look vector | off | X (S on allow-list) | new | P1 |
| 39 | Hurt cam | PvP | Reduce/remove camera shake | off | S | new | P0 |
| 40 | Kill effects | PvP | Own particles/sound on your kill (only you see) | off | S | new | P1 |
| 41 | No bobbing | Visual | View bobbing off but keep hand bob option | off | S | new | P1 |
| 42 | FOV changer | Visual | Fixed FOV, disable speed FOV | off | S | new | P1 |
| **Visual** |||||||
| 43 | Fullbright | Visual | Gamma override | off | S | exists | P0 |
| 44 | Colour filter | Visual | 9 filters + sat/contrast/brightness, world only | off | S | partial (rests on 1.21.6+) | P1 |
| 45 | Motion blur | Visual | Frame blend strength 0–100 %, auto-off with shader blur | off | S | new | P0 |
| 46 | Menu blur | Visual | Blur world behind vanilla screens (option; PK screens use solid dim) | off | S | new | P2 |
| 47 | Time changer | Visual | Client-side time of day (hour slider) | off | S | new | P0 |
| 48 | Weather changer | Visual | Hide rain/thunder client-side | off | S | new | P0 |
| 49 | Atmosphere | Visual | Sky/fog tint, fog distance | off | S | new | P2 |
| 50 | Item physics | Visual | Dropped items lie flat/roll | off | S | new | P1 |
| 51 | 2D items | Visual | Dropped items as sprites | off | S | new | P2 |
| 52 | Chunk borders | Visual | Chunk grid key (like F3+G, styled) | off | S | new | P0 |
| 53 | Light level | Visual | Overlay of block light ≤ 7 around you | off | S | new | P0 |
| 54 | Dynamic lights | Visual | Held torches light area (own impl or one-click LambDynamicLights) | off | S | new | P1 |
| 55 | Nametags | Visual | Own nametag visible in F5, background, shadow, scale, PK badge | on | S | new | P1 |
| 56 | Wavy cape | Visual | Physics-like animation of the **official** cape | off | S | new | P1 |
| 57 | 3D skin layers | Visual | One-click install (3D Skin Layers) | off | S | new | P2 |
| 58 | Particles | Visual | Multiplier, hide types, always crits | off | S | new | P2 |
| 59 | Glint colour | Visual | Enchant glint colour/speed | off | S | new | P2 |
| 60 | Shiny pots | Visual | Potion glint on/off | off | S | new | P2 |
| 61 | Aspect ratio | Visual | Stretched/fixed aspect | off | S | new | P2 |
| 62 | Clear glass | Visual | Borderless glass (built-in pack) | off | S | new | P2 |
| 63 | Menu themes | Visual | 11 animated pixel backgrounds, Theme Store | on | S | exists | P0 |
| 64 | PK Look pack | Visual | PK-styled vanilla widgets (built-in pack) | on | S | exists | P0 |
| **Utility** |||||||
| 65 | Zoom | Utility | Hold C, scroll to adjust, smooth | on | S | exists | P0 |
| 66 | Freelook | Utility | Hold Left Alt, camera turns, body doesn't | on (SP) | R | exists (fix server default) | P0 |
| 67 | Waypoints + death waypoint | Utility | Beams, labels, per world | on | S | exists | P0 |
| 68 | Screenshot gallery | Utility | Browse/open/delete | on | S | exists | P0 |
| 69 | Key sounds | Utility | Own keyboard/mouse sounds | off | S | exists | P1 |
| 70 | Shulker preview | Utility | Contents tooltip | off | S | new | P1 |
| 71 | Scrollable tooltips | Utility | Scroll long tooltips | off | S | new | P2 |
| 72 | Durability numbers | Utility | Numbers on items | off | S | new | P1 |
| 73 | Minimap | Utility | Terrain-only minimap, no entity dots | off | R | new | P2 |
| 74 | Replay | Utility | One-click ReplayMod install | — | S | exists (install tile) | P1 |
| 75 | Screenshot uploader/share | Utility | Share to party / copy | off | S | new | P2 |
| 76 | Streamer mode | Utility | Hides nicks, IP, coords, chat bodies; blurs nothing, replaces text | off | S | new | P0 |
| 77 | Nick hider | Utility | Replace your name locally | off | S | new | P2 |
| 78 | WAILA | Utility | What block/entity you look at (no hidden data) | off | S | new | P2 |
| **Chat** |||||||
| 79 | Chat tweaks | Chat | Timestamps, stack repeats, mention highlight, right-click copy | on | S | exists | P0 |
| 80 | Chat heads | Chat | Player heads next to messages | off | S | new | P1 |
| 81 | Chat history | Chat | Keep chat across worlds, longer history, search | off | S | new | P1 |
| 82 | Command protection | Chat | Confirm before sending typos like "/l" vs "l", or a password-looking line | on | S | new | P1 |
| 83 | Quick phrases (AutoText) | Chat | Key → message/command, min 2 s between sends | off | R | new | P1 |
| 84 | Auto GG | Chat | Sends "gg" after a recognised game end (server-specific) | off | R | new | P2 |
| **Social (PK)** |||||||
| 85 | Party overlay | Social | Members, speaking, mic state, last chat | on | S | partial (protocol yes, UI no) | P0 |
| 86 | Party chat | Social | In-game line to launcher party | on | S | partial | P0 |
| 87 | Party voice controls | Social | Mute/deafen/PTT keys to launcher voice | on | S | partial | P0 |
| 88 | Proximity voice | Social | Simple Voice Chat one-click install + settings; later PK proximity via launcher (positions over bridge) | off | S | partial | P1 |
| 89 | Friends & presence | Social | Friends online, join friend's server (NEW `presence`) | on | S | new | P1 |
| 90 | Wardrobe / cosmetics | Social | Launcher-owned cosmetics, official capes | on | S | new | P1 |
| 91 | PK badge | Social | Badge beside nametag of PK users (hideable) | on | S | new | P2 |
| 92 | Emote wheel | Social | Owned emotes, visible to PK users | off | S | new | P2 |
| 93 | Toasts / notifications | Social | §4.12 | on | S | new | P0 |
| 94 | Clip button | Social | §4.13 (Studio) | on | S | new | P0 |
| 95 | Discord activity | Social | Done by launcher RPC from `game.status`; game toggle "Share server name" | on | S | exists (launcher) | P0 |
| **Speed** |||||||
| 96 | Speed presets | Speed | Potato / Most FPS / Balance / Pretty | Balance | S | partial | P0 |
| 97 | FPS monitor | Speed | FPS, 1% / 0.1% lows, frame-time graph, memory | — | S | exists | P0 |
| 98 | Background limiter | Speed | 5–15 FPS when unfocused/AFK | on | S | new | P0 |
| 99 | FPS target mode | Speed | Lowers render distance when below target, restores | off | S | new | P1 |
| 100 | Benchmark | Speed | Fixed camera path, before/after | — | S | new | P2 |
| 101 | Performance mods | Speed | One-click Sodium, Lithium, FerriteCore, ImmediatelyFast, Entity Culling, ModernFix, MoreCulling, Dynamic FPS (Modrinth, verified) | — | S | partial | P0 |
| **Get mods / content** |||||||
| 102 | Discover | Get | Modrinth search filtered to this version, one-click + deps | — | S | exists | P0 |
| 103 | Shaders one-click | Get | Iris + Sodium + pack | — | S | exists | P0 |
| 104 | Skin changer | Get | Upload/library via launcher API | — | S | exists | P0 |
| 105 | Account switcher | Get | Launcher accounts, relaunch | — | S | exists | P0 |
| **Presets** |||||||
| 106 | Playstyle presets | — | Clean/PvP/BedWars/Survival/Streaming + own | Clean | S | new | P0 |

Not included on purpose: X-ray packs, entity radar/ESP, auto-clicker, health of other players beyond what the server shows, anything that reads hidden server data.

### 5.3 Server safety (allow-list and opt-out)
Decision order for an **R** module on a multiplayer server:
1. Version supports it? else "Not on this version".
2. **Server opt-out** says disabled? → off, padlock, toast once "Off here: this server doesn't allow Freelook". Sources, any of:
   a. Plugin channel `pk-client:policy` (Fabric `ClientPlayNetworking` custom payload) with JSON `{"disable":["freelook","reach","minimap"]}` — documented for server owners in `docs/SERVERS.md` (NEW).
   b. NEW bridge `server.policy` from the launcher's backend list (owner-maintained, by address/suffix).
   c. Built-in list `assets/pk-client/policy/servers.json` shipped in the jar (owner-maintained; no third-party claims copied).
3. **Player allow-list** (per server address, PK Menu → Settings → Servers, or the tile's "Allow on this server") → on if the player turned it on. Default for R modules on any server: **off**.
Singleplayer/LAN: R and X modules follow their normal toggle.
Moving to a new server re-evaluates on join (`ClientPlayConnectionEvents.JOIN`).

---

## 6. Architecture

### 6.1 Module system
```java
public abstract class PkModule {
    public final String id;          // stable, lowercase: "freelook"
    public final Category category;  // HUD, PVP, VISUAL, UTILITY, CHAT, SOCIAL, SPEED, GET
    public final int icon32, icon16;
    public final Safety safety;      // SAFE, RISKY, LOCAL_ONLY
    public final SettingsSchema schema;
    protected boolean enabled;       // effective = enabled && Policy.allows(this)
    protected void onEnable() {}  protected void onDisable() {}
    public boolean supported() { return true; }   // version check
}
```
- `ModuleRegistry` holds all modules in a fixed array (no maps on the hot path). Existing `mods/Modules.java` records are migrated into it (keep ids: `fps coords ping potions armor clock keysounds day biome memory server compass combo reach items speed keystrokes cps togglesprint togglesneak zoom freelook waypoints screenshots chat fullbright filter crosshair themes replay voice shaders sodium`).
- Hooks: modules register for typed events (`HudRender`, `WorldRenderAfterEntities`, `ClientTick`, `KeyInput`, `ServerJoin`) once; the event bus iterates a pre-sized array of enabled listeners (rebuilt on toggle, not per frame).
- HUD modules extend `HudModule` (existing `HudElement` logic): `measure()` at 4 Hz, `render(DrawContext)` per frame using cached text.
- Mixins stay thin: a mixin calls one static `PkHooks.x()`; logic lives in modules (keeps the multi-version layer small).

### 6.2 Config schema (JSON, per profile)
Files under `.minecraft/config/pk-client/`:
```
config/pk-client/
  settings.json            // global: ui, theme, keys, bridge, reduceMotion, classic screens
  profiles/default.json    // module states + settings + hud layout
  profiles/<name>.json
  servers.json             // per-server: allow-list, hud profile, last preset
  presets/<name>.json      // saved playstyle presets
  waypoints.json           // (existing config/pk-client-waypoints.json migrated)
  cache/                   // heads, cosmetics assets (safe to delete)
```
Profile file:
```json
{
  "schema": 2,
  "name": "default",
  "modules": {
    "fps":       { "enabled": true,  "settings": { "showLows": false, "color": "#FFFFFF" } },
    "crosshair": { "enabled": true,  "settings": { "style": "cross", "size": 5, "gap": 2, "thickness": 2, "opacity": 100, "color": "#FFFFFF", "outline": true, "dot": false } },
    "freelook":  { "enabled": true,  "settings": { "key": "key.keyboard.left.alt", "hold": true } }
  },
  "hud": {
    "fps":   { "anchor": "top_left", "x": 4, "y": 4, "scale": 1.0, "visible": true, "background": true },
    "party": { "anchor": "top_left", "x": 4, "y": 40, "scale": 1.0, "visible": true }
  },
  "favourites": ["zoom", "freelook", "crosshair"],
  "preset": "pvp"
}
```
Rules: schema version + migration step (v1 = current flat `PkConfig` fields → v2); unknown keys kept on save (forward compatible); writes atomic (temp file + move) on an IO thread, debounced 500 ms; a corrupt file is renamed `.broken` and defaults load with a toast. Settings types: `bool, int{min,max,step,unit}, float, choice{values}, color{alpha}, key, text{max}, list<text>`.

### 6.3 UI framework (own, lightweight, retained-mode)
- `PkWidget` tree built once per screen `init()` (and on resize), not per frame. Base: bounds, visible, focusable, `render(ctx, mouse, delta)`, `mouseClicked/Released/Dragged/Scrolled`, `keyPressed/charTyped`, `tooltip()`.
- Widgets: `Panel, Label, IconTile, Toggle, Slider, ChipRow, ColorPicker, KeybindButton, TextField (wraps vanilla), ScrollList (virtualised: only visible rows render), Sidebar, SearchBox, Toast, Popover, Tabs (hotbar)`, existing `PkButton/PkToggle/PkSlider/PkSwatch/BlockButton` restyled and folded in.
- Layout helpers: `Row`, `Column`, `Grid(cols auto by width)`, padding/gap in GUI px.
- Drawing only through `PkDraw` (stepped rects, bevels, shadows, icon blits, text) over `DrawContext`; one place to port per Minecraft version.
- Focus + keyboard navigation in the tree; controller via vanilla `GuiNavigation` where possible.
- Hosted in one `PkScreen extends Screen`, which also handles dim, open/close animation, Esc, and the search index.

### 6.4 File layout (target; keep existing files, move gradually)
```
src/main/java/gg/pk/client/
  PkClient.java                 entrypoint, keybinds, lifecycle
  bridge/                       PkBridge, BridgeMessages (+ new Social/Cosmetics parsers)
  config/                       PkConfig (v1), ProfileStore (v2), Migration, ServerPolicy
  module/                       PkModule, ModuleRegistry, EventBus, Safety, SettingsSchema
  modules/hud|pvp|visual|utility|chat|social|speed/   one class per module
  hud/                          HudModule, HudLayout, anchors, existing Combat/Cps
  ui/                           PkWidget + widgets, PkDraw, PkFont, Icons, Ease, PkToasts
  screen/                       ModMenuScreen, ModSettingsPanel, HudEditorScreen, PresetsScreen,
                                PartyScreen, WardrobeScreen, WaypointsScreen, ServerListScreen,
                                PkMenuScreen (existing), PkTitleScreen, PkPauseScreen
  theme/                        PkTheme, ThemeBackground, ExtraThemes
  install/                      Discover, ModrinthInstaller
  mixin/                        thin mixins only
src/main/resources/assets/pk-client/
  textures/gui/icons16.png icons32.png pk/*.png   font/ lang/en_us.json (+ ur_pk, hi_in later)
  sounds/ui/*.ogg   policy/servers.json
tools/  pk_bridge_mock.py  MiniBridge.java  gen_icons.py  publish_jar.sh
docs/   SPEC.md BRIDGE.md VERSIONS.md CLIENT.md SERVERS.md(new) PROGRESS.md
```
All player-facing strings in `lang/en_us.json` (today it has 9 lines; move strings there as screens are rebuilt).

### 6.5 Testing
- **Unit (JUnit 5, no Minecraft)**: bridge parse/build with the §2.5–2.6 fixtures; config migration v1→v2 and round trip; policy decision table (§5.3); HUD snapping/anchor math; layout grid at widths 300/480/800; preset apply/undo; search ranking.
- **Allocation test**: run the HUD render path 10 000 times in a test harness with mocked text renderer and assert 0 bytes allocated (`ThreadMXBean.getThreadAllocatedBytes`).
- **In-game smoke** (dev client, Xvfb in CI optional): open/close Mod Menu, toggle every tile, open every settings panel, HUD editor drag, presets, with the mock bridge running; screenshot each screen at scales 2/3/4 → attach to PR.
- **Perf**: frame-time capture 60 s standing in a fixed world with default HUD; report median and p99 with/without PK Client.
- **Bridge integration**: §2.12.

### 6.6 Multi-version
Restore the family layout with **Stonecutter** (one source tree, `//? if >=1.21.9 {` comments) instead of the missing twin folders. Version-sensitive code limited to `PkDraw`, input handling, mixins and render hooks. Order: 1.21.4 → 1.21.1 → 1.21.11 → rest of 1.21.x → 1.20.x.

---

## 7. Build plan

Each phase ends with a PR to `main` (not a direct push), CI green, screenshots, and the checks listed.

| Phase | Scope | Acceptance |
|---|---|---|
| **A. Connect** (first) | Compile `feat/party-menu` WIP; wire `onParty` into a cached `PartyState`; party HUD element + M/N/V/P/Y keys; toasts system; `tools/pk_bridge_mock.py`; BRIDGE.md updated in both repos (§2.13); freelook server default fixed | §0.4 and §0.5 pass: mock + real launcher connect; overlay shows members; mute from game flips launcher mic and back within 300 ms; party chat both ways; reconnect after mock restart; no bridge work on render thread (checked with a thread assert) |
| **B. UI kit + Mod Menu** | `PkWidget` framework, PK Pixel `PkDraw`, icons32 sheet (first 40 icons), new Mod Menu (grid, sidebar, search, favourites, tile states, All off), generic settings panel, config v2 + migration, module registry migration of existing modules | Menu open ≤ 1 frame hitch; all existing modules toggle from tiles; search finds every setting; GUI scale 1–4 screenshots clean; config v1 users keep their settings |
| **C. Presets + HUD editor 2** | Playstyle + Speed presets with undo and measured FPS; HUD snapping guides, scale, anchors, profiles, per-server profiles, share codes | Applying each preset is reversible; HUD layout survives resolution/scale change; HUD ≤ 0.3 ms, 0 alloc test passes |
| **D. P0 modules** | Scoreboard, low fire, low shield, hurt cam, motion blur (≤1.21.5 first; 1.21.6+ RenderPipeline port), time/weather, chunk borders, light level, streamer mode, background limiter, item counter config, server policy (§5.3, plugin channel + built-in list) | Every P0 row in §5.2 = exists; R modules off on a test server and on in singleplayer; policy channel test with a local Fabric server |
| **E. Social through launcher** | NEW bridge features `presence`, `notify`, `clip`, `ui.open`, `party.invite/join/leave`, `cosmetics*`, `instance`, `content.changed` (launcher + client together); Party panel, Wardrobe, server list Quick Join/Party join, Clip button | Each message has a protocol.rs unit test, a client parser test and a mock entry; no token in the game (grep + review); friend online toast from a real backend in dev |
| **F. P1 modules + restyle** | Remaining P1 rows; PK Menu pages, title, pause, loading restyled to PK Pixel; launcher theme `style` sync | All P1 rows exist; visual review vs launcher screenshots (`/pk-plan/style-shots`) |
| **G. Versions** | Stonecutter; 1.21.1, 1.21.11, then all 1.21.x; GitHub releases `pk-client-<ver>-mc<mc>.jar` so the launcher auto-installs | Launcher instance page goes from "coming soon" to installed for each version; smoke test per version |
| **H. P2** | Remaining P2 rows, minimap, emotes, benchmark, Urdu/Hindi strings | — |

Definition of done for any screen: matches §3 tokens, works at GUI scale 1–4, keyboard reachable, Reduce motion respected, plain-words text, no gradients/glow/green dots, screenshot attached.

---

## 8. Changelog

### 2026-12-06 — Client v4 (branch feat/client-v4, on top of feat/client-v3)
OWNER RULE kept: nothing removed (repo, code, launcher bridge). Strictly no cheats: no X-ray, auto-totem, auto-clicker, reach, ESP, player/entity radar or cave map. Every module is a menu tile with a toggle and settings. Feature code sits in its own package with the rules in pure Java (unit-tested) and thin Minecraft glue, so it can be ported to other versions (the 1.8.9 port lives separately in `legacy/`, untouched here).

1. **Playstyle presets** (`presets/Presets` pure, `presets/PresetApply`, `screen/PresetsScreen`, module `presets`): PvP / Survival / Building / Minimal / Recording; one click switches the whole module set (saved once, not per module), shows what will turn on and how many modules change; save what's on now as your own preset (up to 12, renamable via the name box, deletable). Presets never touch cosmetics, the mini-map, Auto GG, toggle sprint/sneak, colours or menu blur. The first-launch Playstyles stay as they were.
2. **Content store** (`screen/ContentStoreScreen`, `store/ContentFilter`, `store/StoreBridge`, module `store`): tabs Mods / Packs / Shaders, Modrinth search filtered to this Minecraft version (and Fabric for mods), one-click install. Through PK Launcher when its hello lists `content.install`; otherwise direct download into this instance's `mods/`, `resourcepacks/`, `shaderpacks/` (existing `install/Discover`: required dependencies, SHA-512 check). Banner "Restart the game to use new mods". Cheat/unofficial results are hidden by a strict word filter (xray, killaura, autoclicker, aimbot, ESP, auto totem, freecam, Meteor/Wurst/…); the count of hidden results is shown.
3. **Emotes** (`emotes/Emotes` pure poses, `EmoteState`, `EmoteRender`, `EmoteSync`, `screen/EmoteWheelScreen`, mixin `PlayerEntityModelEmotePkMixin`, key G): Wave, Dance, Clap, Point, Facepalm, Sit, Shrug, Salute; our own pose maths blended into the model after vanilla, eased in/out; hold G, point, release (or click). Optional switch to third person while playing (restored after). Stops when you move, jump, sneak, attack, use an item or get hurt. Sharing: `emote.play` to the launcher only when it lists feature `emotes`; others' `emote.played` shown when "See other players' emotes" is on. **Until the launcher/backend relay exists, emotes are local only (only you see yours).**
4. **Old animations** (`oldanim/OldAnim`, mixins `HeldItemRendererPkMixin`, `ArmorFeatureRendererPkMixin`, `EquipmentRendererPkMixin`): sword "block" pose while holding use with a sword (look only; 1.21 swords can't block), hide the off-hand shield during that pose, old rod, old bow, old eat/drink bob, swing while using (client-only swing animation, no packet), armour red flash when hurt. Each has a toggle.
5. **Saturation + hunger overlay** (`hud/HungerMath` pure, `hud/HungerOverlay`, mixin `InGameHudV4PkMixin.renderFood`): saturation outline on the food bar, pulsing preview of what the held food gives. **Item durability**: % on damaged hotbar items (Hotbar Tweaks) and in Held Item Info.
6. **Arrow counter** (HUD item `arrows`, optional "only while holding a bow"), **Pack display** (HUD item `packs`, active resource packs, highest priority first, up to 8).
7. **Streamer mode** (`streamer/Streamer` pure, `StreamerText`, module `streamer`): your name → alias (You/Player/Me/Streamer) in chat, the tab list and your own nametag, keeping colours; server address hidden in the PK HUD, pause menu and PK menu; optional: coordinates hidden in the PK HUD, mini-map and F3 (`DebugHudPkMixin`). Screen only; the server still knows your name.
8. **Tab list** (`tablist/TabTweaks` pure, `PlayerListHudV4PkMixin`): numeric ping with colour, player heads on every server, sort by server order / name / ping.
9. **Hotbar tweaks** (`hud/HotbarTweaks`): slot numbers, durability %, option to hide the vanilla item name; **Held Item Info** HUD item: name, count in inventory or durability, enchant count, fades after 0–10 s.
10. **Damage & hurt cam** (`mods/DamageTweaks` pure, `DamageTweaksGame`, `ClientPlayerParticlesPkMixin`): hurt-cam strength drives vanilla's own Damage Tilt option (turning the module off sets it back to 100 %); crit/sharpness particles ×0–×5 (only on real crits). Hit tint colour stays in Hit Colour.
11. **Chat**: new Chat Search (Ctrl+F in chat, `chat/ChatSearch` pure, `screen/ChatSearchScreen`): all stored lines that contain every word, click to copy, copy all matches. Timestamps, right-click copy and stacking duplicates already existed (Chat Tweaks).
12. **Mini-map** (`minimap/*`, module `minimap`, OFF by default): top surface (`Heightmap.WORLD_SURFACE`) of chunks the game already loaded, 128×128 texture refreshed over 4 ticks, size/zoom/rotate/coords settings. No caves, no entities, no players. Turns itself off for the rest of a server visit when a chat/game message carries a known code (Xaero `§n§o§m§i§n§i§m§a§p` and fair-play `§f§a§i§r§x§a§e§r§o`, JourneyMap `§3 §6 §3 §6 §3 §6 §e` / `§d`), with a toast and the menu note. Off in replays.
13. **Quick clip** (`clip/ClipRequest` pure, `clip/QuickClip`, key F8, module `clip`): sends `studio.clip {id, seconds}` to the launcher when it lists feature `studio.clip`; toast for the result, or a toast saying PK Launcher isn't connected / is too old.

- **Bridge**: `PkBridge.on(type, handler)` lets features handle new launcher messages without touching the core switch (unknown types are still ignored).
- **Tests**: `ClientV4Test` (presets name real modules and never touch the excluded ones, plan/changes, config clamping, store cheat filter, store/emote/clip messages, emote poses/timing/wheel, saturation maths, streamer name replacement and F3 lines, tab ping/sort, particle multiplier, chat search, mini-map signals/maths, no radar code, no cheat module ids).
- **Not verified in game** (sandbox has no GPU/display): how emotes, old-animation poses, the saturation outline, hotbar numbers and the mini-map look; all new mixins are `require = 0` (a mismatch disables that one feature instead of crashing).

### 2026-12-06 — Client v3 (branch feat/client-v3, on top of feat/client-polish)
OWNER RULE kept: nothing removed (repo, code, launcher bridge). Everything is a look, readout or comfort setting; no X-ray, auto-totem, auto-clicker, reach, ESP or other PvP advantage.

- **Menu blur** (`visual/PkBlur`, `post_effect/menu_blur.json`, `shaders/post/pk_kawase.*`): own 6-pass Kawase blur (4 bilinear taps per pass), strength in 1080p pixels scaled to the framebuffer height (same look at any window size / GUI scale), taps clamped inside the image (Minecraft framebuffers repeat, so the vanilla box blur bled colour from the opposite edge), light dither on the last pass against banding, once per frame. Used by every PK screen and, by default, for vanilla menus too (`betterMenuBlur`; vanilla's Menu Background Blurriness still sets the strength there, 0 = none). Fixed: the PK pause screen drew its dim twice per frame.
- **Motion blur** (`visual/MotionBlur`): now blends before the first-person hand (hand sharp; "Blur your hand too" option), always before HUD/chat/menus; pauses in menus (chat excluded; "Keep blurring in menus" option) and restarts clean; restarts on resize/GUI scale (framebuffer size or object change), world/dimension change, camera jumps over 8 blocks (teleport/respawn) and stalls over 250 ms; history weight capped at 0.92 so trails always fade; off in ReplayMod replays. Still off by default; strength slider unchanged.
- **ReplayMod** (`compat/ReplayCompat`, no compile dependency): detects mod id `replaymod`; in a replay (camera entity class, or `ReplayModReplay.instance.getReplayHandler()`) the PK HUD, waypoint labels and totem banner are hidden (option "Show HUD in replays"), freelook, motion blur and time/weather changers are off, the vanilla pause menu is kept (ReplayMod adds its controls there) and the PK Menu pause button is not added; nothing PK is drawn over ReplayMod/jGui screens and they keep the vanilla blur. The PK lobby gets a "Replay Viewer" button (opens ReplayMod's viewer by reflection, else the classic title screen once). New/changed GameRenderer injections are `require = 0`.
- **Cosmetics** (`cosmetics/*`): 10 original 3D cosmetics drawn as a player feature layer from boxes defined in code on a plain white texture (no Mojang or third-party art, **no capes**): Top Hat, Frost Crown, Cat Ears, Headphones (head), Halo (above), Scarf (neck), Backpack, Voxel Wings (back), Orbit (aura), Cube Buddy (pet). One per slot; colour setting; hidden for invisible players/spectators, head items hidden under a helmet (option), back items hidden while gliding; never drawn in first person. PK Menu has a Cosmetics category. Sync: your set goes to PK Launcher in `client.settings` (module `cosmetics`, `settings.equipped{slot:id}`), and `cosmetics.equip {slot, itemId:"builtin:<id>"}` when the launcher announces the `cosmetics` feature; other players' cosmetics are read from an optional `cosmetics {slot:id}` field on `pk.players` entries (launcher/backend do not send it yet). "Show other players' cosmetics" toggle.
- **HUD** (`hud/HudElement`): new Premium style (default): soft dark cards, hairline edge, grey labels with white values, indigo accent (#7C83F7) for live accents (was gold/red), adjustable opacity and corner radius; Classic style kept. FPS can show the 1% low. HUD Style module (style, accent, opacity, corners, size, HUD in replays). Drag editor, per-module toggles and scale were already there.
- **PK Menu** (`menu/PkMenuOverlay`): eased open/close with a slight scale and lift (180 ms), soft blur of the world behind, smooth scrolling, animated hover lift and switch knobs, grid slide-in on category/search change, result counts, keyboard navigation (arrows, Enter, Tab for next category), Cosmetics category; gold accents replaced with neutral greys.
- **New modules**: Menu Blur, HUD Style, FPS Boost (lighter vanilla video settings, restores yours), Low Shield, Scoreboard (hide, hide numbers, scale), Hide Boss Bars, Time Changer, Weather Changer (client-side sky only), Long Chat History (up to 1000 lines), Own Nametag (third person), Zoom "press to toggle".
- **Screens**: pause menu blur + fade/slide in, server address under PAUSED, Cosmetics shortcut; loading bar with rounded track and fill.
- **Tests**: `ClientV3Test` (blur scale, motion-blur cuts and cap, cosmetics catalogue/slots/sanitising, pk.players cosmetics parsing, new settings clamping, time-changer clock, category), `compat/ReplayCompatTest`.
- **Not verified in game** (sandbox has no GPU/display): look of the blur and motion blur, cosmetic geometry/placement, ReplayMod behaviour with a real ReplayMod jar, scoreboard/low-shield/nametag mixins at runtime.

### 2026-11-28 — PK Menu v2 (branch feat/menu-v2, merged with bridge protocol 2 1c12ed2)
OWNER RULE kept: nothing removed. Old `PkModsScreen`, `PkMenuScreen` (13 pages), skin changer, bridge and every module stay; Right Shift and the pause-menu button now open the new overlay.

- **PK Menu overlay** (`menu/PkMenuOverlay`, Right Shift): full-screen PK Pixel overlay, solid dim (no blur), left rail All/HUD/Combat/Visual/World/Utility/Social with counts, search (type anywhere; matches names, keywords and setting labels), favourites row (star on a tile or middle-click), tile grid (32×32 icon, name, switch, gear), 120 ms open/close in 3 hard steps (instant with Reduce motion), status chip `PK CONNECTED` / `OFFLINE`, Edit HUD, Playstyle. Gear / right-click opens a generic settings panel (toggles, sliders, choices, colours) plus "Open editor" / "Move on screen" for modules with their own screen (crosshair, waypoints, chat, screenshots, HUD).
- **Module registry** (`menu/ModuleRegistry`, pure Java, tested) filled by `menu/PkModules` (40 modules): FPS, CPS, keystrokes, armour, potions, coordinates (+biome line, facing), direction bar, ping, clock, speed, memory, server, item counter, crosshair editor (shape/size/gap/thickness/colour/**dynamic**), hit colour, reach, combo, fullbright, block outline, **low fire**, **clear water**, **item physics**, colour filter, waypoints, death waypoint, day, biome, zoom, freelook (**off on servers by default**, "Allow on servers" toggle), toggle sprint/sneak, screenshots, key sounds, chat tweaks, **auto GG** (servers only, 15 s cooldown, never a command), party HUD. All client-side look/readout only.
- **Icons**: `tools/gen_pk_icons.py` draws every icon from hand-made 12×12 ASCII glyphs → `textures/gui/pk_icons32.png` (bevelled tile in one bright accent per category) and `pk_icons16.png`, plus generated `ui/PkIcons.java`. Category accents: HUD #35C3F3, Combat #F2333F, Visual #F5C02E, World #2FA35A, Utility #FF8A2A, Social #FF5FA2.
- **PK Pixel kit** (`ui/Pixel`, `ui/PixelButton`): 2-px bevels, hard 4-px shadow, stepped corners, Blockletter headings, pixel switch; no gradients/blur.
- **HUD editor**: snapping maths moved to `hud/HudSnap` (edges, centre, other items, then grid; tested), grid on/off (`hudGrid`, `hudGridSize`), 10 % scale steps, presets PvP / Survival / Minimal / Streamer (`hud/HudPresets`; Streamer hides coords, IP, biome), Reset, works without a world (says so). New **Party** HUD element (`HudElement.PARTY`) fed by `PkLink.party()`.
- **First launch** (`menu/FirstLaunchScreen`): "How do you play?" PvP / Survival / Builder / Performance (`menu/Playstyles`, tested); Performance also lowers vanilla video settings (only lowers). Also reachable from PK Menu → Playstyle.
- **Title screen**: PK Pixel buttons (Continue/Play, Multiplayer, PK Menu, Party, Settings, Quit), "PK" in red on the wordmark, PK profile corner (face, PK name, role badge, `LV n`, or `OFFLINE` / `NOT SIGNED IN TO PK`). New `menu/PartyScreen`.
- **Performance**: HUD values + placement computed once per tick (`HudElement.refreshAll`, `PkHud` placed-array); per-frame render walks the array, draws in two batches (all backgrounds, then content) and allocates nothing in PK code. `PkFont` caches styled text and widths per string (`util/BoundedCache`, cleared on GUI-scale change). Crosshair shape cached.
- **Settings**: still `config/pk-client.json`; every save calls the settings-sync hook.
- **Tests**: `ModuleRegistryTest`, `HudSnapTest`, `ConfigV2Test` (load/save round-trip, sync hook, sanitising, presets, playstyles, auto GG, dynamic crosshair), `BoundedCacheTest`.
- **Dev screenshots**: `-Dpk.devshots=1` walks first launch → title → menu → settings → (creates a world) HUD → HUD editor → in-game menu → party and saves `run/screenshots/pk-*.png`, then quits. Off for players; the party in those shots is sample data installed only in that mode.

### UI ↔ bridge seam (`link/PkLink`)
The menu/HUD/title only read `gg.pk.client.link.PkLink` (no networking, no Minecraft classes):
`BridgeStatus.connected()`, `ProfileSource.profile()` → `PkProfile(name, role, level)` or null, `PartySource.members()` → `PartyMember(name, host, speaking, muted)`, `SettingsSync.settingsChanged(json)` (called on every config save).
`menu/PkLinkWiring` installs the protocol-2 sources from `gg.pk.client.pk.Pk`: status = `Pk::connected`, profile = `Pk.self()`, party = `Pk.party(i)` (rebuilt only when `Pk.partyRevision()` changes), settings sync = `Pk.publishSettings(...)` in the BRIDGE.md §5.2 shape (`version`, `preset`, `modules{id:{enabled}}`, `hud{id:{x,y,scale,enabled}}`), and `Pk.onSettings(...)` applies incoming module switches without echoing. Speaking/muted are not in protocol 2 yet (always false).

## Appendix A. Sources used
- pk-client code: `bridge/PkBridge.java`, `bridge/BridgeMessages.java` (feat/party-menu 66d818a), `PkClient.java`, `mods/Modules.java`, `config/PkConfig.java`, `screen/*`, `docs/SPEC.md`, `docs/BRIDGE.md`, `docs/VERSIONS.md`, `docs/PROGRESS.md`, `build.gradle`.
- PK-Launcher code (feat/pk-style e8ff06737): `packages/app-lib/src/api/pk_bridge/{protocol,server,mod,jar}.rs`, `packages/app-lib/src/api/instance/run.rs`, `apps/app/src/api/pk_bridge.rs`, `apps/pk-launcher-ui/src/features/pk-client.js`, `apps/pk-launcher-ui/src/party/{party,settings}.js`, `apps/pk-launcher-ui/src/party/sdk/` (vendored from pk-backend feat/party 9aa52f9).
- Feature research (feature names only, nothing copied): Millida knowledge base (in-game modules, voice, overlay pages, millida.net/en/docs/launcher/…), Lunar Client mod list (holy.gg summary), Badlion mod list (badlion.net/free-minecraft-mods), Feather feature page (feathermc.com).
