# StonePortal

[![Build](https://github.com/adenvt/StonePortal/actions/workflows/build.yml/badge.svg)](https://github.com/adenvt/StonePortal/actions/workflows/build.yml)

A Paper plugin that adds paired stone brick portals. Build two identical frames, put a
`[Portal]` sign with the same name on both, and the pair lights up like a Nether portal but
travels to its partner instead of the Nether.

## Requirements

- Paper 26.3 (current supported Paper release; `api-version: '26.3'`)
- Java 25

## Build

```bash
mvn clean package
```

The jar lands in `target/StonePortal-1.0.0.jar`. Drop it into `plugins/` and restart.

## Dev server

For in-game testing the helper scripts build the plugin, download Paper into `run/`, copy the jar
into `run/plugins/` and start the server with `online-mode=false` and `spawn-protection=0`.

```bash
./scripts/start.sh              # build, then start
./scripts/start.sh --no-build   # start the jar already in target/
./scripts/start.sh --clean      # wipe run/world* and run/plugins/StonePortal first
./scripts/start.sh --memory=4G --version=26.3
```

Windows: `scripts\start.bat` with the same flags. Join `localhost`, switch to creative and
build two frames; the console also accepts `stoneportal list`.

### Docker

If you would rather not install a JDK or Maven at all, `--docker` compiles the plugin in a Maven
container and runs the server through `compose.yaml`, keeping the world and plugin data in
`run-docker/`:

```bash
./scripts/start.sh --docker               # same flags: --no-build, --clean, --version, --memory
```

Only Docker is required; nothing is built or run on the host.

Or run compose directly once the jar has been placed in `run-docker/plugins/`:

```bash
mvn clean package
mkdir -p run-docker/plugins && cp target/StonePortal-*.jar run-docker/plugins/
docker compose up
```

Detached usage: `docker compose up -d`, then `docker compose exec stoneportal rcon-cli "stoneportal list"`.
Override the version, memory or port with `MC_VERSION`, `MC_MEMORY` and `SERVER_PORT` environment
variables.

## Building a portal

1. Build a rectangular `stone_bricks` frame, one block thick, with a full ring including the
   corners. The interior can be 2–21 blocks wide and 3–21 blocks tall, and must be empty.
2. Put a wall sign on any frame block and write:

   ```
   [Portal]
   Home
   ```

   The first line turns blue as soon as the text is valid.
3. Build the second frame somewhere else (another world works too) and give it a sign with the
   same name.

Nothing appears until **both** halves exist. Once the second sign is written, both portals light
up with the Nether portal sound. Walking into either one teleports you to the other after a short wait
(`travel.enter-delay-ticks`, 80 ticks by default); walking back returns you. You come out on the side the partner's sign is mounted on, facing away from
the frame, so you step forward out of the portal instead of back into it.

### Mobs, leads and boats

A gate carries more than players. Mobs, animals and vehicles that step into the portal block arrive at its
partner (`portal.allow-entities`, on by default). Three ways to move a mob:

- **On foot** — it walks into the gate by itself.
- **On a lead** — walk through while holding it; the mob is moved with you and the lead is re-attached
  (`portal.allow-carry-leashed`, on by default).
- **In a boat** — ride the boat/minecart through, or send it through on its own. A boat keeps its
  passenger, and a leashed mob sitting in a boat travels together with the boat.

Riding a boat through a gate still respects per-gate permissions and the travel cost: the player inside
the unit is checked, not the boat.

A name is always shared by exactly two portals. A third sign using an existing name is refused
with a `name-full` message.

### Sign colours

| Situation | Line 0 | Portal |
|---|---|---|
| Not a portal sign | unchanged | not created |
| Valid text, no complete frame | blue | not created, sign remembered and retried when the frame is finished |
| Registered, waiting for the partner | blue | not lit |
| Registered, partner present | blue | lit |
| Name already has two portals | blue | refused |

Blue only means "the sign text is valid" — it does not mean the portal is open.

### Wand

`/stoneportal wand` hands an op a stone brick that builds the frame for them. Place it where the
frame's bottom centre should be, looking the way you want the portal to face: a 5x5 frame with
a 3x3 interior is built instantly, its inside cleared, and a wall sign appears centred on the
top with `[Portal]` already written. Blocks in the way of the ring or sign are removed (no drops)
so the wand always fits; set `wand.clear-blocks: false` to refuse instead. Space claimed by an
existing portal is never overwritten. Adding the name on line 2 registers it like any other sign.

The sign stays plain until a name is written, so blue keeps its usual meaning. The wand is never
used up; `/stoneportal wand off` takes it back out of your inventory and leaves built frames alone.
Dropping the wand works the same way: the drop is cancelled and every wand is removed.
Left-clicking behaves like a creative pickaxe: the targeted block is removed instantly with no
drops. Aimed at a portal it clears the whole gate instead — ring, interior and sign — and the
partner goes dark; this also works on a frame that has no name yet, which is detected from its
shape and removed in one hit.

## Removing a portal

Break the sign, or any block of its frame. The portal is unregistered, its interior is cleared,
and the partner goes dark until a new second gate with the same name is built.

## Commands

| Command | Description |
|---|---|
| `/stoneportal list` | Names and portals, with their status |
| `/stoneportal info <name>` | Coordinates and sign position for one name |
| `/stoneportal reload` | Reload `config.yml` / `messages.yml` and revalidate portals |
| `/stoneportal wand [on\|off]` | Give yourself the frame wand, or end wand mode |

Alias: `/sp`. Requires `stoneportal.admin`.

## Permissions

| Node | Default | Meaning |
|---|---|---|
| `stoneportal.use` | true | Travel through portals |
| `stoneportal.create` | true | Create portals with signs |
| `stoneportal.admin` | op | Use `/stoneportal` |
| `stoneportal.portal.<name>` | true | Per-gate access, registered automatically per portal name |
| `stoneportal.cost.bypass` | op | Reserved for the phase 2 economy provider |

With `access.per-gate-node: true`, negating `stoneportal.portal.home` for a player or group blocks
that gate only.

The travel cost is charged **per traveller**: the player plus every living mob he brings through, so
`economy.cost-per-travel: 10` with two cows in tow costs `30`. Boats and minecarts ride free (they are
containers), and a failed charge sends the whole group back to the source gate.

## Configuration

`config.yml` holds the frame materials, allowed sizes, sign keyword/colour, travel cooldown,
revalidation interval and protection toggles. `/stoneportal reload` applies changes without a
restart. `messages.yml` contains every message and uses `&` colour codes. `portal.allow-entities` and
`portal.allow-carry-leashed` control mob, lead and vehicle travel.

Portals are stored in `plugins/StonePortal/portals.yml`; it is written on every change, so a
restart restores the pair and relights it.

## Phase 2

Access (LuckPerms) and economy (Vault) are already wired as seams:

- `access/PortalAccessPolicy` — v1 implementation checks plain Bukkit permissions.
- `economy/TravelCostProvider` — v1 implementation is free travel.

Swapping in a LuckPerms or Vault implementation only means changing which object is created in
`StonePortalPlugin#resolveProviders`; the pipeline (partner → access → cost → teleport) lives in
`TravelPipeline`/`PortalTraveler` and does not change. `plugin.yml` already soft-depends on both
plugins, and config keys `access.provider` / `economy.provider` select the implementation.

## Development

```bash
mvn test
```

Covers the frame detection algorithm (corners, ring holes, thickness, liquids, sizes), the sign
parser (case, colour codes, length) and the travel pipeline ordering.

### Formatting

Java is formatted with [Spotless](https://github.com/diffplug/spotless) using
`palantir-java-format`. The check runs in the `test` phase, so `mvn test`, `mvn package` and CI all
fail on a formatting violation.

```bash
mvn spotless:apply    # format everything
mvn spotless:check    # report violations without writing
```

To format on commit, enable the versioned hook once per clone:

```bash
git config core.hooksPath .githooks
```

It runs `spotless:apply` and re-stages the Java files you had staged. Skip it for a throwaway commit
with `SPOTLESS_SKIP=1 git commit ...`. The hook needs Maven and a JDK 25, and finds an sdkman JDK 25
if your default `JAVA_HOME` is older.

