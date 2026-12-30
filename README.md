# StonePortal

[![Build](https://github.com/adenvt/StonePortal/actions/workflows/build.yml/badge.svg)](https://github.com/adenvt/StonePortal/actions/workflows/build.yml)

StonePortal adds paired stone-brick portals to Paper. Name two portal signs the same way and their frames light up; entering either portal takes you to its partner, even across worlds.

## Requirements

- Paper 26.4.1
- Java 25

## Installation

Download the latest `StonePortal-*.jar` from the project build artifacts or build it yourself, place it in the server's `plugins/` directory, then restart the server.

To build the plugin locally:

```bash
./gradlew clean build
```

The jar is created in `build/libs/`.

## Create a portal pair

![Illustration showing two matching StonePortal gates and the steps to pair them](docs/guide.webp)

1. Build a one-block-thick rectangular `stone_bricks` frame with all four corners. The interior must be empty. The full frame measures 4 blocks wide × 5 blocks tall at minimum, up to 23 × 23 blocks.
2. Attach a wall sign to the frame with `[Portal]` on its first line and a name on its second line:

   ```text
   [Portal]
   Home
   ```

3. Build a second frame and give it the same name. The pair lights up when both signs are registered.
4. Walk into either portal to travel to its partner. Travel has a short delay, configurable with `travel.enter-delay-ticks`.

The sign's first line turns blue when its text is valid. Blue does not mean the portal is paired or lit. A name can be used by exactly two portals.

## Features

- Portals can be paired across worlds.
- Players, mobs and vehicles can travel through a gate. Mob and leashed-mob travel can be configured.
- `/stoneportal wand` gives an operator a reusable frame-building wand.
- Breaking a portal sign or frame unregisters the gate and clears its interior.
- Portal pairs persist across server restarts.

## Commands

| Command | Description |
|---|---|
| `/stoneportal list` | List portal names and pair status |
| `/stoneportal info <name>` | Show portal locations |
| `/stoneportal reload` | Reload configuration and revalidate portals |
| `/stoneportal wand [on\|off]` | Enable or end wand mode |

`/sp` is an alias. Commands require `stoneportal.admin`.

## Permissions

| Permission | Default | Description |
|---|---|---|
| `stoneportal.use` | true | Travel through portals |
| `stoneportal.create` | true | Create portals with signs |
| `stoneportal.admin` | op | Use `/stoneportal` commands |
| `stoneportal.portal.<name>` | true | Access a named portal when per-gate permissions are enabled |

## Configuration and data

The plugin creates `config.yml` and `messages.yml` in `plugins/StonePortal/`. Configuration controls frame rules, travel, entity transport, permissions and protection. Use `/stoneportal reload` to apply changes.

Portal registrations are saved in `plugins/StonePortal/portals.yml` and restored after restart.

## Development

Run tests and build the plugin with:

```bash
./gradlew clean build
```

A local Paper test server can be started with `./gradlew runServer`; use `gradlew.bat` on Windows. The first run downloads Paper 26.4.1 and keeps server data in `run/`; the plugin jar is loaded automatically.

## License

StonePortal is licensed under the [MIT License](LICENSE).
