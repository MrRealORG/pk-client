# PK Client — supported Minecraft versions

PK Client ships **one jar per Minecraft version**. Every jar is compiled against the exact
Minecraft + Yarn + Fabric API triple it targets, so a jar never loads on a version it was
not built for (`fabric.mod.json` pins `"minecraft"` to the exact version). The version is
part of the jar name:

    pk-client-<mod version>-mc<minecraft version>.jar

Example: `pk-client-0.5.1-mc1.21.11.jar` = PK Client 0.5.1 for Minecraft 1.21.11.

## Build matrix (checked 2026-11-23)

| Minecraft | Yarn mappings      | Fabric API          | Status |
|-----------|--------------------|---------------------|--------|
| 1.21      | 1.21+build.9       | 0.102.0+1.21        | Built (0.5.1) |
| 1.21.1    | 1.21.1+build.3     | 0.116.18+1.21.1     | Built (0.5.1) — splash crash fixed |
| 1.21.2    | 1.21.2+build.1     | 0.106.1+1.21.2      | Built (0.5.1) |
| 1.21.3    | 1.21.3+build.2     | 0.114.1+1.21.3      | Built (0.5.1) |
| 1.21.4    | 1.21.4+build.8     | 0.119.4+1.21.4      | Primary, tested in game |
| 1.21.5    | 1.21.5+build.1     | 0.128.2+1.21.5      | Built (0.5.1) |
| 1.21.6    | 1.21.6+build.1     | 0.128.2+1.21.6      | Built (0.5.1) — colour filter/motion blur rest, see below |
| 1.21.7    | 1.21.7+build.8     | 0.129.0+1.21.7      | Built (0.5.1) — colour filter/motion blur rest |
| 1.21.8    | 1.21.8+build.1     | 0.136.1+1.21.8      | Built (0.5.1) — colour filter/motion blur rest |
| 1.21.9    | 1.21.9+build.1     | 0.134.1+1.21.9      | Built (0.5.1) — new input API port |
| 1.21.10   | 1.21.10+build.3    | 0.138.4+1.21.10     | Built (0.5.1) — new input API port |
| 1.21.11   | 1.21.11+build.6    | 0.141.6+1.21.11     | Built (0.5.1) — new input API port |
| 26.1-26.3 | — (no Yarn yet)    | 0.164-0.166+26.x    | **Not buildable**: FabricMC has not published Yarn mappings for the 26.x era. Fabric API builds exist, but a mod needs mappings to compile. When Yarn for 26.x lands, the port continues from the java129 family (26.x continues the same input/skin API era). |

`tools/build-multi.sh` prints the real result of each build; the table above is filled from
the 2026-11-23 runs (12/12 OK).

## What changed in 0.5.1

- **1.21 / 1.21.1 launch crash fixed.** `SplashOverlayMixin.pk$registerTextures` declared a
  `(TextureManager, CallbackInfo)` handler while `SplashOverlay.init` takes
  `(MinecraftClient)` on 1.21/1.21.1 and `(TextureManager)` on 1.21.2+ — Fabric threw
  `InvalidInjectionException: Invalid descriptor` and killed the game before the title
  screen. The handler is parameter-less now (the texture manager is looked up at runtime),
  so one mixin matches every version. This was the crash in the user's TLauncher log —
  note the same log also shows a second, unrelated blocker: TLSkinCape (`tl_skin_cape_*`)
  declares `breaks` against entityculling / notenoughanimations / skinlayers3d / transition
  / trender and Fabric refuses to start while both are installed. Delete the
  `tl_skin_cape` jar (PK Client's skin changer + 3d Skin Layers cover it).
- **1.21.9-1.21.11 support** (the `java129` family): `Screen.keyPressed(KeyInput)`,
  `mouseClicked(Click, boolean)` / `mouseDragged` / `mouseReleased(Click)`,
  `PressableWidget.renderWidget` made final (widgets now extend `ClickableWidget` and
  override `onPress` → `onClick(Click, boolean)`), `KeyBinding.Category(Identifier)`
  categories, `Style.withFont(StyleSpriteSource.Font)`, `PositionedSoundInstance.ui` → the
  plain constructor, `GameOptions.getGraphicsMode()` → `getPreset()` (1.21.11) with the
  1.21.9/1.21.10 spelling kept in the `java1299x` family, `MultiplayerServerListPinger.add`
  + `NetworkingBackend`, authlib 7's `Session` move, `KeyBinding.getTranslationKey` →
  `getId`.
- **Family layout refreshed**: the 14 files that need the old API on 1.21.0-1.21.8 moved
  from `src/main/java` into `src/main/java-legacy-screens` (single copy instead of four),
  1.21.11-only twins live in `java12911`, 1.21.9/1.21.10 twins in `java1299x`.
- PK Menu visuals page: fixed a pre-existing `hitLabels[hi]` array-index typo that made the
  current zip source unbuildable as-is.

## 1.21.6+ notes

- On 1.21.6+ the colour filter and motion blur **rest** for now: Minecraft replaced
  per-frame post-effect uniforms with static json pipelines + frame graphs, so those two
  effects need a full RenderPipeline rewrite. Everything else (HUD, PK Menu, mods, bridge,
  toasts, chat faces) is identical. On 1.21.0-1.21.5 they work fully.

## Build all versions yourself

```bash
./tools/build-multi.sh            # every version in the matrix
./tools/build-multi.sh 1.21.11    # one version
```

Successful jars land in `build/multi/`. Yarn mappings and Fabric API versions come from the
table at the top of `tools/build-multi.sh`.
