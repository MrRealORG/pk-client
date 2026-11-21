<p align="center">
  <img src="docs/assets/banner.png" alt="PK Client" width="100%">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/loader-Fabric-1B1D21?style=flat-square&labelColor=F2333F" alt="Fabric">
  <img src="https://img.shields.io/badge/Minecraft-1.21.4-1B1D21?style=flat-square&labelColor=F2333F" alt="Minecraft 1.21.4">
  <img src="https://img.shields.io/badge/Java-21-1B1D21?style=flat-square&labelColor=F2333F" alt="Java 21">
  <img src="https://img.shields.io/badge/status-v0.1-1B1D21?style=flat-square&labelColor=F2333F" alt="status">
</p>

<p align="center">
  <b>The all-in-one in-game client for <a href="https://mrrealorg.github.io/pk-launcher-web/">PK Launcher</a>.</b><br>
  A PK loading screen, a PK home screen, and one menu for mods, shaders, packs, skins, accounts, visuals and voice,<br>
  all without leaving the game.
</p>

---

> **OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.**
> This applies to every person and agent working on PK Client or PK Launcher.

## Download

**[Download the newest PK Client jar (Minecraft 1.21.4, Fabric)](https://github.com/MrRealORG/pk-client/raw/main/download/pk-client-latest-mc1.21.4.jar)**

Put it in your `mods` folder with [Fabric API](https://modrinth.com/mod/fabric-api) (Fabric Loader 0.16.14 or newer). This link is updated with every build.

## Screenshots

| Loading screen | Lobby |
|---|---|
| ![Loading](docs/screenshots/loading.png) | ![Lobby](docs/screenshots/main-menu.png) |

| Colour filter (world only, HUD untouched) | PK Menu in game |
|---|---|
| ![Filter](docs/screenshots/filter-mono.png) | ![Menu](docs/screenshots/ingame-menu.png) |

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
| Menu themes: PK Red, End Void, Nether Ember, Night Sky, Sakura Evening, Minecraft World (animated pixel art) | Done |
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
| Discover: in-game mods, shaders, resource packs from Modrinth | Planned (v0.2) |
| Ultra FPS Boost presets, FPS target mode, benchmark | Planned (v0.2) |
| Motion blur | Planned (v0.2) |
| Skin changer when started from PK Launcher: the same Skins page (Upload, library, drag-and-drop a PNG) hands the skin to PK Launcher, which applies it with the official Minecraft Services API and keeps its own skin list in sync; without the launcher the page uploads directly as before | Built (v0.2), unit-tested; needs PK Launcher `feat/pk-client-bridge`; not yet tried against a real account |
| Account changer through PK Launcher: list saved accounts, switch, launcher offers a restart | Built (v0.2), unit-tested; same as above |
| Profile (name, UUID, skin, cape) from PK Launcher, "PK Client connected" in the launcher | Built (v0.2) |
| Hotwire live mod switching | Planned (v0.3) |
| HUD editor, PvP suite, quality-of-life | Planned (v0.4) |
| PK Party Voice on any server, world hosting, friends | Planned (v1.2, needs PK backend) |

The full product spec lives in [`docs/SPEC.md`](docs/SPEC.md).

## Install

PK Launcher installs the right PK Client build for your instance automatically.
To install by hand: drop `pk-client-<version>-mc1.21.4.jar` and [Fabric API](https://modrinth.com/mod/fabric-api)
into your `mods` folder (Fabric Loader 0.16 or newer, Java 21).

| Key | Action |
|---|---|
| Right Shift | Open or close the PK Menu (change it in Controls) |
| Esc | Close the PK Menu |
| Tab / arrows / Enter | Move around and press, no mouse needed |

## Voice chat

Proximity voice uses **Simple Voice Chat** by henkelmax. Its licence does not allow its code to be copied or bundled,
so PK Client installs the official build from Modrinth for you in one click and gives it PK controls. A PK-made
party voice that works on any server is planned once the PK voice relay exists.

## Building

```bash
./gradlew build          # jar in build/libs
./gradlew test           # unit tests
./gradlew runClient      # start a dev client
```

Requires JDK 21. The build targets one Minecraft version at a time (`gradle.properties`); multi-version builds
come with the 1.21.x port.

## For PK Launcher: the bridge

PK Launcher starts a loopback-only (`127.0.0.1`) WebSocket and starts the game with
`-Dpk.bridge.port=<port> -Dpk.bridge.token=<per-launch token>` (or `PK_BRIDGE_PORT` / `PK_BRIDGE_TOKEN`).
PK Client connects to `ws://127.0.0.1:<port>/pk-client`, says `hello` with protocol version 1, and speaks small
JSON messages: theme, news, quick join, coins, profile, skin change, account list/switch, game status.
Microsoft / Minecraft access tokens never go over the bridge: when the launcher is connected, skin changes are done by the launcher.
Full schema and versioning: [`docs/BRIDGE.md`](docs/BRIDGE.md) (same file in the PK Launcher repo).
Without the launcher, PK Client still works and the features that need it say "Open PK Launcher to use this."

PK Launcher adds PK Client automatically to Fabric 1.21.x / 1.20.x instances (the player can turn it off) from the
latest GitHub release of this repo, asset `pk-client-<version>-mc<minecraft>.jar`. Until a release exists the
launcher says "Coming soon" and accepts a jar you built (`./gradlew build`, then **Add jar** on the instance page).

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
