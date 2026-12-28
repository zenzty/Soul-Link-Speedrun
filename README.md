# Soul Link Speedrun

[![Build](https://img.shields.io/github/actions/workflow/status/zenzty/Soul-Link-Speedrun/build.yml?branch=main&label=build)](https://github.com/zenzty/Soul-Link-Speedrun/actions/workflows/build.yml)
[![Release](https://img.shields.io/github/v/release/zenzty/Soul-Link-Speedrun?label=release)](https://github.com/zenzty/Soul-Link-Speedrun/releases)
[![Modrinth](https://img.shields.io/modrinth/dt/KZMNviZI?logo=modrinth&label=modrinth&color=1bd96a)](https://modrinth.com/mod/soul-link-speedrun)
[![CurseForge](https://img.shields.io/curseforge/dt/1426428?logo=curseforge&label=curseforge&color=f16436)](https://www.curseforge.com/minecraft/mc-mods/soul-link-speedrun)
[![Discord](https://img.shields.io/badge/discord-join-5865f2?logo=discord&logoColor=white)](https://discord.gg/JAUa2DEHfp)
[![License](https://img.shields.io/github/license/zenzty/Soul-Link-Speedrun?label=license)](LICENSE)

A server-side Fabric mod for cooperative Minecraft speedruns. All players share a single pool of health, hunger, and saturation inside isolated run worlds, and any death ends the attempt for the whole team.

Players connecting to a server or LAN world do not need the mod installed on their client.

## Downloads

Download stable builds from [Modrinth](https://modrinth.com/mod/soul-link-speedrun), [CurseForge](https://www.curseforge.com/minecraft/mc-mods/soul-link-speedrun), or [GitHub Releases](https://github.com/zenzty/Soul-Link-Speedrun/releases). The mod is also available directly in the [Aternos](https://aternos.org/) mod list.

See [CHANGELOG.md](CHANGELOG.md) for release notes.

## Features

- **Shared stats:** Health, absorption hearts, hunger, and saturation stay synced across all runners.
- **One death, game over:** Any runner dying ends the run for everyone, with a chat button to start a fresh attempt.
- **Isolated persistent worlds:** Each run generates fresh Overworld, Nether, and End dimensions. Stopping the server pauses and saves the active run across restarts.
- **Live timer & late join:** Action-bar timer tracks every attempt until the Ender Dragon is defeated. Players who join mid-run sync automatically.
- **Chaos modifiers:** Shared Potions, Shared Jumping, Half-Heart Mode, Synced Inventory, Manhunt Mode, and next-run difficulty.

## Commands

| Command | Permission | Description |
| :--- | :--- | :--- |
| `/start` | Everyone | Start a new run with fresh worlds |
| `/reset` | Everyone | Restart the current run immediately |
| `/stoprun` | Operator | Stop the active run |
| `/runinfo` | Everyone | Show run state, timer, and shared stats |
| `/chaos` | Everyone | Configure game modes and next-run difficulty |
| `/settings` | Everyone | Open mod info, language switcher, and mod settings |

## Compatibility

| Minecraft | Java | Fabric Loader | Fabric API | Fantasy |
| :--- | :--- | :--- | :--- | :--- |
| `26.4` / `26.4.1` | `25+` | `>=0.20.1` | `>=0.169.4+26.4` | `0.8.5+26.4` (bundled) |
| `26.3` | `25+` | `>=0.19.5` | `>=0.160.7+26.3` | `0.8.4+26.3` (bundled) |
| `26.2` | `25+` | `>=0.19.3` | `>=0.152.1+26.2` | `0.8.2+26.2` (bundled) |
| `26.1` - `26.1.2` | `25+` | `>=0.19.3` | `>=0.145.1+26.1` | `0.8.0+26.1.2` (bundled) |

Older Minecraft versions are archived on [`legacy/1.21.11`](https://github.com/zenzty/Soul-Link-Speedrun/tree/legacy/1.21.11) and [`legacy/1.21.1`](https://github.com/zenzty/Soul-Link-Speedrun/tree/legacy/1.21.1) and are no longer maintained.

## Building

Requires **JDK 25**. Supported `26.x` versions are maintained on `main` via [Stonecutter](https://stonecutter.kikugie.dev/).

```sh
# Build all supported versions
./gradlew chiseledBuild

# Build a single Minecraft version
./gradlew chiseledBuild -Ptarget_versions=26.4

# Format code and run Checkstyle across all versions
./gradlew spotlessApply && ./gradlew chiseledCheck
```

## Contributing & Support

- Report bugs or suggest features on [GitHub Issues](https://github.com/zenzty/Soul-Link-Speedrun/issues) or in our [Discord](https://discord.gg/JAUa2DEHfp).
- Pull requests are welcome. Run `./gradlew spotlessApply` and `./gradlew chiseledCheck` before opening a PR.
- Help translate the mod by submitting a [translation](https://github.com/zenzty/Soul-Link-Speedrun/issues/new?template=translation.yml) using [`en_us.json`](src/main/resources/assets/soullink/lang/en_us.json).
- Support development on [Ko-fi](https://ko-fi.com/soullinkspeedrun).

## Credits & License

Created by [zenzty](https://github.com/zenzty). Uses [Fantasy](https://github.com/NucleoidMC/fantasy) by NucleoidMC for runtime world management.

Licensed under the [GNU General Public License v3.0](LICENSE). You are free to include this mod in Modrinth or CurseForge modpacks without asking for permission.
