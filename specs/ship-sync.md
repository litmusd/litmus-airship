# Phase 0A-4 — Shipyard snapshot and pose synchronization

**Status** — Implemented development experiment for Fabric 1.19.4. See [SS01–06 evidence and screenshots](../docs/ship-sync.md).

**First visual checkpoint** — A player in the overworld sees a stationary marked deck read from the dedicated server's Shipyard. Change a marker on the server before capture and confirm the client displays that change with the synthetic deck disabled. Then enable continuous server motion without sending the geometry again.

Follow the [constitution](constitution.md), [core math](core-math.md), [Shipyard activation contract](shipyard.md) and [client rendering contract](client-rendering.md). This experiment covers one immutable ship on the vanilla renderer. Phase 0A-5 owns live block deltas, interest tracking and section eviction. Entity collision, prediction, interaction, production persistence and protocol negotiation remain outside this experiment.

## 1. Fixture and operator workflow

Use a fresh disposable world with a development server and either a packaged or development client. Both clients automatically register ship synchronization. Keep the packaged rendering flag and existing synthetic `/airprobe` behavior unchanged. No Carpet or sibling repository is required.

1. Run `/litmus_airship probe activate` and wait for ticking readiness. Use the existing ticket and target chunk. Skip the Phase 0A-2 `create` command in this world.
2. Run `/litmus_airship sync create` to place a 16 × 16 solid deck with a contrasting +Z arrow and a distinct corner. Require the entire target chunk to be empty. Refuse to overwrite even a partial fixture. A failed write reports the failure and leaves synchronization inactive.
3. Run `/litmus_airship sync start` as an overworld player. Capture the loaded deck once, assign a fresh ship UUID and freeze the initial world pivot eight blocks above the player's feet at start. Start at tick zero and yaw zero. The initiator subscribes immediately. Repeating start during an active run fails without replacing it.
4. Run `/litmus_airship sync run` to begin motion. A late or reconnected overworld player uses `/litmus_airship sync watch` to receive the frozen geometry with the **current** pose. Watching twice is idempotent. A viewer never changes the anchor or resets time.
5. Use `/litmus_airship sync status` for counters and `/litmus_airship sync stop` to end the run for all viewers. Stop is idempotent. Release the existing probe ticket separately after testing.

Require permission level 3 for these development commands. Reject missing dimensions, inactive or non-ticking targets, unsupported receivers and invalid command states with an actionable reason. Never load terrain to answer status or capture a snapshot. Stop on ticket release, loss of readiness or server shutdown. Remove viewers on disconnect or world change. A run may continue without viewers while its ticket remains active.

## 2. Server authority and local coordinates

Keep the storage origin private to the server. For the fixed chunk, subtract its minimum X and Z plus eight on each axis and storage Y = 128 from each block position. The resulting local deck spans X and Z in `[-8, 7]` at Y zero. The pivot is local (0, 0, 0). Read all 256 actual block states on the server thread. Restrict the fixture to a documented palette of solid default states, including a spare marker color. Reject air, unknown states and block entities before publishing any snapshot.

Advance once per running server tick. For elapsed motion tick n, use world offset `(4 sin θ, 0, 4 (1 − cos θ))` from the initial pivot and wrapped yaw θ, where `θ = 2π(n mod 360)/360` radians. Tick 360 returns to the initial pose. With horizontal radius √128 the per-tick rim displacement is bounded by `(4 + √128)π/180 < 0.268` blocks, below the core limit of 0.8. Compute in double and share one immutable pose across viewers. No network or render value feeds back into motion.

## 3. Development wire contract

Use ordered Fabric play payloads from server to client under `litmus_airship`. Check all three channels before subscribing. Use a fixed-size deck for this experiment so a receiver can validate the entire snapshot before allocating sections. General section streaming would support arbitrary hulls but adds partial-load states beyond this checkpoint.

| Channel | Fields in wire order | Delivery |
| --- | --- | --- |
| `sync_start_v1` | UUID, pose sample, 256 unsigned palette bytes | Once per subscription, including late joins |
| `sync_pose_v1` | UUID, pose sample | Once per running tick per viewer |
| `sync_stop_v1` | UUID | End a live subscription while connected |

Use big-endian primitives, UUID most significant long first. A pose sample contains a nonnegative signed 64-bit motion tick followed by four finite binary64 values (world X, Y, Z and yaw in radians). Payload sizes excluding channel framing are 312, 56 and 16 bytes respectively. Palette indices 0–3 mean stone, yellow concrete, red concrete and blue concrete in that order. Use stone for the surface, yellow for the arrow, red for the corner and blue for the capture test. Byte offset within the deck is `(z + 8) * 16 + x + 8`. No storage positions, runtime registry IDs, NBT or client-authored poses cross the wire.

