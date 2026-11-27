# Progress log

> OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.

## 2026-11-27 — Phase A: launcher-party bridge (client side in progress)
- Imported the supplied product/UI spec as `docs/CLIENT.md`, plus `tools/pk_bridge_mock.py` and `tools/MiniBridge.java`.
- Added bounded, immutable `party.state` parsing; the client requests party state after feature negotiation, caches it on the game thread, and clears it on disconnect.
- Added a movable party HUD panel, PK Menu → Friends party summary, and a dedicated party panel/chat screen. M/N control mute/deafen, V is release-safe push-to-talk, P opens the panel, and Y opens party chat.
- Added short-lived PK toasts for party updates/errors and sends real tab-list ping in `game.status` immediately on world join/leave and every 10 seconds.
- Freelook now defaults off on multiplayer servers; legacy configs migrate the unsafe old default, and Settings exposes an explicit opt-in that current-schema configs preserve.
- Client-side only: PK-Launcher is a separate repository and is not checked out here. Mirror the `docs/BRIDGE.md` additions and confirm its `party`, `voice.control`, and `party.chat` feature implementation there before calling Phase A complete.
- Tests added for party payloads/requests and the safety migration. Verification so far: Python WebSocket smoke against the mock passes for party state, mute/deafen, PTT, Unicode chat limits, and a mock restart/reconnect; Python syntax and changed Java syntax checks pass. Full Java compilation/JUnit and the Java client's reconnect flow remain pending because this sandbox has no Gradle distribution or JDK compiler.

## 2026-11-22 — v0.2 launcher bridge (branch `feat/launcher-bridge`)
- Bridge protocol 1 (docs/BRIDGE.md, same file in PK Launcher): `hello` now carries `protocol`; the launcher answers
  `hello.ok` with its features. New: `profile`, `skin.apply` / `skin.apply.result` / `skin.changed`,
  `account.list`, `account.switch` / `account.switch.result`, `game.status`, `error`.
