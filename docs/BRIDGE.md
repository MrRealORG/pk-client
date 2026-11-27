# PK Launcher ↔ PK Client bridge

> **OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.**
> This applies to every person and agent working on PK Launcher or PK Client
> (github.com/MrRealORG/pk-client, the `theseus::pk_bridge` module, the `pk-bridge`
> Tauri plugin, `apps/pk-launcher-ui/src/features/pk-client.js`, and this document).

This file is intended to stay identical in both repos (`PK-Launcher/docs/BRIDGE.md` and `pk-client/docs/BRIDGE.md`).
This branch updates the PK Client copy; mirror the additions in PK-Launcher before shipping the matching launcher change.

**Protocol version: 1** (minimum accepted: 1).

## 1. How the game finds the launcher

For every Java launch PK Launcher:

1. starts (once) a WebSocket server bound to **`127.0.0.1` only**, on a port the OS picks;
2. creates a **per-launch token**: 32 random bytes from the OS, hex encoded. A new launch of the
   same instance replaces the old token, so a token only ever belongs to the newest launch;
3. adds to the game's command line and environment:

```
-Dpk.bridge.port=<port> -Dpk.bridge.token=<token>
PK_BRIDGE_PORT=<port>   PK_BRIDGE_TOKEN=<token>
```

Games without PK Client ignore these. PK Client reads the JVM properties first, then the env vars.
The launcher never writes the token to disk and never logs it (its `Debug` output is redacted).

PK Client connects to `ws://127.0.0.1:<port>/pk-client?token=<token>` and also sends the token in
the `X-PK-Token` header and in its first message.

## 2. Security rules (launcher side, enforced in `server.rs` / `protocol.rs`)

| Rule | Why |
|---|---|
| Listen on `127.0.0.1` only, never `0.0.0.0` | Nothing on the network can reach it |
| Path must be `/pk-client` | Anything else is refused (403) |
| Any `Origin` header → refused | Browsers always send one; PK Client (java.net.http) never does. Stops web pages and DNS rebinding |
| `Host` (when sent) must be `127.0.0.1:<port>`, `localhost:<port>` or `[::1]:<port>` | Same |
| Token must belong to a live launch ticket (constant-time compare) | Only the game this launch started gets in |
| First message must be `hello` with the same token and `client: "pk-client"`, within 5 s | Otherwise `error {code:"bad_token"}` and close |
| Messages over 1 MiB are refused | Memory safety |
| **No Microsoft / Minecraft access or refresh tokens ever cross the bridge** | Skin changes happen in the launcher through the official Minecraft Services API |

## 3. Message format

Every message is a JSON text frame with a string `type`. Requests that expect a specific answer
may carry an `id` (string, ≤ 64 chars); the answer echoes it. **Unknown types are ignored on both
sides**, so either side can be newer. Errors use:

```json
{ "type": "error", "id": "r1", "for": "skin.apply", "code": "bad_size", "message": "Skins must be 64×64 or 64×32 pixels." }
```

`message` is plain words for the player; `code` is for code.

## 4. Client → launcher

| type | body | answer |
|---|---|---|
| `hello` | `token`, `client: "pk-client"`, `version`, `minecraft`, `protocol` (missing = 1) | `hello.ok` |
| `theme.get` | — | `theme` (if the launcher window published one) |
| `news.list` | — | `news.list` |
| `quickjoin.list` | — | `quickjoin.list` |
| `coins.get` | — | `coins` |
| `profile.get` | — | `profile`, or `error {code:"no_account"}` |
| `skin.get` | — | `skin` (current skin PNG, when the account has one) |
| `skin.apply` | `id`, `png` (base64 or `data:image/png;base64,…`, 64×64 or 64×32, ≤ 256 KiB), `slim` | `skin.apply.result`; on success every game also gets `skin.changed` |
| `account.list` | — | `account.list` |
| `account.switch` | `id`, `uuid` (a saved launcher account) | `account.switch.result` |
| `game.status` | `server`, `fps`, `screen`, `ping` (all optional; ping is the real tab-list latency) | none (shown in the launcher) |
| `party.get` | — | latest `party.state` snapshot, when `party` is offered |
| `voice.control` | `action`: `mute`, `unmute`, `toggle_mute`, `deafen`, `undeafen`, `toggle_deafen`, `ptt_down`, `ptt_up`, `mode_ptt`, or `mode_open` | launcher updates and pushes `party.state`; voice audio stays in launcher |
| `party.chat` | `body` (1–500 characters after trimming) | launcher pushes a fresh `party.state` with the chat line |
| `ping` | `id` | `pong` |

