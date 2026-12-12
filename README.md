# xRTeleport

A modular teleportation suite for Paper 1.21.x, built around modern Paper APIs: Brigadier, Adventure, native dialogs, the entity scheduler, and asynchronous chunk loading.

[![Build](https://github.com/SirXradar/xRTeleport/actions/workflows/build.yml/badge.svg)](https://github.com/SirXradar/xRTeleport/actions/workflows/build.yml)
[![Release](https://img.shields.io/github/v/release/SirXradar/xRTeleport?style=flat-square&label=release)](https://github.com/SirXradar/xRTeleport/releases/latest)
![Paper](https://img.shields.io/badge/Paper-1.21.x-2f6fed?style=flat-square)
![Java](https://img.shields.io/badge/Java-25-f89820?style=flat-square)
![License](https://img.shields.io/badge/License-MIT-22c55e?style=flat-square)

**[Download the latest release](https://github.com/SirXradar/xRTeleport/releases/latest)** · **[Report an issue](https://github.com/SirXradar/xRTeleport/issues)**

---

## Why another teleport plugin

Most teleport plugins stop at `/tpa` and a warmup bar. xRTeleport treats teleportation as a small domain of its own: every move runs through one coordinator that applies world policy, cooldowns, Vault costs, a real safe-landing search, warmups and history recording. Optional features are isolated modules, not branches inside command classes.

- **Every teleport is centralised.** Requests, `/back`, `/tphere`, `/tp` and admin force-teleports share the same pipeline.
- **No synchronous chunk loads.** A safe destination is resolved after the surrounding chunks load asynchronously.
- **Warmups are entity-scheduled.** Countdowns tick with the player's scheduler, cancel on movement, damage or external teleports.
- **Player data is crash-safe.** One YAML file per UUID, serialised writes per player, temporary file plus atomic move.
- **The UI is data, not code.** Every string is MiniMessage in `messages.yml`; effects are config profiles.

---

## Features

| Area | What you get |
| --- | --- |
| Requests | `/tpa`, `/tpahere`, multiple pending requests, configurable expiry, cooldowns, limits, per-player toggle, offline delivery, cancel |
| Dialogs | Native Paper dialogs for incoming requests and a multi-action picker when several requests are waiting |
| Teleporting | Safe-landing search, warmup with bossbar/actionbar, cooldown buckets, Vault costs, cross-world rules, blocked worlds |
| Back | Death locations, teleport history, configurable depth, optional consume-on-use, persistent across restarts |
| Admin | Reload, diagnostics, force-teleport, request/history clearing |
| Integrations | PlaceholderAPI expansion, custom `<papi:...>` MiniMessage tag, Vault economy bridge |
| Presentation | Gradients, sprites, player heads, clickable accept/deny, sounds, particles and optional titles |

### Modules

Each entry in the `modules` section of `config.yml` can be switched off independently:

`requests`, `back`, `warmup`, `cooldown`, `economy`, `effects`, `dialogs`, `placeholders`, `safety`

A disabled module does not register its commands and its service degrades to a no-op. Module changes require a restart because the Brigadier tree is built during enable; `/xrtp reload` refreshes settings, messages, effects and scheduling.

---

## Commands

| Command | Description | Permission |
| --- | --- | --- |
| `/tpa <player>` | Request to teleport to a player | `xrteleport.tpa` |
| `/tpahere <player>` | Ask a player to teleport to you | `xrteleport.tpahere` |
| `/tpaccept [player]` | Accept a request, or open the request picker | `xrteleport.tpaccept` |
| `/tpadeny [player]` | Deny a request | `xrteleport.tpadeny` |
| `/tptoggle` | Toggle incoming requests | `xrteleport.tptoggle` |
| `/tpoffline` | Toggle receiving requests while offline | `xrteleport.tpoffline` |
| `/tpacancel [player]` | Cancel requests you sent | `xrteleport.tpacancel` |
| `/back` | Return to your previous location | `xrteleport.back` |
| `/tphere <player>` | Teleport a player to you | `xrteleport.tphere` |
| `/tp <player>` | Teleport yourself to a player | `xrteleport.tp` |
| `/tp <player> <target>` | Teleport one player to another | `xrteleport.tp.others` |
| `/xrtp reload` | Reload configuration and messages | `xrteleport.admin.reload` |
| `/xrtp debug` | Print runtime diagnostics | `xrteleport.admin.debug` |
| `/xrtp force <player> <target>` | Admin force-teleport | `xrteleport.admin.force` |
| `/xrteleport clear <player> [requests\|back\|all]` | Clear state | `xrteleport.admin.clear` |

Aliases: `/tpyes` → `/tpaccept`, `/tpno` → `/tpadeny`, `/xrteleport` → `/xrtp`.

> **Vanilla override:** Plugin commands intentionally take precedence over vanilla commands, so `/tp` follows the table above. Use `/minecraft:tp` when you need coordinate teleporting from the console or command blocks.

### Bypass permissions

`xrteleport.bypass.cooldown`, `.warmup`, `.cost`, `.safety`, `.toggle`, `.limit`

All permissions, including defaults and the `xrteleport.*` parent, are declared in `paper-plugin.yml`.

---

## Installation

1. Drop `xRTeleport-<version>.jar` into `plugins/`.
2. Start Paper 1.21.x with Java 25.
3. Edit `plugins/xRTeleport/config.yml` and `messages.yml`.
4. Run `/xrtp reload` for message/effect changes, or restart after changing modules.

Optional: install **Vault** with an economy provider for costs and **PlaceholderAPI** for placeholders. Both are soft dependencies; the plugin runs without them.

### Build

```bash
./gradlew build
```

The jar is written to `build/libs/xRTeleport-<version>.jar`. No external libraries are bundled, so there is nothing to relocate.

---

## Configuration

`config.yml` is grouped by concern, not by implementation detail:

```yaml
requests:
  expiry-seconds: 60
  offline-expiry-seconds: 900
  notification: CHAT          # CHAT | DIALOG | BOTH | NONE
  cross-world: true

teleport:
  blocked-worlds: []
  warmup:
    seconds: 5
    cancel-on-move: true
    move-tolerance: 0.35
  cooldowns:
    request: 15
    back: 30
  safety:
    radius: 6
    allow-unsafe-fallback: false
  economy:
    costs:
      tpa: 25.0

dialogs:
  incoming-request: true
  request-picker: true
```

Effects are fully optional profiles. Any omitted field is simply skipped:

```yaml
effects:
  teleport-success:
    sound: "entity.enderman.teleport"
    volume: 0.7
    pitch: 1.15
    particle: "PORTAL"
    particle-count: 28
    # title: "<gradient:#A78BFA:#22D3EE><bold>Teleported</bold></gradient>"
    # subtitle: "<gray><target></gray>"
```

### Messaging

Messages are MiniMessage and support gradients, rainbow, hover/click, keybinds, custom fonts, sprites, player heads and PlaceholderAPI:

```yaml
request:
  received-tpa: |-
    <gradient:#A78BFA:#22D3EE><bold>Request</bold></gradient>
    <sprite:items:item/ender_pearl> <white><sender></white> wants to teleport to you.
    <click:run_command:'/tpaccept'><green>[Accept]</green></click>
```

Available contextual tags include `<player>`, `<target>`, `<sender>`, `<seconds>`, `<amount>`, `<count>` and `<world>`. PlaceholderAPI values are exposed directly as `<papi:player_name>` through a custom `TagResolver`.

### Placeholders

`%xrteleport_version%`, `%xrteleport_requests%`, `%xrteleport_back%`, `%xrteleport_back_available%`,
`%xrteleport_toggle%`, `%xrteleport_offline%`, `%xrteleport_warming%`,
`%xrteleport_cooldown_request%`, `%xrteleport_cooldown_back%`, `%xrteleport_cooldown_tp%`

---

## Architecture

```
com.sirxradar.xrteleport
├── xRTeleprt                 plugin lifecycle only
├── PluginServices            composition root
├── command/                  Brigadier command tree
├── config/                   typed settings + message rendering
├── data/                     player state, back points, YAML store
├── integration/              Vault bridge, PAPI expansion and tag
├── listener/                 lifecycle, death and warmup listeners
├── module/                   XrModule contract + lifecycle manager
├── service/                  teleport, requests, dialogs, effects, safety…
└── util/                     permissions and small value helpers
```

The flow for every teleport:

```
command → TeleportCoordinator → SafetyService.prepare (async chunks)
                              → WarmupService (entity scheduler)
                              → EconomyService (Vault)
                              → TeleportService.teleportAsync
                              → BackService.record + EffectsService
```

Design notes:

- **Single writer for the platform call.** Only `TeleportService` calls `teleportAsync`; policy lives in the coordinator. Adding a new destination source does not duplicate checks.
- **Future-based outcomes.** The coordinator returns `CompletableFuture<Boolean>`, allowing `/tphere` and admin commands to notify the operator only after a real success.
- **Bounded, serialised persistence.** Saves snapshot player state before going async, chain per UUID, and write through a temporary file with an atomic move.
- **Request buckets.** Requests are stored per receiver in insertion order, which makes "accept latest", named accepts, multiple pending requests and dialog pickers trivial.
- **Dialogs use local callbacks.** No global custom-click listener or registry bootstrap is required; callbacks re-check the live request before mutating state.

---

## Verified behaviour

Tested on Paper **1.21.11** (build 132) with Java 25, including a two-client headless integration run covering:

- `/tpa` → accept → warmup → teleport
- `/tpahere` → accept → teleport
- `/back` returning to the exact original position
- request toggle blocking a request
- offline request delivery after reconnect and acceptance
- native dialog notification delivery
- no phantom economy charges when Vault is absent

There is no automated test suite in the repository; the above was exercised against a real server.

---

## Versioning and releases

The version lives in two places and both must change together:

- `version = "1.0.0"` in `build.gradle.kts`
- the entry at the top of `CHANGELOG.md`

Rules:

| Change | Example | New version |
| --- | --- | --- |
| Big update: new feature, new command, behaviour change | `1.0.0` | `1.1.0` |
| Small update: bug fix, message or config tweak | `1.0.0` | `1.0.1` |
| Breaking change or full rewrite | `1.4.2` | `2.0.0` |

Every release gets a git tag `v<version>` and a GitHub release with the built jar and its SHA-256 file.

### Make a release

Use the helper script, which bumps the version, builds, commits, tags, pushes and publishes the release in one step:

```bash
./scripts/release.sh minor   # big update: 1.0.0 -> 1.1.0
./scripts/release.sh patch   # small update: 1.0.0 -> 1.0.1
```

Delete a release and its tag when it is wrong:

```bash
gh release delete v1.0.1 --yes --cleanup-tag
```

---

## License

MIT © 2026 SirXradar. See [LICENSE](LICENSE).