- PK Menu → Skins (owner's skin changer kept as is): when PK Launcher is connected and offers `skin.apply`, Upload /
  library picks / a dropped PNG go to the launcher, which applies them through the official Minecraft Services API
  and pushes the new skin back; otherwise the page uploads directly as before. Drag-and-drop a PNG added.
- PK Menu → Accounts: accounts saved in PK Launcher, Switch button; the launcher makes it active and offers to restart
  the game (the running game keeps its session; no tokens cross the bridge).
- Game status (server, real FPS) sent to the launcher every 10 s.
- Tests: `BridgeProtocolTest` (protocol parsing/building, PNG checks). Launcher side tested in its own repo.
- Not done yet: trying it in a real game against a real Microsoft account; cape picking; in-session account swap.

## 2026-11-22 (night) — v0.1 foundations, tested in game on 1.21.4
Done and checked in a running dev client (Xvfb, software GL):
- PK loading screen with Mojang logo, PK co-branding, real progress, step label, classic toggle.
- PK lobby (title screen): Play, Multiplayer, Realms, PK Menu, Edit lobby, skin hero (launcher skin or account skin),
  cards you can add/remove/reorder (Quick Join with real pings, PK News, Clock, This session, Tip, Friends), bottom
  bar with Options, Mods, Skins, Accounts, Language, Accessibility, Quit.
- PK Menu (Right Shift, pause-menu button): 13 pages, search across pages/settings/mods, scrolling, keyboard nav.
- Visuals: 9 colour filters + saturation/contrast/brightness, world only (HUD untouched). Checked in a world.
- Performance: real FPS, 1% and 0.1% lows, frame-time graph, memory, render distance.
- Voice: one-click Simple Voice Chat install from Modrinth (downloaded and SHA-512 verified in test), key list once installed.
- Shaders: one-click Iris + Sodium install (same installer).
- Settings: classic screens, reduce motion, UI sounds, launcher theme sync, accent and background colour swatches.
- Bridge client: theme, news, quick join, skin.
- 7 unit tests pass.

Later the same night:
- PK Look built-in resource pack: vanilla buttons, sliders, text fields, tabs, scrollers, menu backgrounds and
  separators retextured in PK style (on by default; toggle in Resource Packs). Checked on the Options screen.
- Lobby: live blurred panorama behind it with a solid graphite layer and see-through panels; Continue last world.
- PK Coins chip in the lobby top bar and PK Menu header, Coins card on Home (bridge `coins`).

Next:
1. Discover store (Modrinth search with cards, filters to the running version, dependencies, plan view).
2. Ultra FPS Boost presets + FPS target mode + benchmark.
3. Motion blur, zoom, fullbright.
4. Multi-version builds (1.21.1, 1.21.11) with Stonecutter.

Known limits:
- Hero skin is a 2D front view (3D idle model planned).
- No Fabric pre-launch window exists, so the PK look starts with Mojang's first loading frame.


## 2026-11-22 night (interactive)
- Home redone Lunar/Feather style on animated pixel themes (theme/ThemeBackground), big PK Blockletter logo, LAUNCH-style Continue.
- PK Menu mod grid (screen/PkModsScreen) on Right Shift; install cards for ReplayMod, Simple Voice Chat, Iris, Sodium.
- HUD (hud/PkHud), CPS via MouseMixin, Zoom (mods/Zoom + GameRendererFovMixin), Fullbright (LightmapMixin), potions replace vanilla icons (InGameHudMixin).
- Skin changer (skins/SkinChanger) with library and try-on; Discover (install/Discover) for mods/packs/shaders.
- Fonts: Inter per GUI scale, PK Blockletter bitmap. Theme palette matches PK Launcher.
- Repo made public on the user's request.
Next: HUD editor (drag and drop), more themes + Theme Store, crosshair editor, freelook, waypoints, pause menu redesign, Ultra FPS Boost.

- 02:10: HUD rebuilt as separate Lunar-style boxes (hud/HudElement, hud/HudLayout) + drag-and-drop editor (screen/HudEditorScreen, Right Ctrl, also Edit HUD in PK Menu). New items: day, biome, memory, server.
- 02:20: Key Sounds (mods/KeySounds, KeyboardMixin, sounds generated by tools/gen_key_sounds.sh). User asked for CreamyKeys built in; it is All Rights Reserved so PK has its own version. Not audio-tested (no sound device in sandbox).
- Every session: after building, run tools/publish_jar.sh and commit download/pk-client-latest-mc1.21.4.jar so the README download link serves the newest build.

## 2026-11-23 03:00 PKT (scheduled session)
Shipped (checked in a running dev client at 1280x720, GUI scale Auto):
- 5 new animated pixel themes (theme/ExtraThemes): Retro Arcade, Deep Ocean, Desert Dusk, Snowfall, Halloween.
- Theme Store (screen/ThemeStoreScreen, THEMES tab via screen/MenuTabs): live tiles, big preview with a mini menu,
  Apply, "Theme colours on menus" (PkTheme takes the theme accent/background; custom colours still win; PK Red tile
  always paints in PK red via PkTheme.baseAccent()).
- Crosshair editor (screen/CrosshairScreen, mods/Crosshair): 7 shapes, size/gap/thickness/opacity, outline, dot,
  colour, target highlight; tabs for Hit colour (mods/HitColor + OverlayTexture mixins) and Block outline
  (WorldRendererMixin: colour, thick). Crosshair card on the Mods grid. Crosshair + red block outline seen in game;
  hit colour tab built but the tint itself was not visually checked yet.
- New HUD items: Direction bar (top centre), Combo counter, Reach display (display only, measured on
  AttackEntityCallback), Item counter (arrows + totems). hud/Combat has unit tests.
- HudLayout: items in their default spot now step around moved items instead of overlapping them.
Testing tips: tools are not preinstalled in a fresh sandbox: `sudo apt-get install -y xvfb xdotool`. Kill old
clients before relaunching (two windows = locked world). Cheats in the test world are on (level.dat allowCommands).
Next: freelook (off on opt-out servers), waypoints + death waypoint, chat tweaks, screenshot gallery, then
Ultra FPS Boost presets and the pause menu redesign.
Merge note (same session): main had moved on (0.5.1, bridge v1, multi-version build). This session's work was
replayed on top of it and checked again in game on 1.21.4. Heads-up for the next session: build.gradle asks for
Loom 1.17.1, which needs Gradle 9.5, but the wrapper is Gradle 8.14.3, and the src/main/java12x family folders
that build.gradle lists are not in the repo. For local 1.21.4 checks, temporarily use Loom 1.10.5 (do not commit it).

## Session 2026-11-23 06:00
- Freelook (mods/Freelook + FreelookMixin/FreelookEntityMixin): hold Left Alt, camera turns, player does not. Settings: enabled, allowed on servers. Unit test added. Compiles, loads a world with no mixin errors; look-around not yet checked by eye (headless, no input).
- Sandbox needed `sudo apt-get update` before installing xvfb.
Next: waypoints + death waypoint, chat tweaks, screenshot gallery, FPS Boost presets, pause menu redesign.

## Session 2026-11-23 09:00
- Waypoints (mods/Waypoints data + rules, mods/WaypointRender world beam + on-screen marker + death logic, screen/WaypointsScreen): key B opens the list, optional "Add a waypoint here" key (unbound by default). Saved per world/server in config/pk-client-waypoints.json, only shown in the dimension where they were made. Beam uses Minecraft's own beacon beam renderer (AFTER_TRANSLUCENT), labels are projected from the camera matrices so zoom and freelook line up. Death waypoint ("Last death", one per world) is dropped when you die and removed when you walk back within 3 blocks (both can be turned off).
- Chat tweaks (mixin/ChatHudMixin, ChatScreenMixin, mods/ChatTweaks, screen/ChatTweaksScreen): timestamps (24 h or 12 h), stacked repeats "(x3)", yellow highlight when a line mentions you, right-click a chat line to copy it (without timestamp/counter).
- screen/ToolScreen: new base for PK tool windows (preview/list left, scrolling settings right).
- Cards on the Mods grid (Waypoints, Chat Tweaks, both under Utility), entries in PvP page and settings search.
- Tests: WaypointsChatTest (distance text, names, one death waypoint, projection, JSON round trip, timestamps, repeat counter, copy cleanup, name mentions).
- Checked in a running 1.21.4 client at 1280x720: waypoint added, marker + distance on screen at the right spot, beam drawn, death waypoint saved after /kill, timestamps, (x2) stacking, right-click copy.
- NOTE: new code lives in src/main/java and uses Fabric WorldRenderEvents, BeaconBlockEntityRenderer.renderBeam(11 args) and ChatHud internals. Other Minecraft versions in the multi-version build may need a twin file in their family folder (the family folders are still not in the repo).
Next: screenshot gallery, FPS Boost presets (Sodium, Lithium, FerriteCore, ImmediatelyFast, EntityCulling), pause menu redesign, settings search page, boss bar tweak, nametag tweaks.

## Session 2026-11-23 21:00
- FPS Boost presets on the Performance page: Light (Sodium + Lithium) and Ultra (adds FerriteCore, ImmediatelyFast, Entity Culling), installed from Modrinth through ModrinthInstaller, turn on after restart. Compiles and tests pass. NOT checked by eye (fresh sandbox, no Xvfb this run).
Next: screenshot gallery, pause menu redesign, settings search page, boss bar + nametag tweaks, FPS target mode, benchmark.

## Session 2026-11-24 06:00
- Screenshot gallery (screen/ScreenshotsScreen): newest first list, preview with size, Open folder, Delete. Card under Utility on the Mods grid and button on the PvP page. Unit test for the file list. Compiles, tests pass. NOT checked by eye (no Xvfb this run).
Next: pause menu redesign, settings search page, boss bar + nametag tweaks, FPS target mode, benchmark.

## Session 2026-11-24 18:00
- PK pause menu (screen/PkPauseScreen): dimmed game, Back to game, Options, Advancements, Statistics, Open to LAN, PK Menu, Save and quit/Disconnect, plus a tools column (Waypoints, Screenshots, Chat tweaks, HUD editor). Swapped in through MinecraftClientMixin; "Classic pause menu" toggle in settings. Save/quit uses vanilla's own disconnect through GameMenuInvoker. Checked in a running 1.21.4 client at 1280x720 (auto GUI scale); layout shrinks to fit. Unit test for layout width.
Next: settings search page, boss bar + nametag tweaks, FPS target mode, benchmark.