## 5. Launcher → client

| type | body |
|---|---|
| `hello.ok` | `protocol`, `minProtocol`, `launcher: "pk-launcher"`, `launcherVersion`, `instanceId`, `features: [..]` |
| `theme` / `theme.changed` | `tokens: {accent, background, panel, text, muted}` as `#RRGGBB`, `reduceMotion` |
| `news.list` | `items: [{title, date}]` (≤ 10) |
| `quickjoin.list` | `servers: [{name, address}]` (≤ 8) |
| `coins` / `coins.changed` | `balance` (whole number ≥ 0) |
| `party.state` | Full latest snapshot: `inParty`, `size`, `max`, `members: [{name, host, me, speaking, mic, deafened, screen}]`, `you: {inVoice, muted, deafened, mode}`, `chat: [{name, body, ts}]`, and `overlay: {fps, ping, party, chat, corner}`. Member `mic` is `on`, `muted`, or `off`; `you.mode` is `open` or `ptt`. Chat `ts` is Unix milliseconds. |
| `profile` | `name`, `uuid` (undashed), `accountType`, `online`, `skinUrl`, `slim`, `capeUrl`, `capes: [{id, name, url, active}]` — **no tokens** |
| `skin` / `skin.changed` | `png` (base64), `slim`, `name` |
| `skin.apply.result` | `id`, `ok`, `message`, `code` (on failure) |
| `account.list` | `accounts: [{uuid, name, type, active}]` (≤ 20) |
| `account.switch.result` | `id`, `ok`, `relaunchRequired`, `name`, `message`, `code` (on failure) |
| `pong` | `id` |
| `error` | `id`, `for`, `code`, `message` |

`features` in `hello.ok` (protocol 1): `profile`, `skin.get`, `skin.apply`, `account.list`,
`account.switch`, `theme`, `news`, `quickjoin`, `coins`, `game.status`, `party`, `voice.control`,
`party.chat`. PK Client checks features before sending launcher-only requests; a launcher that omits a
feature leaves the corresponding controls unavailable.

Error codes: `bad_token`, `old_client`, `too_big`, `bad_base64`, `not_png`, `missing_png`,
`bad_size`, `bad_uuid`, `no_account`, `not_microsoft`, `unknown_account`, `skin_failed`,
`switch_failed`.

## 6. Flows

**Skin change from the in-game PK Menu**
1. Player picks a PNG in PK Menu → Skins and presses Apply.
2. PK Client sends `skin.apply {id, png, slim}`.
3. The launcher saves it with its own skin code (`minecraft_skins::add_and_equip_custom_skin`,
   keeping the equipped cape), flushes it to the **official Minecraft Services API** right away,
   answers `skin.apply.result {ok:true}` and pushes `skin.changed` to every connected game.
4. PK Client reloads the skin in the PK title screen / PK Menu at once. Other players (and the
   in-world model of your own player) show it after rejoining, which the result message says.
5. The launcher window shows a "Skin changed" toast and refreshes its accounts.

**Account switch**
1. PK Menu → Accounts lists `account.list`.
2. `account.switch {uuid}` → the launcher makes that saved account active and answers
   `account.switch.result {ok:true, relaunchRequired:true}`.
