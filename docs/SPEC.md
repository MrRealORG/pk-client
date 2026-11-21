# PK Client

> The all-in-one in-game client from **Team RealHackers**, made for **PK Launcher**.
> One install gives you the same PK experience inside Minecraft: a PK title screen, PK loading screen, one PK Menu for mods, shaders, packs, skins, accounts, settings and PvP tools, all without leaving the game.

![status](https://img.shields.io/badge/status-spec%20v3-orange) ![loader](https://img.shields.io/badge/loader-Fabric-blue) ![mc](https://img.shields.io/badge/Minecraft-1.21.x%20first%20%7C%201.20.x%20next-green)

**Spec version:** 2.0 (2026-11-22). Supersedes spec 1.0.
**Audience:** the engineer/agent building PK Client. Everything here is a requirement unless it says *(later)* or *(optional)*.

---

## Table of Contents
1. [Goal in one paragraph](#1-goal-in-one-paragraph)
2. [Supported versions](#2-supported-versions)
3. [Design rules (must match PK Launcher)](#3-design-rules-must-match-pk-launcher)
4. [Loading screen: Mojang + PK Launcher](#4-loading-screen-mojang--pk-launcher)
5. [PK title screen (in-game home page)](#5-pk-title-screen-in-game-home-page)
6. [PK Menu: one screen for everything](#6-pk-menu-one-screen-for-everything)
7. [Mods, shaders and packs in game (all-in-one)](#7-mods-shaders-and-packs-in-game-all-in-one)
8. [Live mod switching and Hotwire](#8-live-mod-switching-and-hotwire)
9. [Skin changer](#9-skin-changer)
10. [Account changer](#10-account-changer)
11. [Visuals: motion blur and more](#11-visuals-motion-blur-and-more)
12. [Performance](#12-performance)
13. [PvP, HUD and quality of life](#13-pvp-hud-and-quality-of-life)
14. [Social, badges and cosmetics](#14-social-badges-and-cosmetics)
15. [PK Launcher bridge](#15-pk-launcher-bridge)
16. [Fair play and account rules](#16-fair-play-and-account-rules)
17. [Architecture and multi-version build](#17-architecture-and-multi-version-build)
18. [Roadmap and acceptance criteria](#18-roadmap-and-acceptance-criteria)
19. [Credits and licences](#19-credits-and-licences)

---

## 1. Goal in one paragraph
A player opens PK Launcher, presses Play, and the game itself feels like PK: a PK-branded loading screen (alongside Mojang's), a PK title screen that looks like the launcher's Home page, and one key (**Right Shift**) that opens the **PK Menu**. The PK Menu has the same pages as the launcher: install mods, shaders and resource packs with one click, change skin, switch account, turn on motion blur, set up the HUD, tune FPS. Non-developers must understand every screen without help. No restarts where it can be avoided, no tool jargon, no fake numbers.

---

## 2. Supported versions
Loader: **Fabric** for every version.

| Priority | Minecraft versions | Notes |
|---|---|---|
| **P1 (first release)** | **1.21, 1.21.1, 1.21.2, 1.21.3, 1.21.4, 1.21.5, 1.21.6, 1.21.7, 1.21.8, 1.21.9, 1.21.10, 1.21.11** | All 1.21.x patch versions. Ship 1.21.1, 1.21.4 and 1.21.11 builds first, then fill the rest. |
| **P2** | **1.20, 1.20.1, 1.20.2, 1.20.3, 1.20.4, 1.20.5, 1.20.6** | All 1.20.x patch versions. 1.20.1 and 1.20.4 first. |
| P3 *(later)* | 26.x (26.1, 26.2, 26.3, and newer) | After P1 and P2 are stable. |
| P4 *(later)* | 1.8.9 (Ornithe / Legacy Fabric) | PvP audience. Separate code path. |

Rules:
- **"1.21+" and "1.20+" mean every patch version above**, not only the latest. One source tree, many builds (see [§17](#17-architecture-and-multi-version-build)).
- Every feature in this README must work on every P1 version before v1.0, and on every P2 version before v1.1. A feature that can't work on a version shows "Not available on this version" in the menu; it is never silently missing.
- Java 21 for 1.20.5+ and 1.21.x; Java 17 for 1.20–1.20.4. PK Launcher picks the runtime.

---

## 3. Design rules (must match PK Launcher)
The in-game UI must look like the same product as PK Launcher.

- **Colours:** solid colours only. **No gradients, no glow blobs, no purple-blue "AI" backgrounds.**
  - PK red `#F2333F` (accent, primary buttons)
  - Graphite background `#1B1D21`, panels a step lighter, borders a soft 1px line
  - White text, muted grey secondary text
  - Read the active **PK Launcher theme** over the bridge and use its tokens (accent, background, panel, text) when available; fall back to the values above.
- **No green status dots** anywhere.
- **Compact and premium:** not oversized. Clean, calm, mature desktop-app feel (think Discord/Modrinth App), not flashy.
- **Logo:** the flat lightning-"P" mark: solid PK red tile, white bolt. No gradient version.
- **Icons:** the same 16×16 pixel-style icon set the launcher uses for its rail.
- **Motion:** smooth 150–250 ms ease-out transitions, 60+ FPS UI. Respect a **Reduce motion** setting (synced from the launcher).
- **Sound:** subtle, quiet UI clicks like the launcher (optional, off when Minecraft's master volume is 0).
- **Text:** plain words for players. Never show mod ids, tool names, JSON, stack traces or API codes in normal screens. Details live behind an "Advanced" toggle.
- **Scale:** must look right at GUI scale 2, 3, 4 and Auto, at 1280×720 up to 4K. No clipped text, no overlapping elements.

---

## 4. Loading screen: Mojang + PK Launcher
The game's loading screen shows **both** brands.

- Keep the **Mojang Studios** logo (do not remove or hide it; it's Mojang's screen and their branding must stay).
- Add **PK Launcher** co-branding on the same screen: the PK logo and "PK Launcher" wordmark below or beside the Mojang logo, sized smaller than Mojang's. Example layout:

  ```
  ┌──────────────────────────────────────────┐
  │                                          │
  │            MOJANG STUDIOS                │
  │                                          │
  │        [P]  PK LAUNCHER · PK Client      │
  │                                          │
  │   ████████████████░░░░░░░░  64%          │
  │   Loading Sodium…                        │
  └──────────────────────────────────────────┘
  ```

- Background: PK graphite `#1B1D21` (or the theme background) instead of Mojang red, with a toggle "Classic Mojang loading screen" in settings.
- Progress bar in PK red, showing the **real** progress Minecraft reports, plus the current step in plain words ("Loading mods", "Loading textures", "Almost ready"). No invented percentages.
- Must work with the early-loading screen as well (pre-launch window), so the PK look starts from the first frame where technically possible.
- Hook: mixin into `SplashOverlay` (Yarn) / `LoadingOverlay` (Mojang mappings). Keep it compatible with mods that also touch the splash, e.g. fall back to classic if another mod replaces it.

---

## 5. PK title screen (in-game home page)
Replaces the vanilla title screen with a PK Home that looks like the launcher's Home page.

**Layout**
- **Left:** big **Play** card for Singleplayer, plus Multiplayer, Realms (if available), and a PK Menu button.
- **Hero:** the player's own skin rendered (3D, slowly idling) on a solid PK-red stage with a "Playing as `<name>`" plate, just like the launcher hero.
- **Quick Join:** the same servers as the launcher's Quick Join (real server icons, live player counts from a real server list ping), one click to join.
- **News card:** latest PK news (same feed as the launcher).
- **Bottom bar:** Options, Mods (opens PK Menu → Mods), Skins, Accounts, Quit. Version text "Minecraft 1.21.4 · Fabric · PK Client x.y".
- Optional background: the version's official artwork, or a slow panorama, chosen in settings.

**Rules**
- Every vanilla function is still reachable (Options, Language, Accessibility, Quit, Realms where present).
- A "Classic title screen" toggle exists.
- Works with Mod Menu's button if Mod Menu is installed (no duplicate buttons).
- Loads instantly: nothing on this screen may block the main thread; network data (servers, news) fills in with skeletons first.

---

## 6. PK Menu: one screen for everything
Open with **Right Shift** (rebindable), from the PK title screen, or from the pause menu. It mirrors the launcher's pages.

| Page | What the player can do |
|---|---|
| **Home** | Current instance, FPS now, server, quick toggles (Motion blur, Zoom, Fullbright, Boost preset) |
| **Mods** | Installed mods with real icons; on/off switches; update; remove; **Discover** tab to add new mods ([§7](#7-mods-shaders-and-packs-in-game-all-in-one)) |
| **Shaders** | Installed shader packs, one-click install, on/off, Low/Medium/Ultra preset |
| **Resource Packs** | Browse, install, enable, reorder, preview |
| **Skins** | Skin changer ([§9](#9-skin-changer)) |
| **Accounts** | Account changer ([§10](#10-account-changer)) |
| **Visuals** | Motion blur and other visuals ([§11](#11-visuals-motion-blur-and-more)) |
| **Performance** | Boost presets, FPS limiter, real FPS monitor |
| **HUD** | Drag-and-drop HUD editor |
| **PvP** | Keystrokes, CPS, animations, crosshair |
| **Friends** | Friends, party, invite (when the PK backend supports presence; otherwise "Coming soon") |
| **Settings** | Keybinds, theme sync, language, classic screens toggles, Advanced |

UI requirements:
- Left icon rail (same icons as the launcher), content on the right, search box at the top that searches **every** setting, mod and page.
- Opens in under 100 ms, animates in, closes with Esc or Right Shift.
- Game keeps running behind it in multiplayer; in singleplayer it pauses like the pause menu.
- Fully usable with mouse, keyboard and controller.

---

## 7. Mods, shaders and packs in game (all-in-one)
The player can install anything without leaving the game, and it must be easier than in the launcher.

**Discover (inside PK Menu → Mods / Shaders / Resource Packs)**
- Source: **official Modrinth API** (`api.modrinth.com/v2`), hash-checked downloads (SHA-512). CurseForge *(optional, later)*.
- **Shows only what works** with the running Minecraft version and Fabric by default. A visible line says "Showing mods for Fabric 1.21.4". An "Show everything" switch exists.
- Cards: real project icon, name, author, short description, downloads, and one **Get** button.
- **One click install**: Get → Checking → Downloading (real bytes) → Installed. Required dependencies (e.g. Fabric API, Cloth Config) install automatically and are listed in plain words: "Also installing Fabric API (needed)".
- **"Install shaders" in one click**: if Iris (and Sodium where needed) is missing, install it, then the chosen shader pack, then apply it. Show a short plan first:
  ```
  To use shaders:
   ✓ Iris Shaders (needed)
   ✓ Sodium (needed)
   ✓ Complementary Reimagined (shader pack)
  [Install all]
  ```
- **Collections:** one-click sets like "Max FPS", "PvP pack", "Survival beauty", "Low-end PC".
- Loading states: skeleton cards while searching, never a blank screen.
- Errors in plain words: "This mod doesn't support 1.21.4 yet." / "No internet." / "Download failed, try again."
- Everything installed in game appears in the PK Launcher instance immediately, and the reverse ([§15](#15-pk-launcher-bridge)).

**Plan view instead of "tool use"**
Any multi-step action (install shaders, apply a collection, fix a crash) shows a short human plan with steps: **Planning → Finding → Installing → Done**, each with the mod icon and size. Never show internal function names or raw results.

**PK Assistant in game** *(optional, P1 if time allows)*
A small chat in the PK Menu, using the same PK AI as the launcher (free default: GLM-4.7 Flash via the PK AI proxy; the player's own key/provider if set in the launcher). "Install sodium and a minimap" → plan view → done. It must never delete files without asking.

---

## 8. Live mod switching and Hotwire
Goal: change mods with as few restarts as possible.

**Hotwire integration (preferred when available)**
- [Hotwire](https://modrinth.com/mod/irenehotwire) by dearIrene turns Fabric mods off/on, adds and updates them live, and supports 1.21.1–1.21.11, 26.x and 1.8.9.
- Hotwire publishes an official **API** (`HotwireApi`, Modrinth maven `maven.modrinth:irenehotwire`). PK Client uses it **as an optional dependency** (`modCompileOnly`, never bundled), keeping all Hotwire references in one compat class so PK Client still loads without it.
- When Hotwire is installed, the PK Menu Mods page uses Hotwire's API for live on/off, so switches take effect without a restart, with the same rules and messages Hotwire gives.
- PK Launcher offers a one-click "Enable live mod switching (Hotwire)" option that downloads Hotwire **from Modrinth** into the instance. The PK Client jar must **not** contain or repackage Hotwire code (its licence, Modified Polyform Strict 1.0.0, forbids reuse).
- The PK UI wraps it: same PK design, plain words, plan view.

**Without Hotwire (fallback)**
- Changes are queued as **"Pending: applies on next restart"** with a one-click "Restart now" that relaunches the game through PK Launcher and rejoins the same world/server.
- Resource packs and shaders still apply live (Minecraft and Iris support that natively).
- A PK-written live switcher *(later)* may be built from scratch, never from Hotwire's code.

**Always**
- Dry-run compatibility check before adding a mod (version, loader, declared conflicts).
- Crash guard: if a new mod crashes the game, PK Launcher disables it on the next start and shows a plain-words report with an Undo.

---

## 9. Skin changer
PK Menu → **Skins**.
- Live 3D preview of the player model (rotate with mouse), Classic/Slim arm toggle.
- **Upload** a PNG, pick from **skin history**, or pick from a PK gallery *(later)*.
- **Apply** uploads the skin to the player's **Microsoft/Mojang profile** via the official Minecraft Services API (`POST /minecraft/profile/skins`) using the session token obtained **through the PK Launcher bridge** (the token is never written to disk by PK Client).
- After applying, refresh the local skin immediately so the player sees it in game; other players see it after their client refetches (explain: "Others will see it after rejoining").
- Capes: list the capes the account owns (`/minecraft/profile`), select the active one (official API). PK cosmetic capes are separate ([§14](#14-social-badges-and-cosmetics)).
- Validates 64×64 / 64×32 PNG before uploading; clear errors in plain words.
- Offline-profile skins (local only) apply to the local render only and say so.

---

## 10. Account changer
PK Menu → **Accounts**, and on the PK title screen.
- Lists the accounts saved in PK Launcher (head, name, type badge).
- **Switch** to another saved account:
  - On the title screen: switch the session in place (swap the game's `Session`/`User` object with the new account's profile and token obtained from PK Launcher over the bridge), then refresh skin and profile. No restart.
  - While in a world/server: ask "Leave and switch?", disconnect, switch, return to the title screen.
- **Add account**: opens PK Launcher's Microsoft sign-in (system browser / launcher window) and the new account appears in game when done.
- Tokens stay in PK Launcher (OS-protected storage). PK Client only receives a short-lived session for the chosen account over the local bridge and keeps it in memory.
- Only accounts allowed by PK Launcher's rules appear (see [§16](#16-fair-play-and-account-rules)).

---

## 11. Visuals: motion blur and more
- **Motion blur**: on/off and strength slider (0–100%), shader-based post effect, works with and without Iris, auto-off when it would conflict with an active shader pack's own blur. Must not cost more than ~3% FPS at default strength on a mid-range GPU (measure and document).
- Fullbright / better night vision (client-side).
- Zoom (C, scroll to adjust, smooth).
- Custom crosshair editor.
- Enchantment glint colour, particle multiplier, low fire, no hurt-camera shake.
- Client-side time/weather/sky (singleplayer and where allowed).
- Menu blur behind PK screens (solid dim fallback if blur is off; no gradients).

---

## 12. Performance
- Recommended bundle through PK Launcher's Boost FPS preset (installed from Modrinth, not repackaged): Sodium, Lithium, Entity Culling, ImmediatelyFast, FerriteCore, ModernFix, MoreCulling (version-aware; only what supports the running version).
- Presets: **Potato / Balanced / Max FPS / Quality**, one click.
- Background FPS limiter when tabbed out.
- **Real** FPS monitor: FPS, 1% low, frametime graph. No fake multipliers, ever.
- PK Client itself must cost < 1% FPS with all features off and < 150 MB extra RAM.

---

## 13. PvP, HUD and quality of life
Carried over from spec 1.0 (unchanged scope):
- **PvP:** keystrokes, CPS, combo counter, 1.7/1.8 animations, toggle sprint/sneak, hit colour, armor/potion HUD, pack display.
- **HUD editor:** drag, snap, scale, colour; FPS, ping, coords, direction, biome, clock, CPS, armor, potions, memory, server IP; per-server profiles; share code.
- **QoL:** zoom, freelook (auto-off where blocked), chat timestamps/search/compact, screenshot manager, waypoints and death point, numerical durability.
- **Built-in PvP practice modes** *(later, after v1.1)*: bots, Sumo, Bridge, Aim trainer.

---

## 14. Social, badges and cosmetics
- PK badge next to nametags for PK Client users (Owner, Staff, Partner, Creator, Booster, Beta Tester), player can hide it.
- Cosmetic capes/wings/hats visible only to PK Client users (client-side; servers unaffected), bought with PK Coins in the launcher's store.
- Friends/party/PK chat when the PK backend has presence; until then the page shows "Coming soon". Never show fake online status.

---

## 15. PK Launcher bridge
- **Local WebSocket** on `127.0.0.1` with a random port and a one-time token passed by PK Launcher at launch (JVM property or env var). Reject any other origin.
- Messages (JSON): `theme.get`, `instance.info`, `content.changed` (both directions), `install.request`, `install.progress`, `account.list`, `account.session` (short-lived, in-memory), `account.add`, `skin.apply`, `game.status` (server, FPS, session time), `restart.request`, `crash.report`.
- Launcher stays fully usable while the game runs.
- If the launcher isn't running, PK Client still works; features that need the launcher (accounts, add account) say "Open PK Launcher to use this."

---

## 16. Fair play and account rules
- **Legit client only:** no X-ray, auto-clicker, kill aura, reach hacks, or any cheat.
- Features some servers ban (freelook, minimap radar, etc.) turn off automatically on servers that ask (server opt-out channel / blocklist).
- **Accounts:** play requires a **genuine Minecraft: Java Edition account (Microsoft)**. Offline profiles are only allowed for singleplayer/LAN on a PC where an account that owns the game is saved, matching PK Launcher's rule. PK Client must not add any way around this.
- No hidden telemetry. Crash reports are sent only when the player presses Send.

---

## 17. Architecture and multi-version build
```
pk-client/
├── common/            # version-independent code: PK Menu UI kit, pages, bridge client, Modrinth client, plan view
├── versions/
│   ├── 1.21.11/       # thin per-version layer: mixins, rendering glue
│   ├── 1.21.4/
│   ├── 1.21.1/
│   ├── 1.20.6/
│   ├── 1.20.4/
│   └── 1.20.1/
├── compat/hotwire/    # optional Hotwire API calls, isolated
├── compat/iris/       # shader detection/apply
├── compat/modmenu/
└── build.gradle(.kts) # multi-version build
```
- **Multi-version:** one source tree with per-version layers. Use a preprocessor-style multi-version setup (e.g. **Stonecutter**) so one codebase produces a jar per Minecraft version. Group nearby versions that share the same code where possible (e.g. 1.21.2–1.21.4).
- **Mappings:** Yarn or official Mojang mappings, consistently.
- **UI kit:** a small PK widget library (button, toggle, slider, card, rail, search, skeleton, toast, plan view) drawn with the version's GUI renderer, themed from tokens. All pages built from this kit so they look the same on every version.
- **Threads:** network and file work off the render thread; UI updates posted back to the client thread.
- **Output:** `pk-client-<version>-mc<mcversion>.jar` per version, published to the PK update channel so PK Launcher can install the right one per instance.
- **CI:** build every version on every push (CircleCI, matching PK Launcher's CI), plus a headless client smoke test per version where possible.

---

## 18. Roadmap and acceptance criteria

| Phase | Scope | Versions |
|---|---|---|
| **v0.1** | UI kit, PK Menu shell, PK loading screen (Mojang + PK), PK title screen, theme sync over bridge | 1.21.1, 1.21.4, 1.21.11 |
| **v0.2** | Mods/Shaders/Resource Packs Discover + one-click install + plan view, Performance presets, real FPS monitor, motion blur | same |
| **v0.3** | Skin changer, account changer, Hotwire integration + restart fallback | same |
| **v0.4** | HUD editor, PvP suite, QoL | all 1.21.x |
| **v1.0** | Polish, every P1 version, crash guard | **all 1.21.x** |
| **v1.1** | Port to every P2 version | **all 1.20.x** |
| later | 26.x, 1.8.9, PvP practice modes, PK Assistant in game, cosmetics/friends with backend | |

**A phase is done only when, on every version in its row:**
1. The game launches from PK Launcher with PK Client and reaches the PK title screen with no errors in `latest.log`.
2. Loading screen shows Mojang **and** PK Launcher branding with real progress.
3. Right Shift opens the PK Menu in < 100 ms; every page renders at GUI scale 2/3/4/Auto with no clipping or overlap.
4. "Install shaders" from the PK Menu installs Iris (+ Sodium if needed) and a shader pack and applies it, in one click, with the plan view.
5. A mod installed in game appears in the launcher instance (and the reverse) within 2 seconds.
6. Skin change applies on the account and updates in game; account switch works on the title screen.
7. Motion blur toggles live; FPS cost measured and written in the release notes.
8. No gradients, no green dots, no raw ids/tool names/JSON in normal screens.
9. Screenshots of every page for that version are attached to the release PR.

---

## 19. Credits and licences
- **Hotwire** by dearIrene: live mod switching and an in-game Modrinth store. Licensed **Modified Polyform Strict 1.0.0**: PK Client may only call its **public API as an optional dependency** and let players download Hotwire from Modrinth. Its code is **never copied, bundled or repackaged**.
- **OneClient** by Polyfrost: inspiration for an all-in-one client and unified config. Check its licence before reusing anything.
- Sodium, Lithium, Iris and other mods keep their own licences and are downloaded from Modrinth, never repackaged without permission.
- Mojang Studios branding on the loading screen remains Mojang's. PK Client is **not affiliated with Mojang or Microsoft**.

---
**Made by Team RealHackers**

---

# Spec 3.0 changes (2026-11-22)

Spec 3.0 keeps everything above and adds the following. Where they differ, 3.0 wins.

**Target:** match everything OneClient (Polyfrost) offers, then beat it: better UI, more mods, Ultra FPS Boost,
in-game voice chat, in-game store, skin and account changer.

## Ultra FPS Boost (replaces §12 Performance)
One button in the PK Menu and on the launcher's Play card. Levels, one click each:
- **Balanced**: performance mods on, vanilla look kept.
- **Max FPS**: + lower clouds/particles/entity distance, smart render distance, faster leaves, no vignette.
- **Ultra FPS Boost**: + aggressive culling, simplified leaves/grass, capped entity/particle counts, clouds off,
  minimum smooth lighting, dynamic render distance that drops when FPS falls under the target and comes back.
- **Potato**: integrated graphics / 4 GB RAM: everything above + reduced chunk updates, mipmaps off.
- **Quality**: strong PCs, performance mods on, eye-candy kept.

Performance mods (installed from Modrinth by PK Launcher, version-aware, never repackaged): Sodium, Lithium,
Entity Culling, ImmediatelyFast, FerriteCore, ModernFix, MoreCulling, Debugify, Noisium, C2ME (opt-in), Krypton,
Dynamic FPS, BadOptimizations, Sodium Extra + Reese's Sodium Options, a ScalableLux/Starlight-class lighting mod.

PK-side: smart JVM flags from the launcher (RAM never above half of system RAM), FPS target mode, background
limiter (5-15 FPS tabbed out/AFK), lazy-loaded pages, cached icons, real FPS monitor (FPS, 1% and 0.1% lows,
frametime graph, CPU/GPU/RAM), benchmark on a fixed camera path with before/after per level. Only measured numbers.
Budgets: < 1% FPS and < 150 MB RAM with all features off; < 1.5 s added startup.

## In-game voice chat (new)
PK Menu → Voice.
- **A. Server proximity voice** through **Simple Voice Chat** (installed from Modrinth, integrated via its public
  API, never bundled): mic picker, push-to-talk or voice activation, mic test with live level meter, noise
  suppression, per-player volume, mute/deafen keys, speaking indicator. LAN worlds opened to friends get it too.
- **B. PK Party Voice** with PK friends on any server: Opus over the PK voice relay, encrypted in transit, talking
  overlay movable in the HUD editor, keys V / M / N by default. Needs the PK backend; "Coming soon" until then.
- Mic never opens until the player turns voice on. Report and block from the voice list. Servers can opt out.

## OneClient parity and more (new)
Third-party mods are installed from Modrinth by the launcher and configured from the PK Menu. Parity list: themes,
unified mod settings (reads Cloth Config / YACL / Mod Menu configs), HUD editor, world hosting, performance
bundle, custom mod selection, cosmetics, controller support (Controlify), voice chat, zoom and freelook, 3D skin
layers and wavy capes, chat tweaks, crash recovery, motion and menu blur, sprint/time/weather/nametag tweaks,
particles and damage tint, dynamic lights, connected/animated textures and skyboxes, shaders (Iris), AppleSkin-style
hunger, shulker preview, effect timers, scoreboard, screenshot tool, optional Hypixel pack.
PK-only extras: live mod switching (Hotwire API), in-game store, skin and account changer, PK loading and title
screens, PK Party Voice, PK Assistant, FPS target mode + honest benchmark, quests / PK Coins sync, replay (later),
minimap and waypoints with auto-off where banned.

## Default mod set: PK Pack (new)
First-launch checklist "Choose what you want", grouped Performance (on by default), Visuals, HUD & PvP,
Social & Voice, Utility, Hypixel. Icon, one sentence and size per item; unavailable ones greyed with
"Not out for 1.21.x yet". Starter list: Sodium, Lithium, Entity Culling, ImmediatelyFast, FerriteCore, ModernFix,
MoreCulling, Dynamic FPS, Iris, Continuity, LambDynamicLights, 3D Skin Layers, Wavey Capes, Zoomify, AppleSkin,
Shulker Box Tooltip, Controlify, Simple Voice Chat, Mod Menu, Cloth Config, Fabric API.

## World hosting (new)
"Open to friends" on any singleplayer world through a PK invite, no port forwarding (PK relay or e4mc-style
tunnel). Host controls: who can join, kick, guest game mode, pause when empty. Voice works for guests.
Needs the PK relay; "Coming soon" until then.

## Roadmap (3.0)
| Phase | Scope |
|---|---|
| v0.1 | UI kit, PK Menu shell, PK loading screen, PK title screen, theme sync |
| v0.2 | Discover + one-click install + plan view, Ultra FPS Boost + FPS target + FPS monitor + benchmark, motion blur, PK Pack checklist |
| v0.3 | Skin changer, account changer, Hotwire + restart fallback |
| v0.4 | HUD editor, PvP suite, QoL, Simple Voice Chat UI, OneClient-parity mods in PK Pack |
| v1.0 | Polish, every 1.21.x, crash guard |
| v1.1 | Every 1.20.x |
| v1.2 | PK Party Voice, world hosting, friends/party (needs PK backend relay) |
| later | 26.x, 1.8.9, PvP practice, PK Assistant in game, replay, cosmetics shop |

Extra acceptance checks: Ultra FPS Boost benchmark on one low-end and one mid-range PC with real before/after
numbers; voice mic test meter works and Simple Voice Chat connects on a test server.

Credits addition: **Simple Voice Chat** by henkelmax is integrated through its public API and installed from
Modrinth; never bundled (its licence is All Rights Reserved).
