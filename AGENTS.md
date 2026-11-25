# AGENTS.md

Paper plugin that adds **paired** stone-brick portals: two frames with signs of the same name
teleport between each other instead of the Nether.

## Stack

- Paper **26.3** (`api-version: '26.3'`), Java **25**, Maven, pure Bukkit/Paper API (no NMS, no shading).
- No runtime dependencies. `Vault` and `LuckPerms` are listed as `softdepend` for the phase 2 seams only.
- Artifact: `dev.adenvt:stoneportal:1.0.0` → `target/StonePortal-1.0.0.jar`.

## Commands

```bash
mvn clean package                     # build + tests + format check, jar in target/
mvn test                              # 60 unit tests + format check, no server needed
mvn spotless:apply                    # format all Java (palantir-java-format)
mvn spotless:check                    # report format violations without writing
./scripts/start.sh                    # build + Paper dev server in run/
./scripts/start.sh --no-build         # reuse target/*.jar
./scripts/start.sh --clean            # wipe run/world* and portal data
./scripts/start.sh --docker           # build + run entirely in Docker (data in run-docker/)
scripts\start.bat                     # Windows equivalent, same flags
```

Maven must run on a JDK 25 (`JAVA_HOME`); the dev scripts find a suitable JDK themselves,
including sdkman candidates.

Spotless is bound to the `test` phase (not `verify`) so `clean package` in CI enforces it. The
pre-commit hook lives in `.githooks/pre-commit` and is enabled with
`git config core.hooksPath .githooks`; `SPOTLESS_SKIP=1` bypasses it.

## Layout

```
StonePortalPlugin.java        wiring, onEnable/onDisable, reloadAll, provider resolution
config/PluginConfig.java      immutable config record + load(); re-applied via applyConfig()
portal/PortalSignParser       sign line parsing (colour-code tolerant), pure
portal/PortalShapeFinder      frame detection + stillValid(), pure over BlockView
portal/PortalFrameBuilder     wand frame geometry: 5x5 ring, 3x3 interior, pure
portal/PortalShape            interior/ring geometry for an axis-aligned plane
portal/PortalManager          lifecycle: register / deactivate / revalidate / pending signs
portal/PortalRegistry         in-memory indexes + portals.yml persistence + pair lookup
portal/PortalActivator        fill/clear the interior of a portal
portal/PortalTraveler         PlayerPortalEvent → travel, cooldown + must-exit state
portal/TravelPipeline         pure decision order: partner → access → cost
access/                       PortalAccessPolicy + PermissionAccessPolicy (phase 2 seam)
economy/                      TravelCostProvider + NoCostProvider       (phase 2 seam)
wand/                         PortalWand (item + PDC tag), FrameBuilder (plan → blocks)
listener/                     Sign, Block, Player, World, Wand
command/StonePortalCommand    /stoneportal list|info|reload
util/                         Messages, SignStyler
```

## Invariants — do not break these

1. **A name is exactly one pair.** `PortalRegistry.MAX_PER_NAME == 2`. A third sign with an
   existing name is rejected (`name-full`) and must not be registered.
2. **A portal is lit only when its pair exists.** A lone portal stays unlit and reports `1/2`.
3. **Blue sign ≠ active portal.** Line 0 turns blue whenever the *text* parses; the chat message
   is what conveys whether the gate is open. Do not conflate them.
4. **Travel order is partner → access → cost → teleport**, encoded in `TravelPipeline`. New
   gating belongs there or in a provider, never inline in a listener. Two entry points share
   `PortalTraveler#cross`: the vanilla `PlayerPortalEvent` and `enter`, driven by
   `EntityPortalEnterEvent` (which the listener cancels so vanilla never starts its own countdown).
   `enter` waits `travel.enter-delay-ticks` and then crosses; the player's portal cooldown is held
   up meanwhile, because vanilla crosses after a single tick in creative.
5. **Frame geometry:** full rectangular ring, 1 block thick, corners required, interior
   2–21 × 3–21, interior only air/`CAVE_AIR`/`VOID_AIR`/`NETHER_PORTAL`. Vanilla deletes portal
   blocks whose shape is smaller than 2×3, so that floor is not negotiable.
6. **`PortalShapeFinder` stays pure** (`BlockView` in, `PortalShape` out) so it can be unit tested
   without a server.
7. **`portals.yml` is the source of truth.** All registry mutations save; loading must tolerate a
   world that is not loaded yet.
8. **Revalidation is cheap by design** — it re-checks the *stored* geometry, it does not re-detect
   frames. Do not replace that with `find()` per tick.
9. `api-version` and the `paper-api` coordinate must move together.

