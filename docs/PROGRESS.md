# Progress log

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