Reject truncation, extra bytes, invalid samples and unknown palette entries before mutation. Before applying a sample, reject absolute world coordinates above `Float.MAX_VALUE / 16` to leave headroom for camera subtraction and float rendering. Count and report rejected messages. Ignore duplicate starts for the active UUID, mismatched poses or stops, and ticks no newer than the last accepted tick. Never create a ship from a pose. Decode into immutable values before leaving the network callback. Apply in receive order on the client thread, discarding work from a previous connection or level.

## 4. Client rendering and cleanup

- A valid start in the current overworld builds a fresh store keyed by UUID and signed section coordinates. Populate four sections using the existing Y/Z/X packed index. Unspecified cells inside them are known air. Other sections remain absent. Replace any previous run atomically and close its buffers.
- Seed both pose endpoints from start. Each client tick shift current to previous and consume the newest pending sample, holding current when none arrived. Snap both endpoints after a gap of more than one motion tick. This avoids replaying stale motion or interpolating an ambiguous long arc. Record gaps separately. Latency smoothing belongs to Phase 0C.
- Sample once per frame via `RenderShipPose` and share the result across all layers. Pose updates must never dirty sections, rebuild meshes or trigger block traffic. Keep synthetic controls and state separate. Never install blocks in the overworld or `ClientChunkCache`.
- On resource reload rebuild from retained local data. On matching stop, disconnect or level replacement clear samples, sections and owned GPU resources. A later subscription starts cleanly. Skip rendering when the world or render context is unavailable.

## 5. Implementation boundaries

Paths below are relative to the Fabric package. Keep Minecraft types out of core. Use existing lifecycle and render events. No new Mixin hooks are planned.

| Stage | Owner | Responsibility |
| --- | --- | --- |
| 4a | Common `sync/ShipSyncCodec`, `sync/DeckSnapshot`, `sync/DeckPalette` | Define immutable messages, palette mapping, validation and golden wire tests. |
| 4b | Server `shipyard/SyncDeckFixture`, `shipyard/ShipSyncProbe`, `shipyard/SyncRun`, `shipyard/ShipyardProbe` | Reuse level-scoped probe readiness, capture blocks, register commands, manage subscriptions and publish poses. |
| 4c | Client `client/render/ShipSyncSession`, `client/render/SyncTrack`, `LitmusAirshipClientMod` | Bind receivers to the current session, reuse the store, block view, manager and pose sampler. Verify stationary capture before exercising motion. |

## 6. Acceptance and evidence

Write deterministic tests before implementation. Run `./gradlew :core:test :fabric:build` and exercise a disposable dedicated server and development client without Carpet. Record the environment, commands, screenshots and counter deltas in `docs/ship-sync.md` during implementation.

| ID | Exercise | Required observation |
| --- | --- | --- |
| SS01 | Round-trip all packets and compare golden bytes. Corrupt lengths, palette, tick and floating-point fields. | Exact field order and sizes. Invalid packets leave the previous scene intact. |
| SS02 | Map all corners and both sides of X/Z zero. Try capture before readiness and creation over occupied blocks. | Four distinct sections, 256 unique cells, no forced loads or overwrites. |
| SS03 | Change the red corner to blue in the Shipyard before start. Inspect from multiple angles with synthetic mode off. | Blue corner and +Z arrow match server data. No overworld changes or vanilla cache insertions. |
| SS04 | Warm meshes, then run for at least 360 ticks and 1,000 visible frames without reloads. | Tick 90 gives offset (4, 0, 4) and yaw π/2. Full turn returns to origin without a wrap jump. Draws and poses increase with zero additional snapshots, builds or uploads. |
| SS05 | Join mid-turn, repeat watch, then inject stale, missing and wrong-UUID samples in tests. | One snapshot per subscription, current server pose on join, no rewind, no repeated interpolation while stalled. |
| SS06 | Reload resources, stop, restart, release ticket, disconnect and change worlds. Queue old work across teardown. | Reload uses retained data. Each teardown leaves zero live buffers and no stale draws. Rejoining requires a fresh subscription. Synthetic mode still works independently. |

Advance to Phase 0A-5 after SS01–06 pass. The dual-client simulated-latency review remains mandatory after Phase 0C.

## Phase 0B-3 pose controls

Keep the existing pose message and increasing sample number. The number now
counts publications, including a single repeated pose to signal a stop. A pause
freezes the pivot and yaw, keeps viewers and geometry live, and ends any turn.
Resume continues the one-degree orbit tangent to the current yaw with no jump.
While stationary, yaw accepts an absolute integer degree target in [−360,360].
Turn in place by at most one degree per tick along the shortest signed arc and
hold at the target. Reject a competing motion command until paused or settled.

Use consecutive received samples before frame coalescing to distinguish orbit,
in-place turns and holds. A bootstrap alone establishes a stationary baseline.
Use the instantaneous angular rate and, only during orbit, the tangent of the
four-block path for release. A stationary hold has no residual velocity.

### Straight dock approach

A stationary probe can shift by an integer −16 to 16 blocks along world X
with `sync shift <blocks>`. Each tick translates by ±0.125 without rotation.
Infer that step from consecutive samples and transfer its signed X velocity
on exit. End with a hold, including on a blocked step.
