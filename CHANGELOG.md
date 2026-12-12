# Changelog

All notable changes to xRTeleport are listed here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/): a big update adds `0.1.0`, a small fix adds `0.0.1`.

## [1.3.0] - 2026-12-12

### Added

- Full Folia support. The jar is marked `folia-supported: true`, so Folia loads it.
- A scheduler helper that runs entity work on the player's region, block work on the
  destination's region and background jobs on the async scheduler, and runs inline
  when the caller already owns the region.
- Platform line in `/xrtp debug` and at startup.
- A README section that explains the Folia threading model and its limits.

### Changed

- Warmups, costs, safe-landing scans and cross-region teleports now hop to the
  owning region on both Paper and Folia.

## [1.2.1] - 2026-12-12

### Changed

- The shadow jar merges bStats only, with an explicit dependency filter.
- bStats plugin id `36017` now ships in the default config, so metrics start on the
  first server start.

## [1.2.0] - 2026-12-12

### Added

- bStats integration, bundled and relocated inside the jar. It stays inactive until a
  plugin id is set in `integrations.bstats.plugin-id`.
- Three custom charts: `enabled_modules`, `notification_mode` and `warmup_seconds`.
- A README section that explains how to register the plugin and read the charts.

## [1.1.0] - 2026-12-12

### Added

- Multi-line usage cards for `/tpa`, `/tpahere`, `/tphere`, `/tp`, `/xrtp force` and
  `/xrtp clear` when they are sent without arguments, replacing the vanilla
  "Unknown or incomplete command" error.
- Clickable examples in the usage cards that fill the command in chat.
- A FAQ section and server-owner notes in the README.

## [1.0.0] - 2026-12-12

### Added

- Request system: `/tpa`, `/tpahere`, `/tpaccept`, `/tpadeny`, `/tpacancel`, `/tptoggle`, `/tpoffline`.
- Teleport commands: `/tphere`, `/tp`, `/tp <player> <target>`, `/back`.
- Admin commands: `/xrtp reload`, `/xrtp debug`, `/xrtp force`, `/xrteleport clear`.
- Native Paper dialogs for incoming requests and a request picker.
- Safe landing search after asynchronous chunk loading.
- Warmup with bossbar and actionbar, cancelled on move, damage or external teleport.
- Cooldowns, Vault costs and bypass permissions.
- Death and teleport history for `/back`, stored per player.
- Offline request delivery on the next login.
- MiniMessage messages everywhere, with sprites, player heads, clickable accept and deny.
- PlaceholderAPI expansion and a `<papi:...>` MiniMessage tag.
- Nine independent modules that can be switched off in `config.yml`.
