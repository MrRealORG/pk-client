# PK Launcher ↔ PK Client bridge

> **OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.**
> This applies to every person and agent working on PK Launcher or PK Client
> (github.com/MrRealORG/pk-client, the `theseus::pk_bridge` module, the `pk-bridge`
> Tauri plugin, `apps/pk-launcher-ui/src/features/pk-client.js`, and this document).

This file is identical in both repos (`PK-Launcher/docs/BRIDGE.md` and `pk-client/docs/BRIDGE.md`).
Change both together.

**Protocol version: 2** (minimum accepted: 1). Protocol 2 adds the PK account identity in game
(`pk.profile`), PK player lookup by Minecraft UUID (`pk.players`) and client settings sync
(`client.settings`). Protocol 1 clients keep working: they never send the new types and ignore the new
pushes. **Cosmetics sync** (features `cosmetics`, `cosmetics.set`, `emotes`) only adds message types
and optional fields, so it needs no version bump (§8).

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
| **No PK session token ever crosses the bridge** (protocol 2) | `pk.profile` is rebuilt from known fields only (`sanitize_pk_profile`); `pk.players` keeps public fields only (`sanitize_player`) |
| `pk.players.lookup`: ≤ 100 UUIDs, answers cached per UUID (PK players 90 s, non-players 5 min) | A busy server's tab list can't hammer the PK backend; changed skins/cosmetics still show within ~1.5 min |
| Cosmetics: only the 10 built-in ids, each in its own slot; colours `#rrggbb` only (`clean_cosmetics`) | Junk from the game or the backend never reaches another game; no capes |
| `emote.played` pushes are rebuilt from known fields (`emote_push`); emote ids `[a-z0-9_]{1,40}` | Nothing else rides along |
| `client.settings` objects ≤ 64 KiB | Memory safety |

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
| `game.status` | `server`, `fps`, `screen`, `ping` (ms to the server; all optional) | none (shown on the launcher's PK Client page and in the party) |
| `party.get` | — | `party.state` (the launcher also pushes it on every change) |
| `voice.control` | `action`: `mute`, `unmute`, `toggle_mute`, `deafen`, `undeafen`, `toggle_deafen`, `ptt_down`, `ptt_up`, `mode_ptt`, `mode_open` | none (voice runs in the launcher window); bad action → `error {code:"bad_action"}` |
| `party.chat` | `body` (1–500 chars, trimmed) | none (the launcher sends it to the party; it comes back in `party.state.chat`); bad body → `error {code:"bad_chat"}` |
| `pk.profile.get` | — | `pk.profile` (protocol 2) |
| `pk.players.lookup` | `id`, `uuids: [..]` (1–100 Minecraft UUIDs, dashed or not; deduped, invalid ones dropped) | `pk.players`, or `error {code:"too_many" \| "bad_uuid" \| "lookup_failed"}` (protocol 2) |
| `client.settings.get` | — | `client.settings` (when the launcher has published them) (protocol 2) |
| `client.settings.set` | `settings` (object, ≤ 64 KiB, same shape as below) | none; the launcher window saves them and every other running game gets `client.settings`; not an object → `error {code:"bad_settings"}` (protocol 2) |
| `cosmetics.set` | `equipped: {slot: id \| null}` (whole set; `builtin:` prefix ok), `color` (`#rrggbb` \| null, default colour), `colors` (`{slot: "#rrggbb"}`, optional) | none; the launcher window saves it to the PK backend with the PK session (`PUT /v1/me/cosmetics`). Any unknown slot/id, an id in the wrong slot or a bad colour → `error {code:"bad_cosmetic"}` (feature `cosmetics.set`) |
| `cosmetics.equip` | `slot`, `itemId` (`"builtin:<id>"` or null = take off) | none; same as `cosmetics.set` for one slot (the rest of the set is kept); bad slot/id → `error {code:"bad_cosmetic"}` (feature `cosmetics`) |
| `emote.play` | `emote` (`[a-z0-9_]{1,40}`, `builtin:` prefix ok), `server` (optional, ignored: the launcher uses `game.status`) | none; the launcher relays it to PK players on the same Minecraft server (PK gateway); bad id → `error {code:"bad_emote"}` (feature `emotes`) |
| `ping` | `id` | `pong` |

## 5. Launcher → client

| type | body |
|---|---|
| `hello.ok` | `protocol`, `minProtocol`, `launcher: "pk-launcher"`, `launcherVersion`, `instanceId`, `features: [..]` |
| `theme` / `theme.changed` | `tokens: {accent, background, panel, text, muted}` as `#RRGGBB`, `reduceMotion` |
| `news.list` | `items: [{title, date}]` (≤ 10) |
| `quickjoin.list` | `servers: [{name, address}]` (≤ 8) |
| `coins` / `coins.changed` | `balance` (whole number ≥ 0) |
| `profile` | `name`, `uuid` (undashed), `accountType`, `online`, `skinUrl`, `slim`, `capeUrl`, `capes: [{id, name, url, active}]` — **no tokens** |
| `skin` / `skin.changed` | `png` (base64), `slim`, `name` |
| `skin.apply.result` | `id`, `ok`, `message`, `code` (on failure) |
| `account.list` | `accounts: [{uuid, name, type, active}]` (≤ 20) |
| `account.switch.result` | `id`, `ok`, `relaunchRequired`, `name`, `message`, `code` (on failure) |
| `party.state` | `inParty`, `size`, `max`, `members: [{name, host, me, speaking, mic: "on"\|"muted"\|"off", deafened, screen}]`, `you: {inVoice, muted, deafened, mode}`, `chat: [{name, body, ts}]` (last 5), `overlay: {..}` |
| `pk.profile` / `pk.profile.changed` | see §5.1 (protocol 2) |
| `pk.players` | `id`, `players: [{uuid, pkUsername, role, level, skinUrl, slim, cosmetics, cosmeticColor, cosmeticColors}]`, only the asked UUIDs that are PK players (protocol 2; cosmetics fields with feature `cosmetics`, see §5.3) |
| `emote.played` | `uuid` (dashed), `mcUuid` (same, undashed), `emote`, `ts` (ms): a PK player on the same Minecraft server played an emote; draw it on that player if they are in view, ignore unknown emote ids (feature `emotes`; PK Client v4 `EmoteSync`). Never sent back to the player who played it |
| `client.settings` | `settings` (see §5.2); sent on `client.settings.get`, on every change in the launcher, and to the other games when one game changes them (protocol 2) |
| `pong` | `id` |
| `error` | `id`, `for`, `code`, `message` |

### 5.1 `pk.profile` (protocol 2)

Who the player is on PK. The launcher window publishes it (PK account, PK skin, Minecraft account or
party changed) and the bridge pushes `pk.profile.changed` to every game. Signed out:
`{ "type": "pk.profile", "signedIn": false }`.

```json
{
  "type": "pk.profile", "signedIn": true,
  "pkUsername": "MRReal_01121", "role": "owner", "level": 7, "seasonLevel": 3,
  "badges": ["founder"], "skinUrl": "https://pk-api.pklauncher.workers.dev/v1/u/MRReal_01121/skin",
  "skinPng": "<base64 PNG, 64x64 or 64x32, or null>", "slim": false,
  "mcUuid": "069a79f444e94726a5befca90e38aaf5",
  "party": [{ "pkUsername": "XoRX05", "mcUuid": "069a…", "mcName": "XoRX", "role": "member", "leader": true }]
}
```

Limits: `pkUsername` ≤ 32 chars, `role` ≤ 16, `level`/`seasonLevel` whole numbers ≤ 1,000,000 (or
null), ≤ 16 badges of ≤ 32 chars (the launcher strips a `badge:` prefix), `skinUrl` ≤ 512, `skinPng`
must pass the same PNG checks as `skin.apply` (else null), ≤ 8 party members, UUIDs undashed lowercase.
Any other field the window sends (`apiBase`, a session, a token) is dropped by the launcher.

### 5.2 `client.settings` (protocol 2)

The PK Client page in the launcher (modules, presets, keybinds, HUD editor) and the in-game PK Menu
share one settings object. Either side may change it; the other side applies it without echoing it back.

```json
{
  "version": 1,
  "preset": "pvp",
  "modules": { "fps_counter": { "enabled": true, "settings": { "showLow": true } } },
  "keybinds": { "pk_menu": "RIGHT_SHIFT", "smooth_zoom": "C", "toggle_sprint": "LEFT_CONTROL",
                "fullbright": "", "nick_hider": "", "quick_play": "P", "hud_editor": "H" },
  "hud": { "fps_counter": { "x": 0.02, "y": 0.03, "scale": 1.0, "enabled": true } }
}
```

- `preset`: `pvp` \| `max_fps` \| `cinematic` \| `streamer` \| null.
- `modules`: module id → `{enabled, settings}`. Unknown module ids are ignored by the launcher.
- `keybinds`: action → GLFW-style key name (`A`–`Z`, `0`–`9`, `F1`–`F25`, `LEFT_SHIFT`, `RIGHT_SHIFT`,
  `LEFT_CONTROL`, `RIGHT_CONTROL`, `LEFT_ALT`, `RIGHT_ALT`, `SPACE`, `TAB`, `ENTER`, `CAPS_LOCK`, `UP`,
  `DOWN`, `LEFT`, `RIGHT`), `""` = no key. One key belongs to one action. Unknown actions are ignored.
- `hud`: widget id → `{x, y}` (fractions of the screen, 0..1), `scale`, `enabled`.
- The launcher sends the object on `client.settings.get`, after every change (debounced 250 ms, only
  when it changed) and right after a game connects.

### 5.3 Cosmetics on `pk.players` (feature `cosmetics`)

```json
{ "uuid": "069a79f444e94726a5befca90e38aaf5", "pkUsername": "XoRX05", "role": "member", "level": 3,
  "skinUrl": "…", "slim": null,
  "cosmetics": { "head": "top_hat", "back": "voxel_wings" },
  "cosmeticColor": "#7c83f7",
  "cosmeticColors": { "back": "#ff0000" } }
```

- `cosmetics`: slot → id. Slots `head`, `above`, `neck`, `back`, `aura`, `pet`; ids `top_hat`,
  `frost_crown`, `cat_ears`, `headphones` (head), `halo` (above), `scarf` (neck), `backpack`,
  `voxel_wings` (back), `orbit` (aura), `cube_buddy` (pet). Always an object (empty = nothing worn).
- `cosmeticColor`: the player's default colour (`#rrggbb`) or null (PK indigo `#7c83f7`).
- `cosmeticColors`: per-slot colours, only for slots that have one; they win over `cosmeticColor`.
- Visual only, drawn by PK Client for PK Client players; no capes, no hitbox or gameplay change.

**Your own set**: PK Client v3 sends it inside `client.settings` (module `cosmetics`,
`settings.equipped{slot:id}`, `settings.color`; module off = nothing worn) and, when the launcher
announces the features, `cosmetics.equip` / `cosmetics.set`. The launcher window keeps the latest set
and saves it to the PK backend (debounced ~1 s, only when it changed). Other players see it the next
time their launcher asks about you (≤ 90 s launcher cache + ≤ 20 s backend cache).

`features` in `hello.ok`: `profile`, `skin.get`, `skin.apply`, `account.list`, `account.switch`,
`theme`, `news`, `quickjoin`, `coins`, `game.status`, `party`, `voice.control`, `party.chat`, and in
protocol 2 `pk.profile`, `pk.players`, `client.settings`, and with cosmetics sync `cosmetics`,
`cosmetics.set`, `emotes`. PK Client hides menu items whose feature is
missing (older launcher).

Error codes (`code` → the `message` the launcher sends, shown in game as-is):

| code | when | message |
|---|---|---|
| `bad_token` | wrong/missing token or no `hello` in 5 s | PK Launcher didn't recognise this game. |
| `old_client` | `hello.protocol` below `MIN_PROTOCOL_VERSION` | Update PK Client to connect to this PK Launcher. |
| `too_big` | skin PNG over 256 KiB | That skin file is too big. |
| `bad_base64`, `not_png`, `missing_png` | `skin.apply` without a valid PNG | That file isn't a PNG skin. |
| `bad_size` | skin not 64×64 / 64×32 | Skins must be 64×64 or 64×32 pixels. |
| `bad_uuid` | `account.switch` / `pk.players.lookup` without a valid UUID | That account wasn't found. |
| `no_account` | `profile.get` with no Microsoft account | Sign in to PK Launcher with a Microsoft account first. |
| `not_microsoft` | skin change on a non-Microsoft account | Skins can only be changed on a Microsoft account. |
| `unknown_account` | `account.switch` to an account the launcher hasn't saved | That account isn't saved in PK Launcher. |
| `skin_failed` | Minecraft Services refused / unreachable | Couldn't change the skin right now. Try again in a minute. |
| `switch_failed` | account switch failed | Couldn't switch account. Try again from PK Launcher. |
| `bad_action` | unknown `voice.control` action | That voice control isn't supported. |
| `bad_chat` | `party.chat` body empty or over 500 chars | Party messages must be 1–500 characters. |
| `bad_settings` (2) | `client.settings.set` without an object ≤ 64 KiB | Those PK Client settings couldn't be saved. |
| `too_many` (2) | `pk.players.lookup` with over 100 UUIDs | Ask about at most 100 players at a time. |
| `lookup_failed` (2) | PK backend unreachable / error for `pk.players.lookup` | Couldn't reach PK servers to look up players. Try again soon. |
| `bad_cosmetic` | `cosmetics.set` / `cosmetics.equip` with an unknown slot/id, an id in the wrong slot or a bad colour | That cosmetic isn't available. |
| `bad_emote` | `emote.play` without a valid emote id | That emote isn't available. |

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

**PK identity in game (protocol 2)**
1. The launcher window holds the PK session. When the PK account, the PK skin, the Minecraft account
   or the party changes it publishes `pk.profile` (`pk_bridge_publish {kind:"pk.profile"}`); the
   launcher cleans it and pushes `pk.profile.changed` to every game. A game that connects later asks
   with `pk.profile.get`.
2. Once per PK account + Microsoft account pair the window calls the Tauri command
   `pk_link_minecraft {apiBase, session}`: Rust sends the Minecraft token straight to the allow-listed
   PK backend (`POST /v1/me/minecraft`), which proves Java ownership and stores only UUID, name and skin
   URL. The token never reaches the window or the game. 200 = linked, 409 = linked to another PK account
   (not retried), 401/403 = retried next start.
3. PK Client shows your PK name, role badge and PK skin.

**Other PK players in game (protocol 2)**
1. PK Client collects Minecraft UUIDs (tab list, nearby players) and sends `pk.players.lookup {id, uuids}`
   (≤ 100 per request).
2. The launcher answers from its 5-minute per-UUID cache and asks the PK backend for the rest
   (`POST <apiBase>/v1/players/lookup {uuids}` → `{players: [{uuid, pkUsername, role, level, skinUrl, slim}]}`),
   keeping public fields only. Non-PK players are left out of `pk.players` (and cached as misses).
3. Backend down → `error {code:"lookup_failed"}`; PK Client keeps vanilla names and tries again later.

**Settings sync (protocol 2)**
1. On connect PK Client asks `client.settings.get`; the launcher also sends `client.settings` right
   after a game connects and after every change on its PK Client page (modules, presets, keybinds, HUD).
2. A change in the in-game PK Menu goes out as `client.settings.set`; the launcher window applies it
   (no echo), saves it, and the bridge forwards `client.settings` to the other running games.

**Cosmetics of other PK players**
1. Same as "Other PK players in game": `pk.players.lookup` → `pk.players`, whose entries now carry
   `cosmetics`, `cosmeticColor`, `cosmeticColors` (§5.3) from the PK backend's players lookup.
2. PK Client draws them only when "Show other players' cosmetics" is on, checks every id against its
   own catalogue (`Cosmetics.sanitize`) and asks again for players it saw more than ~90 s ago.

**Emotes (live, never stored)**
1. The launcher window joins a PK gateway room for the Minecraft server the game is on
   (`game.status` with `screen:"world"` and a multiplayer `server`; menu / Singleplayer = no room).
   Room = first 32 hex chars of `SHA-256("pk-mc-room:v1:" + host:port)` (host lower-case, default
   port 25565), so the PK backend never sees the address. The gateway checks that the Minecraft UUID is
   linked to the PK account.
2. Game: `emote.play {emote}` → launcher → gateway → every other PK player in the room (max 256;
   3 burst, 1 per 2 s per player) → their launcher → their game: `emote.played {uuid, mcUuid, emote, ts}`.
   PK Client v4 ids: `wave`, `dance`, `clap`, `point`, `facepalm`, `sit`, `shrug`, `salute`.
3. Different addresses for one network (`hypixel.net` vs `mc.hypixel.net`) are different rooms.

**Launcher-window helpers (Tauri commands, not bridge messages)**
`pk_account_skin` returns the selected Microsoft account's skin PNG (`{png, slim, name, uuid}`),
fetched by Rust so the window never needs a CORS-enabled skin host. `pk_link_minecraft` is above.

**Status**
The launcher shows **"PK Client connected"** on the instance page while a game is connected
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
| Launcher (UI) | `apps/pk-launcher-ui/src/features/pk-client.js` (bridge events), `pk-cosmetics-sync.js` (your cosmetics → PK backend), `src/party/party.js` (emote rooms on the PK gateway), `pk-profile-bridge.js` (`pk.profile` publisher + Minecraft link), `client-modules.js` (modules, keybinds, `client.settings` sync), `pkc-page.js` + `pkc-icons.js` + `src/pk-client-v5.css` (PK Client page), `src/pk-client.css`, strip `#instPkClient` in `index.html` |
| PK Client | `src/main/java/gg/pk/client/bridge/{PkBridge,BridgeMessages}.java`, Skins / Accounts pages in `screen/PkMenuScreen.java` |
| PK backend | `POST /v1/players/lookup` (public PK player data by Minecraft UUID, incl. cosmetics), `PUT/GET /v1/me/cosmetics`, gateway `mc_room` / `emote`, `POST /v1/me/minecraft` (link, session auth) in pk-backend (docs/API.md "Cosmetics & emotes") |
| Tests | launcher: Rust unit tests in `protocol.rs`/`jar.rs` (incl. `protocol_two_messages_parse`, `pk_profile_is_sanitized`, `players_answer_keeps_only_public_fields`, `players_answer_keeps_valid_cosmetics_only`, `cosmetics_messages_parse`), `apps/pk-launcher-ui/tests/v210-pk-client-bridge.test.js`, `tests/v5-pk-client-page.test.js`, `tests/v6-cosmetics-sync.test.js`; client: `src/test/java/gg/pk/client/BridgeProtocolTest.java` |

## 10. PK Client v4 messages (2026-12-06, optional features)

Each is sent by the game only when the launcher's `hello.ok` lists the feature. Older launchers simply never get them, and the game ignores unknown message types.

| Feature | Game → launcher | Launcher → game | Launcher work needed |
|---|---|---|---|
| `content.install` | `{type:"content.install", id, projectId, kind:"mod"\|"resourcepack"\|"shader", mcVersion, loader?:"fabric"}` | `{type:"content.install.result", id, ok, message, restartRequired}` | Download the Modrinth project's best version for this instance into its folder (same checks as the launcher's own installer) and answer. Without it the game installs directly. |
| `emotes` | `{type:"emote.play", emote, server?}` | `{type:"emote.played", uuid, emote}` | **Done** in PK-Launcher `feat/cosmetics-sync` + pk-backend gateway `mc_room`/`emote` (see §4, §5, §6 "Emotes"); never echoed to the sender. Emote ids: wave, dance, clap, point, facepalm, sit, shrug, salute (the game drops unknown ids). |
| `studio.clip` | `{type:"studio.clip", id, seconds (10..120), server?}` | `{type:"studio.clip.result", id, ok, message, file?}` | Save the last N seconds of the Studio replay buffer; answer ok=false with a plain message when the buffer is off. |

## 11. PK Client r3 messages (2026-12-20, optional)

Sent by the game only when the launcher's `hello.ok` lists the feature; older launchers never get it, and the game shows a plain "needs a newer PK Launcher" toast instead.

| Feature | Game → launcher | Launcher → game | Launcher work needed |
|---|---|---|---|
| `screenshot.share` | `{type:"screenshot.share", id, path, name, bytes, width?, height?, mcVersion?, server?}` | `{type:"screenshot.share.result", id, ok, message, url?}` | Copy the PNG at `path` (absolute, on this computer, inside the instance's `screenshots/` folder; refuse anything else, non-PNG files and files over 40 MB) into the launcher gallery / Studio and answer. `url` is optional and only kept by the game when it is `https://`. `server` is left out in Streamer Mode. No pixels travel over the socket. **Not built in PK-Launcher yet.** |

Client side: `src/main/java/gg/pk/client/share/{ShareRequest,ScreenshotShare}.java`, test `ClientR3Test.screenshotShareMessage`.
