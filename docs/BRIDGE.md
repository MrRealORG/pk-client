# PK Launcher ↔ PK Client bridge

PK Launcher starts the game with:

```
-Dpk.bridge.port=<port> -Dpk.bridge.token=<one-time token>
```

(or the environment variables `PK_BRIDGE_PORT` / `PK_BRIDGE_TOKEN`). The launcher listens on
`ws://127.0.0.1:<port>/pk-client`, accepts only loopback connections, and checks the token, which PK Client sends
three ways: the `token` query parameter, the `X-PK-Token` header, and the first `hello` message.

Every message is a JSON object with a string `type`. Unknown types are ignored on both sides, so either side can
be newer than the other. Messages over 1 MB are dropped.

## Client → launcher

| type | when | body |
|---|---|---|
| `hello` | on connect | `token`, `client: "pk-client"`, `version`, `minecraft` |
| `theme.get` | on connect | — |
| `news.list` | on connect | — |
| `quickjoin.list` | on connect | — |
| `skin.get` | on connect | — |
| `coins.get` | on connect | — |

## Launcher → client

| type | body | effect |
|---|---|---|
| `theme` / `theme.changed` | `tokens: {accent, background, panel, text, muted}` as `#RRGGBB`, optional `reduceMotion` | Recolours every PK screen live (unless the player turned sync off or picked their own colours) |
| `news.list` | `items: [{title, date}]` (max 10 used) | PK News lobby card |
| `quickjoin.list` | `servers: [{name, address}]` (max 8 used) | Quick Join lobby card, pinged live by the game |
| `coins` / `coins.changed` | `balance` (whole number ≥ 0) | PK Coins chip in the lobby and PK Menu |
| `skin` | `png` (base64 PNG, 64×64 or 64×32), `slim`, `name` | Lobby hero and Skins page show the launcher's skin |

Planned (spec §15/§19): `instance.info`, `content.changed`, `install.request`, `install.progress`, `account.list`,
`account.session`, `account.add`, `skin.apply`, `game.status`, `restart.request`, `crash.report`.

When the bridge drops, PK Client reconnects with backoff (2 s doubling to 30 s) and falls back to its own colours.
Without the launcher, everything still works and launcher-only features say "Open PK Launcher to use this."