## Common changes

- **New message:** add to `src/main/resources/messages.yml`, read through `Messages` (`{name}`
  style placeholders, `&` colour codes). `messages.yml` is generated into the data folder.
- **New config option:** add the field to the `PluginConfig` record + `load()`, add it to
  `config.yml`, then propagate it in `applyConfig()` of `PortalManager` / `PortalActivator` /
  `PortalTraveler` / `SignStyler` so `/stoneportal reload` honours it.
- **New protection or event:** add a handler in `listener/BlockListener` (or a new listener
  registered in `StonePortalPlugin#onEnable`), keyed off registry lookups
  (`interiorAt`, `ringAt`, `bySign`).
- **Phase 2 (LuckPerms / Vault):** implement `PortalAccessPolicy` or `TravelCostProvider`, then
  swap the object created in `StonePortalPlugin#resolveProviders()`. Nothing else changes;
  `plugin.yml` already soft-depends on both.
- **Arrival placement:** `PortalTraveler#exitLocation` puts the player on the side the partner's
  sign is mounted on and always faces them away from the frame. Keep the fallback chain
  (sign side → other side → inside the portal) intact; the wall sign's facing is the outward
  direction, and signs mounted along the plane fall back to the entry side.
- **Wand frame:** geometry lives in `PortalFrameBuilder` (5x5 ring, 3x3 interior, sign centred on
  the front of the top row) and must stay in step with `PortalShapeFinder` / config limits.
  `FrameBuilder` writes a plan into the world; `WandListener` only owns the event, permission and
  room checks. The wand is identified by its `stoneportal:wand` PDC tag and nothing else, and a
  wand-built sign carries the keyword uncoloured until a name makes the text valid.
  `BlockPlaceEvent` fires *after* the block is set, so the placed block must stay out of the
  `hasRoom` check — counting it makes every placement fail with `wand-blocked`.
  Left-clicking with the wand is a creative pickaxe: the clicked block is set to air instantly
  with no drops. On a registered portal `WandListener#onLeftClick` calls
  `PortalManager#handleSignBroken` (deactivates it and extinguishes the partner) and
  `FrameBuilder#destroy` clears ring, interior and sign. A frame with no valid name is not in the
  registry, so `PortalManager#detectFrame` finds it through `PortalShapeFinder` and the whole
  frame is cleared as well. An unlit portal's interior is air, so `LEFT_CLICK_AIR` is resolved
  along the view ray (`portalOnRay` / `frameOnRay`); air and portal blocks are transparent, any
  other block stops the ray.
  Dropping the wand is the same as `/stoneportal wand off`: `WandListener#onDrop` cancels the
  `PlayerDropItemEvent` and calls `PortalWand#removeFrom`, so no wand entity is left behind.
  The wand **overwrites** the target area: `wand.clear-blocks` (default on) removes ring,
  interior and sign-slot blocks with no drops, so `FrameBuilder` is a blind writer and
  `hasRoom` only runs when clearing is off. Registered portals are always refused first by
  `overlapsPortal` (ring + interior + sign, via `registry().interiorAt/ringAt/bySign`), reporting
  `wand-portal-blocked`.

## Testing notes (learned the hard way)

- Sign text via console on 26.3+ is **plain strings**, not JSON components:
  `data merge block X Y Z {front_text:{messages:["[Portal]","Home","",""]}}`.
  The old JSON form (`'{"text":"[Portal]"}'`) renders literal JSON and the parser rejects it.
- Console commands need the chunk loaded: `forceload add <x> <z>` before building test frames,
  otherwise `That position is not loaded`.
- To exercise the real registration path without a player, write `pending-signs` into
  `plugins/StonePortal/portals.yml` and restart; `revalidateAll` retries them on load.
- `/stoneportal reload` reloads config/messages and revalidates, but **does not** re-read
  `portals.yml`.
- `SignChangeEvent` text is applied *after* the event: pass `event.getLine(...)` into
  `PortalManager.tryRegister(...)` instead of reading the block.
- Never use `cmd | head` inside `set -euo pipefail` scripts (SIGPIPE aborts silently);
  `scripts/start.sh` avoids it with `|| true`.

## Version bumps

Change all of these together:

1. `pom.xml`: `paper.version` and `<release>` / `maven.compiler.release`
2. `src/main/resources/plugin.yml`: `api-version`
3. `scripts/start.sh`: `VERSION`, `JAVA_REQUIRED`
4. `scripts/start.bat`: `MC_VERSION`, the Java major check
5. `compose.yaml`: `image: itzg/minecraft-server:javaXX` and `VERSION` default
6. `README.md` requirements
