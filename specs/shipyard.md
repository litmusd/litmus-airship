# Shipyard void dimension — Phase 0A-2

**Status** — Verified on a disposable Fabric 1.19.4 dedicated server. See [runtime evidence](../docs/shipyard.md) for SY01–07 and limitations.

**Question tested** — Can a dedicated Fabric 1.19.4 server simulate a small ship in a separate void `ServerLevel` while every player stays in the overworld, pause it, and restore its contents after restart?

This is the server-side portion of Phase 0A in the Outline airship roadmap (§§ III, VII–VIII). Follow the [constitution](constitution.md) and the [core space contracts](core-math.md).

## 1. Scope and invariants

Use one fixed test structure in one Shipyard chunk in a disposable world. A development command stands in for the future occupancy policy. In production, a human or bot aboard activates the occupied ship chunks. An empty ship pauses unless explicitly kept active.

- Keep the overworld and Shipyard separate. Never fall back to the overworld when Shipyard lookup fails. Players stay in their current dimension. Never use storage coordinates for player positions, respawn points or external block references.
- Request activation only for the occupied test chunk. Measure any surrounding chunks that Minecraft loads or ticks as a consequence. Do not force the entire planned 16 × 16 chunk slot.
- Keep natural spawning and weather effects out of the Shipyard without changing overworld rules. Preserve block updates, scheduled ticks, block entity ticks and random ticks while active.
- Keep state per server and release activation requests on shutdown. No global mutable registry, client imports, mandatory Carpet dependency or changes to `:core`.

Defer slot allocation, isolation between ships, assembly, migration, ship movement, entity attachment, client storage, rendering and networking. This experiment covers orderly saves and restarts only.

## 2. Verified Fabric layout

All Java paths below are relative to `fabric/src/main/java/dev/litmus/airship/fabric/`. Commands and experimental hooks are development-only. The dimension resources ship with the mod.

| Location | Responsibility |
| --- | --- |
| `fabric/src/main/resources/data/litmus_airship/dimension/shipyard.json` | Flat air generator, void biome, no structures, lakes or features. The companion `dimension_type/shipyard.json` disables skylight and raids. |
| `LitmusAirshipMod.java` | Register lifecycle callbacks and development-only commands. |
| `shipyard/ShipyardLevel.java` | Resolve the dimension on the current server and report availability. |
| `shipyard/ShipyardActivation.java` | Track successful ticket changes separately from observed readiness. |
| `shipyard/ShipyardProbe.java` | Level-scoped transient state, commands, ticket ownership, readiness and repeater observations. |
| `shipyard/ShipyardFixture.java` | Build the platform and collect measurements from the loaded chunk. |
| `mixin/ProbePlugin.java` and `mixin/ShipyardTickMixin.java` | Apply two development-only delegation hooks in `ServerChunkCache.tickChunks`. |

### Verified lifecycle

- Resolve the level at `SERVER_STARTED`. Clear only its local rain and thunder intensities because saved storm state can initialize a skyless level as rainy. Observe the target on `CHUNK_LOAD` and `CHUNK_UNLOAD`.
- Use a private radius-2 region ticket at (0,0). One request yielded 25 full and nine block-ticking chunks in the sampled 7 × 7 area. These are observed values, not a fixed resource budget. Require block and entity ticking before mutation. Use `getChunkNow` for observations.
- While requested, reset the empty-level timeout at `END_WORLD_TICK`. The normal proximity check still blocks random ticks without a player. Extend the result of `ChunkMap.anyPlayerCloseEnoughForSpawning` only for the requested target. Exclude Shipyard from `NaturalSpawner.spawnForChunk` independently. Vanilla dispatch and random tick speed remain unchanged.
- Mark the target unsaved before ticket removal to preserve partial furnace progress. Release at `SERVER_STOPPING` as well. The level data cache holds the probe without a dirty flag, so activation is never restored from disk.

## 3. Experiment sequence

### A. Establish isolation

