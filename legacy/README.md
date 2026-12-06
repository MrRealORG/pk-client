# PK Client for Minecraft 1.8.9 (Legacy Fabric)

> **OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.**

A separate Gradle build. It does not touch the 1.21.4 build in the repo root.

| | |
|---|---|
| Loader | Legacy Fabric Loader 0.20.1 (`net.fabricmc:fabric-loader`, intermediary `net.legacyfabric:intermediary:1.8.9`) |
| Mappings | Legacy Yarn `1.8.9+build.604` |
| Gradle plugins | `net.fabricmc.fabric-loom-remap` 1.16.3 + `legacy-looming` 1.16.1, Gradle 9.6.1 wrapper |
| Java | Gradle runs on 17+ (CI: 21); the mod is compiled with `--release 8` (class version 52) and runs on Java 8 |
| Runtime deps | **Legacy Fabric Loader only.** Legacy Fabric API is not needed |
| Mod id | `pk-client` (same id as the 1.21 jar; only one is ever installed per instance) |

Versions checked 2026-12-06 on meta.legacyfabric.net and maven.legacyfabric.net.

## Build

```bash
cd legacy
./gradlew build          # jar: legacy/build/libs/pk-client-<ver>-mc1.8.9.jar (same asset naming as the 1.21 jars, so the launcher can pick it from a release)
```

CI: the `build-legacy` job in `.github/workflows/main.yml` uploads the jar as artifact `pk-client-legacy-1.8.9-jar`.

## What is in it

- **PK Menu** (Right Shift, or the "PK" button on the title/pause screen): categories, search, tile grid with animated switches,
  favourites (Shift-click), per-module settings page, keyboard navigation, eased open, smooth scrolling.
- **HUD** (premium cards or classic text, indigo accent, no gradient text) + **drag editor** (snap to edges/centre, scroll to resize,
  right-click to hide): FPS, CPS, ping, keystrokes (with CPS), armor + held item, potions, coordinates, direction, clock, combo,
  reach display (read-only), speed, server address, memory, sprint/sneak status.
- **Modules**: crosshair editor, zoom (hold C, scroll to zoom more, smooth), fullbright (lightmap only, options file untouched),
  toggle sprint / sneak, block outline, hit colour, low fire, scoreboard (hide / hide red numbers / size), chat tweaks
  (timestamps, stack repeats, no background), Auto GG (one chat line, 15 s cooldown), waypoints + death waypoint (beam + tag),
  FPS boost (clouds, shadows, particles, fast graphics; restores your values), menu blur (PK's own two-pass shader, fallback dim),
  motion blur (off by default), PK Colours (accent, follow launcher theme, reduce motion).
- **Freelook** (hold Left Alt): server-safe, off on servers unless "Allow on servers" is turned on.
- **Cosmetics**: the same 10 original code-built pieces as 1.21 (Top Hat, Frost Crown, Cat Ears, Headphones, Halo, Scarf,
  Backpack, Voxel Wings, Orbit, Cube Buddy). No capes.
- **Launcher bridge**: same protocol as `docs/BRIDGE.md` (protocol 2, loopback WebSocket, `-Dpk.bridge.port/-Dpk.bridge.token`),
  written for Java 8 (own RFC 6455 client, no `java.net.http`). Skins (PNG files from `.minecraft/pk-skins/`), account switch,
  theme accent, PK profile, `client.settings` sync (same module ids as 1.21), `game.status`, `pk.players` cosmetics.
- Key bindings are in Options > Controls under "PK Client".

No cheats: no X-ray, auto-totem, autoclicker, reach change or ESP.

## Tests

`./gradlew test`: protocol, settings sync, WebSocket framing, a full loopback bridge handshake against an in-test launcher,
modules, cosmetics, Auto GG, CPS, compass, config. A Knot pre-launch audit (run locally, not committed) loaded every mixin target
class with `defaultRequire = 1` and all mixins applied.
