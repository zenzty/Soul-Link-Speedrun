# Changelog

## [1.6.1] - 2026-12-29

### Fixed

- Fixed the run timer not starting in multiplayer when another player moves before the first player.

## [1.6.0] - 2026-12-28

### Added

- Added multi-language support with automatic per-player language detection and a language switcher in `/settings`.

### Fixed

- Fixed spectator clicks in Soul Link menus running off the main server thread.

## [1.5.6] - 2026-12-21

### Fixed

- Fixed End gateways spawned after defeating the Ender Dragon in the run End failing to teleport players or ender pearls.

## [1.5.5] - 2026-12-21

### Fixed

- Fixed phantoms, pillager patrols, village cats, zombie sieges, and wandering traders never spawning in run overworlds.
- Fixed Totems of Undying duplicating in Synced Inventory mode when used.
- Fixed Nether portals lighting and teleporting players out of the run from the run End.
- Fixed the End exit portal dropping players near `0, 0` instead of their bed, respawn anchor, or the run's spawn.

## [1.5.4] - 2026-12-20

### Fixed

- Fixed Golden Apple absorption hearts not syncing to teammates when Shared Potions is disabled.
- Fixed eating food occasionally reverting hunger or saturation right after eating.
- Fixed queued `/chaos` difficulty changes not applying to pre-generated pooled worlds on the next run.

## [1.5.3] - 2026-12-20

### Fixed

- Fixed clocks and compasses spinning randomly in temporary overworlds.

## [1.5.2] - 2026-12-19

### Fixed

- Fixed mining progress resetting in Synced Inventory mode when another player damages a shared tool (#57).

## [1.5.1+26.4] - 2026-12-17

### Fixed

- Fixed natural heart regeneration not syncing in Minecraft `26.4`.

## [1.5.0] - 2026-12-14

### Added

- **Persistent runs:** Promoted from beta to stable across Minecraft `26.1`, `26.2`, `26.3`, and `26.4`. Stopping the server now pauses and saves active runs (world dimensions, timer, shared health/hunger, inventories, Manhunt roles, and queued `/chaos` settings) and restores them when the server starts again (contributed by @NGeri244 / Ablak).
- Support for **Minecraft 26.4** (Fabric Loader `>=0.20.1`, Fabric API `>=0.169.4+26.4`, Fantasy `0.8.5+26.4`).

### Fixed

- Fixed a shutdown crash when stopping the server while the next background run world was still searching for spawn.
- Tightened Minecraft version range metadata and isolated settings across singleplayer worlds.
