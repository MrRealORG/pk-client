<p align="center">
  <img src="docs/assets/banner.png" alt="PK Client" width="100%">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/loader-Fabric-1B1D21?style=flat-square&labelColor=F2333F" alt="Fabric">
  <img src="https://img.shields.io/badge/Minecraft-1.21--1.21.11-1B1D21?style=flat-square&labelColor=F2333F" alt="Minecraft 1.21 to 1.21.11">
  <img src="https://img.shields.io/badge/Java-21-1B1D21?style=flat-square&labelColor=F2333F" alt="Java 21">
  <img src="https://img.shields.io/badge/status-v0.5.1-1B1D21?style=flat-square&labelColor=F2333F" alt="status">
</p>

<p align="center">
  <b>The all-in-one in-game client for <a href="https://mrrealorg.github.io/pk-launcher-web/">PK Launcher</a>.</b><br>
  A PK loading screen, a PK home screen, and one menu for mods, shaders, packs, skins, accounts, visuals and voice,<br>
  all without leaving the game.
</p>

---

## Download

**[Download PK Client 0.5.1 all-in-one (12 jars: Minecraft 1.21 - 1.21.11 + full source)](https://gofile.io/d/yy1Y8oEa)**

Drop the jar that matches your Minecraft version into your `mods` folder with [Fabric API](https://modrinth.com/mod/fabric-api) (Fabric Loader 0.16+, Java 21). The zip also has the complete source and `tools/build-multi.sh`. On 1.21/1.21.1, remove TLauncher's `tl_skin_cape_*.jar` first - it declares itself incompatible with entityculling/notenoughanimations/skinlayers3d and Fabric refuses to start while both are installed.

## Screenshots

| Loading screen | Lobby |
|---|---|
| ![Loading](docs/screenshots/loading.png) | ![Lobby](docs/screenshots/main-menu.png) |

| Colour filter (world only, HUD untouched) | PK Menu in game |
|---|---|
| ![Filter](docs/screenshots/filter-mono.png) | ![Menu](docs/screenshots/ingame-menu.png) |

| PK Settings list (r3) | HUD in game (r3): session time, durability alert |
|---|---|
| ![Settings list](docs/screenshots/settings-list-dynamicfps.png) | ![HUD r3](docs/screenshots/hud-r3.png) |

| Every vanilla menu in PK Look |
|---|
| ![PK Look](docs/screenshots/pk-look-options.png) |

## What it is

Press **Play** in PK Launcher and the game itself feels like PK:

- **PK loading screen** next to Mojang's logo, with the real loading progress (never a made-up number).
- **PK home screen** (the lobby): a big Play card, your skin and name on a PK-red stage, Quick Join with live
  player counts and ping, PK news, and every vanilla button still one click away.
- **PK Menu** on **Right Shift**: one calm, searchable screen for everything.
- **Your colours**: pick your own accent and background, or let PK Launcher's theme drive it.
- **Colour filters** for the world: Vivid, Warm, Cool, Sepia, Black and white, Night, plus colour-blind friendly
  modes, with saturation, contrast and brightness sliders. Your HUD and menus stay untouched.

Made by **Team RealHackers**. PK Client is not affiliated with Mojang or Microsoft.

## Feature status

Honest status, updated with every release. Nothing is listed as done until it runs in game.

| Area | Status |
|---|---|
| PK UI kit (buttons, switches, sliders, swatches, rail, skeletons) | Done (v0.1) |
| PK Menu: 13 pages, search, scrolling, keyboard navigation, pause-menu button | Done (v0.1) |
| PK loading screen (Mojang + PK co-branding, real progress) | Done (v0.1) |
| PK lobby: Play, Quick Join with real pings, news, your skin, cards you can add and reorder | Done (v0.1) |
| Theme, news, quick join and skin from PK Launcher over the local bridge | Done (v0.1), needs the launcher side |
| Custom accent and background colours | Done (v0.1) |
| Colour filters and saturation / contrast / brightness | Done (v0.1) |
| Real FPS monitor (FPS, 1% and 0.1% low, frame-time graph) | Done (v0.1) |
| One-click Simple Voice Chat install, one-click Iris + Sodium install | Done (v0.1) |
| Home screen: animated pixel theme, big PK logo, Continue, Quick Join with live player counts, your player, account and coins | Done |
| PK Menu mod grid (Lunar/Feather style): categories, search, Options and Enabled/Disabled on every card | Done |
| Menu themes: PK Red, End Void, Nether Ember, Night Sky, Sakura, Retro Arcade, Deep Ocean, Desert Dusk, Snowfall, Halloween, Minecraft World (animated pixel art) | Done |
| Theme Store: live animated previews, try before you apply, menus take the theme's colours (can be turned off) | Done |
| Crosshair editor: 7 shapes, size, gap, thickness, outline, dot, colour, opacity, turns red on a target, live preview | Done |
| Block outline colour and thickness, hit colour (tint when a mob is hurt) | Done |
| HUD: direction bar (compass), combo counter, reach display (display only), arrow and totem counter | Done |
| HUD: FPS, CPS, coordinates and facing, ping, speed, clock, day, biome, memory, server, potion effects with time left, armor durability, keystrokes | Done |
| Key Sounds: creamy or clicky keyboard sounds and mouse clicks, PK's own sounds, volume slider | Done |
| Drag-and-drop HUD editor (Right Ctrl): snap guides, resize, hide, arrow-key nudge, reset | Done |
| Zoom (hold C, scroll to adjust), Fullbright, Toggle sprint and sneak | Done |
| Skin changer: upload to your Minecraft account, skin library, Classic/Slim, back to default | Done (needs a Microsoft sign-in) |
| Replay: one-click install of the official ReplayMod | Done |
| Discover: search Modrinth and install mods, resource packs and shaders in one click (version matched, SHA-512 checked, Use now for packs) | Done |
| PK Look: every vanilla menu (buttons, sliders, text boxes, tabs, backgrounds) in PK style, can be turned off | Done |
| Moving, blurred world behind the lobby and PK Menu; one-tap Continue for your last world | Done |
| PK Coins in the lobby and PK Menu (from PK Launcher) | Done, needs the launcher side |
| Ultra FPS Boost presets (FPS Boost, Ultra FPS, restore), FPS target slider, 30 second benchmark with real measured lows | Done |
| Motion blur (camera streaks while you turn, Reduce motion turns it off) | Done |
| PK Menu hotbar: the website's slot navigation, press 1-9 and 0 or click a slot | Done |
| Account changer through PK Launcher (bridge protocol 1) | Done |
| 12 Minecraft versions: 1.21 - 1.21.11, one jar each (26.x waits on Yarn mappings) | Done |
| Freelook (hold Left Alt) | Done (camera only; toggle for servers in config) |
| Waypoints: beam, on-screen marker, death waypoint, saved per world and server (B) | Done |
| Chat tweaks: timestamps, stacked repeats, name highlight, right-click to copy | Done |
| Screenshot gallery | Done |
| Pause menu redesign (PK pause menu with tools) | Done |
| PK Settings list (Right Shift or LIST in the PK Menu): compact, searchable, every module and its settings in place, keyboard first | Done (r3) |
| Dynamic FPS: fewer frames in the background, minimised or idle; optional quieter sound in the background (only ever lowers the cap) | Done (r3) |
| Entity culling: skip drawing far dropped items, armour stands, frames, mobs, XP orbs and arrows (players are never hidden) | Done (r3) |
| Screenshot share: "[Send to PK Launcher]" after F2, /pkshare, gallery button, optional auto send | Done (r3), needs the launcher side (`screenshot.share`) |
| Durability alert: banner and soft ping when a tool or armour piece drops to your warning level | Done (r3) |
| Reconnect button on the disconnect screen, optional auto reconnect (3 tries, never after a ban, whitelist or kick) | Done (r3) |
| Share coordinates into chat (you press Enter) or the clipboard: key or /pkcoords | Done (r3) |
| HUD: session time, sprint/sneak toggled status | Done (r3) |
| 1.8.9: Dynamic FPS, durability alert, Reconnect button, session time | Done (r3) |
| PK Party Voice on any server, world hosting, friends | Planned (v1.2, needs PK backend) |

The full product spec lives in [`docs/SPEC.md`](docs/SPEC.md).

## Install

PK Launcher installs the right PK Client build for your instance automatically.
To install by hand: drop `pk-client-<version>-mc<your-version>.jar` and [Fabric API](https://modrinth.com/mod/fabric-api)
into your `mods` folder (Fabric Loader 0.16 or newer, Java 21).

| Key | Action |
|---|---|
| Right Shift | Open or close the PK Menu (change it in Controls) |
| Esc | Close the PK Menu |
| (unbound) | PK Settings list, share coordinates, send last screenshot: set them in Controls |
| /pkshare, /pkcoords, /pksettings | Client-only commands (never sent to the server) |
| Tab / arrows / Enter | Move around and press, no mouse needed |

## Voice chat

Proximity voice uses **Simple Voice Chat** by henkelmax. Its licence does not allow its code to be copied or bundled,
so PK Client installs the official build from Modrinth for you in one click and gives it PK controls. A PK-made
party voice that works on any server is planned once the PK voice relay exists.

## Building

```bash
./gradlew build                  # jar in build/libs (default target 1.21.4)
./tools/build-multi.sh           # every supported version, one jar each
./tools/build-multi.sh 1.21.11   # a single version
./gradlew test                   # unit tests
```

Requires JDK 21. Version-specific code lives in family directories (java121/java122/java125/java128/java129/
java1299x/java12911/java-legacy-screens + resources-legacy/resources-modern); see `docs/VERSIONS.md` for the
exact matrix.

## For PK Launcher: the bridge

PK Launcher starts the game with `-Dpk.bridge.port=<port> -Dpk.bridge.token=<one-time token>`
(or `PK_BRIDGE_PORT` / `PK_BRIDGE_TOKEN`). PK Client connects to `ws://127.0.0.1:<port>/pk-client` and speaks
small JSON messages. See [`docs/BRIDGE.md`](docs/BRIDGE.md). Without the launcher, PK Client still works and the
features that need it say so.

## Credits and licences

- Simple Voice Chat (henkelmax), Sodium, Iris, Lithium and every other mod keep their own licences. PK Client never
  bundles or repackages them; they are downloaded from Modrinth.
- Hotwire (dearIrene) is used only through its public API, as an optional dependency.
- Mojang Studios branding on the loading screen remains Mojang's.
- PK Client © Team RealHackers. All rights reserved. See [`LICENSE`](LICENSE).

## Fonts
PK screens use [Inter](https://rsms.me/inter/) by Rasmus Andersson and PK Blockletter from the PK Launcher site, both under the SIL Open Font License 1.1 (see `licenses/`).

![Discover](docs/screenshots/discover.png)
![Mods](docs/screenshots/mods-menu.png)
![HUD](docs/screenshots/hud.png)
![HUD editor](docs/screenshots/hud-editor.png)
