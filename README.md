# xRTeleport — Minecraft Teleport Plugin for Paper 1.21.x (TPA, /back, /tphere)

**xRTeleport is a free, open-source teleport plugin for Minecraft Java servers.**
It adds `/tpa`, `/tpahere`, `/tpaccept`, `/tpadeny`, `/tphere`, `/tp` and `/back` to a
**Paper 1.21.x** server, with safe landings, warmups, cooldowns, Vault costs, native
dialogs and MiniMessage messages. It is a drop-in replacement for a TPA plugin and
works on survival, SMP, skyblock and hub servers.

**[Folia support is built in](#folia-support).** Every player, block and async task
runs on the scheduler Folia requires, including cross-region teleports.

[![Build](https://github.com/SirXradar/xRTeleport/actions/workflows/build.yml/badge.svg)](https://github.com/SirXradar/xRTeleport/actions/workflows/build.yml)
[![Release](https://img.shields.io/github/v/release/SirXradar/xRTeleport?style=flat-square&label=release)](https://github.com/SirXradar/xRTeleport/releases/latest)
[![Folia Supported](https://img.shields.io/badge/Folia-Supported-5B5EA6?logo=papermc&logoColor=white)](#folia-support)
[![Software](https://img.shields.io/badge/Supports-Paper%20%7C%20Purpur%20%7C%20Folia-blue)](#folia-support)
![Paper](https://img.shields.io/badge/Paper-1.21.x-2f6fed?style=flat-square)
![Java](https://img.shields.io/badge/Java-25-f89820?style=flat-square)
![License](https://img.shields.io/badge/License-MIT-22c55e?style=flat-square)

**[Download the latest release](https://github.com/SirXradar/xRTeleport/releases/latest)** · **[Report an issue](https://github.com/SirXradar/xRTeleport/issues)**

| | |
| --- | --- |
| Minecraft | Java Edition 1.21.x (tested on 1.21.11) |
| Server software | Paper, Folia, and forks that keep the Paper API |
| Java | 25 |
| Commands | 15, plus two aliases |
| Modules | 9, each switchable |
| Optional plugins | Vault, PlaceholderAPI |
| Metrics | bStats (off until a plugin id is set) |
| License | MIT |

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

The jar is written to `build/libs/xRTeleport-<version>.jar`. The only bundled library is bStats, and its packages are relocated into `com.sirxradar.xrteleport.lib` so they never clash with another plugin.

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

Tested on Paper **1.21.11** (build 132) and Folia **1.21.11** (build 14) with Java 25,
using two headless clients on each server:

- `/tpa` → accept → warmup → teleport
- `/tpahere` → accept → teleport
- `/back` returning to the exact original position
- request toggle blocking a request
- offline request delivery after reconnect and acceptance
- native dialog notification delivery
- no phantom economy charges when Vault is absent
- **Folia cross-region teleport:** the two players stood 666 blocks apart, in two
  different regions, and `/tpa` moved the travelling player to the other region

There is no automated test suite in the repository; the above was exercised against
real servers.

---

## Folia support

Folia runs the world on independent region threads instead of one main thread.
xRTeleport is marked `folia-supported: true` and never touches state from the
wrong thread:

- **Entity work follows the player.** Warmups, cooldowns, costs, messages and the
  teleport call run on the region that owns the travelling player.
- **Block work follows the location.** The safe-landing scan runs on the region
  that owns the destination, after its chunks load asynchronously.
- **Cross-region teleports use `teleportAsync`.** Moving a player between two
  regions is a normal platform call, not a thread hop plus a raw teleport.
- **Background jobs use the async scheduler.** Player data files and autosave never
  block a region thread.
- **The expiry loop runs on the global region scheduler.** Request timeouts need no
  world state.

`/xrtp debug` shows `platform → Folia (regionised threading)` when the plugin runs
on Folia, and `Paper` otherwise.

Limits on Folia:

- Vault and PlaceholderAPI must themselves support Folia. If they do not, the
  matching module logs that it is inactive and the rest keeps working.
- Commands that read another player are executed on that player's region, so a
  very busy region can add up to a tick before its player moves.
- Folia refuses to load plugins that are not marked for it, which is why the jar
  ships with the flag already set.

---

## For Minecraft server owners

- **Install in under a minute.** Put the jar in `plugins/` and start the server. The default config works on its own.
- **Players can use it at once.** Every player command is allowed by default, so no permission setup is needed; op-only commands stay locked.
- **No build step and no extra libraries.** The jar is ready to upload to a panel or a hosting provider.
- **One jar per network node.** Install it on each Paper or Folia server. Player data is per server and stored in `plugins/xRTeleport/playerdata/`.
- **Safe defaults.** Lava, void, suffocation and blocked worlds are handled before a player moves.
- **Easy to rebrand.** Every message, colour, sound and particle lives in `messages.yml` and `config.yml`.

### Works well with

LuckPerms (permissions), Vault and any economy provider, PlaceholderAPI, TAB and
scoreboard plugins, and any world or region plugin. If another plugin already owns
`/tp`, decide which one should keep it and disable the other.

---

## FAQ

**Is xRTeleport free?**
Yes. It is open source under the MIT license and free for private and commercial servers.

**Does it work on Folia?**
Yes. The jar is marked `folia-supported: true` and every player, block and async task
runs on the scheduler Folia requires. Cross-region teleports were tested on a real
Folia 1.21.11 server.

**Does it work on Spigot or only on Paper?**
It targets Paper 1.21.x. Paper forks that keep the Paper API work too. Spigot does not
have the dialog, Brigadier or scheduler APIs this plugin uses.

**How do I add TPA to my Minecraft server?**
Download `xRTeleport-<version>.jar`, drop it into the server `plugins/` folder, and
restart. Players can then use `/tpa <player>` and `/tpaccept`.

**Do players need permissions?**
No. Player commands are allowed by default. Use LuckPerms only when you want to limit
specific commands or grant admin tools.

**Why does `/tp` not accept coordinates?**
The plugin takes the name to give short, readable arguments. Use `/minecraft:tp` for
coordinate teleports from the console or command blocks.

**Can players receive requests while offline?**
Yes, with `/tpoffline` enabled. The request is stored and delivered on the next login.

**Does it support a teleport cost?**
Yes, through Vault. Without Vault the cost is skipped and nothing is charged.

**Can I change every message?**
Yes. Messages are MiniMessage, so gradients, hover text, click actions, fonts, sprites
and player heads all work.

---

## Metrics and charts (bStats)

xRTeleport bundles [bStats](https://bstats.org), the standard statistics service for
Minecraft plugins. It sends anonymous totals only: server count, player count, server
software, Java version, country and the charts below. No names, UUIDs, IPs or chats.

**Default charts** appear on the plugin page as soon as servers report: servers, players,
software, Java version and countries. There is nothing to code for these.

**Custom charts** built into the jar:

| Chart id | Type | Values |
| --- | --- | --- |
| `enabled_modules` | Advanced pie | Which modules each server keeps on |
| `notification_mode` | Simple pie | `CHAT`, `DIALOG`, `BOTH`, `NONE` |
| `warmup_seconds` | Simple pie | `disabled`, `1-3s`, `4-6s`, `7s+` |

### Turn it on

The released jar already carries this plugin's id (`36017`, from
[bstats.org](https://bstats.org)), so it reports as soon as a server starts. Nothing
else is needed.

For a fork or a new plugin id:

1. Sign in at [bstats.org](https://bstats.org) with GitHub.
2. Choose **Add Plugin**, enter the name and the GitHub repository, and save.
3. Copy the numeric **plugin id** from the page URL or the plugin settings.
4. Put it in `config.yml`:

```yaml
integrations:
  bstats:
    enabled: true
    plugin-id: 36017   # replace with your own id
```

5. Restart the server. The log prints `bStats enabled with plugin id 36017.`
6. Open the plugin page after an hour. The charts fill in as servers send data.

`plugin-id: 0` turns sending off and keeps a fork from reporting into the original page.

Server owners can switch off all bStats plugins at once in `plugins/bStats/config.yml`,
or only this one with `integrations.bstats.enabled: false`. A plugin-id change needs a
restart, because the charts are registered once at enable.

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

## Live metrics

[![bStats chart for xRTeleport](https://bstats.org/signatures/bukkit/xRTeleport.svg)](https://bstats.org/plugin/bukkit/xRTeleport)

Servers, players and versions reported by servers that keep bStats on. The chart
updates about once a day, and the full breakdown is on the
[bStats page](https://bstats.org/plugin/bukkit/xRTeleport).

---

## License

MIT © 2026 SirXradar. See [LICENSE](LICENSE).