3. The running game keeps its current session (no token is handed over). The launcher window asks
   "Restart the game now to play as X?" and relaunches with the new account if the player agrees.
4. Only accounts already saved in PK Launcher can be picked; PK Launcher's account rules apply.

**Party overlay, voice controls and chat**
1. After `hello.ok` advertises `party`, PK Client requests `party.get`; the launcher returns a complete
   `party.state` snapshot and pushes a new snapshot whenever members, voice state or chat change.
2. PK Client caches the immutable snapshot on the game thread and renders the party HUD / panel from
   that cache. It never opens a voice socket and never sends chat to the Minecraft server.
3. M/N and the party panel buttons send `voice.control`; V sends `ptt_down`/`ptt_up` only while the
   launcher says the player's mode is `ptt`. Losing focus or opening a screen always releases PTT.
4. Y opens the dedicated party-only chat field. `party.chat` is relayed by the launcher, then the
   updated `party.state` appears in the HUD and panel.

**Status**
PK Client sends `game.status` on world join/leave and every 10 seconds while connected; `ping` is the real tab-list latency when available. The launcher shows **"PK Client connected"** on the instance page while a game is connected
(events `pk-bridge` → `{kind:"status", clients:[…]}`), and "PK Client ready / off / coming soon"
otherwise. No green dots.

**Launcher closed / PK Client missing**
- Launcher closed: PK Client reconnects with backoff (2 s doubling to 30 s) and keeps working;
  launcher-only items say "Open PK Launcher to use this."
- PK Client missing: the JVM args are ignored; the game runs normally.

## 7. PK Client as an optional default mod

- Applies to **Fabric 1.21–1.21.11 and 1.20–1.20.6** instances (README §2).
- Before a launch the launcher adds `mods/pk-client-mc<version>.jar` when it is wanted (default
  on), missing, and there is something to install:
  1. the latest GitHub release of MrRealORG/pk-client, asset `pk-client-<ver>-mc<mc>.jar`
     (exact Minecraft match only), or
  2. a locally built jar the player added with **Add jar** (saved per Minecraft version).
- No release yet → the instance page says **"PK Client: coming soon"** and nothing is downloaded.
- The player can turn it off per instance (renames to `.jar.disabled`; the jar is never deleted).
  `localStorage.pk_client_auto = "0"` turns auto-add off everywhere.
- If any `pk-client*.jar` is already in `mods/`, the launcher never adds a second copy.

## 8. Versioning

- `PROTOCOL_VERSION` (launcher `protocol.rs`, client `BridgeMessages.PROTOCOL_VERSION`) goes up
  when a message changes meaning. Adding a new message type or optional field does **not** need a
  bump: unknown types and fields are ignored.
- The launcher refuses clients below `MIN_PROTOCOL_VERSION` with `error {code:"old_client"}`.
- The client treats a launcher whose `hello.ok.protocol` is lower than its own as "older
  launcher" and only uses features listed in `features`.

## 9. Where the code lives

| Side | Files |
|---|---|
| Launcher (Rust) | `packages/app-lib/src/api/pk_bridge/{mod,protocol,server,jar}.rs`, launch hook in `packages/app-lib/src/api/instance/run.rs`, Tauri plugin `apps/app/src/api/pk_bridge.rs` |
| Launcher (UI) | `apps/pk-launcher-ui/src/features/pk-client.js`, `src/pk-client.css`, strip `#instPkClient` in `index.html` |
| PK Client | `src/main/java/gg/pk/client/bridge/{PkBridge,BridgeMessages}.java`, `screen/PartyScreen.java`, `hud/PartyOverlay.java`, Skins / Accounts / Friends pages in `screen/PkMenuScreen.java` |
| Tests | launcher: Rust unit tests in `protocol.rs`/`jar.rs`, `apps/pk-launcher-ui/tests/v210-pk-client-bridge.test.js`; client: `src/test/java/gg/pk/client/BridgeProtocolTest.java` and party protocol fixtures |