Launch `./gradlew -PwithoutCarpet :fabric:runServer` with a fresh disposable world. Record the world identifier, game and loader versions, enabled mods, game rules and initial overworld state. Run without Carpet at least once.

Resolve the Shipyard after server startup. Inspect a fresh chunk before writing anything. Check all generated sections for non-air blocks and record any generated structures or features. Confirm that the dimension is distinct from the overworld. Stop here if dimension lookup, empty generation or safe targeting fails.

### B. Exercise one active chunk

Use `/litmus_airship probe` in development from the server console or as an operator with permission level 3 or higher. Use a fixed internal location, with no arbitrary dimension or coordinate arguments.

| Operation | Expected behavior |
| --- | --- |
| `activate` | Request the test chunk once. Report pending until it can tick. Repeating the request must not accumulate tickets. |
| `create` | Require readiness and a completely empty target chunk. Place the structure once. Refuse to overwrite existing contents. |
| `trigger` | Toggle a redstone input driving a delayed repeater. Record the input and output ticks. |
| `status` | Report request state, observed chunk state and available measurements. Never load a chunk to answer a query. |
| `release` | Remove only the probe's activation request. Repeated release is safe. Report actual unloading separately. |

Build a platform with a marked chest, a fueled furnace with a known recipe and input count, a lever and repeater, and a lit, hydrated crop plot. Keep all components inside the same chunk. Record baseline inventory, furnace progress, crop ages, light and hydration. Keep at least one player in the overworld and zero players in the Shipyard.

### C. Pause, resume and restart

Release while the furnace still has work. Observe the transition without polling through a chunk-loading accessor. Record the last ticking state and the time to unload. Wait at least 400 server ticks after confirmed unload, reactivate and compare the first available snapshot with the last active one. Account for ticks spent entering and leaving the active state.

Repeat after a clean server stop and restart using the same world. Inspect the saved fixture before any new placement. Finally start a second fresh world in the same process where feasible and check that no previous server state is reused.

## 4. Acceptance and evidence

Record server tick numbers, observed values and relevant log excerpts for each case. A loaded chunk alone does not demonstrate simulation. A released ticket alone does not demonstrate unloading.

| ID | Pass condition |
| --- | --- |
| SY01 | Fresh Shipyard chunk is empty. Fixture writes leave a matching overworld control location unchanged. A missing level produces an explicit diagnostic and no writes. |
| SY02 | With no Shipyard player, the lever updates its neighbor, the repeater switches after its configured delay and the furnace produces the expected item. |
| SY03 | At normal nonzero random tick speed, observe crop growth without manual growth or direct tick injection. Record plot size and elapsed ticks. If no growth occurs within 6,000 ticks, inspect random tick dispatch and repeat with a control plot. Mark inconclusive until explained. |
| SY04 | Verify the dimension-specific spawning and weather controls, including during an overworld storm. Record the suppression mechanism and overworld control behavior. An empty mob count alone is insufficient evidence. |
| SY05 | Duplicate activation and release leave no extra requests. After release, verify actual unload and no simulation during the unloaded interval. Reactivation resumes ticking. Record neighboring chunk activity and any retained tickets. |
| SY06 | After restart, the chest marker, inventory counts, block states and crop ages survive. No stale request or duplicate fixture appears. |
| SY07 | Unauthorized calls, premature creation and duplicate creation cause no writes. Status on an unloaded chunk leaves it unloaded. |

If ticking requires player proximity, diagnose which tick paths are affected before proposing a workaround. Do not add a hidden player, enable global forced ticking or change global game rules to obtain a passing result. Report timeouts and unresolved cases explicitly.

## 5. Exit criteria

Run `./gradlew :core:test :fabric:build` and the dedicated-server experiment. For deterministic request bookkeeping, write tests before implementation. Keep runtime worlds and raw logs out of Git.

Repeat SY01–07 after changes to dimension resources, ticket handling or Minecraft tick hooks. The next experiment is a client-only rendering prototype using synthetic ship data. Full Phase 0A still requires integrated rendering, updates and unloading.
