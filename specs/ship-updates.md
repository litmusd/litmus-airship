# Phase 0A-5 — Live Shipyard updates and unloading

**Status** — Implemented development experiment for Fabric 1.19.4. See [verification evidence](../docs/ship-updates.md).

**First visual checkpoint** — Start the [synchronized deck](ship-sync.md) in a disposable world and run its orbit. Change one interior stone block to gold in the Shipyard. The moving deck should show gold on the first draw after the update arrives. The ship UUID and motion clock stay unchanged. Only one section rebuilds and the server sends no second snapshot.

Follow the [constitution](constitution.md), [Shipyard readiness rules](shipyard.md) and [rendering contract](client-rendering.md). Keep this experiment standalone and compatible with the vanilla renderer without Carpet. Register synchronization receivers on all Fabric clients without a JVM flag. Keep server probe commands development-only and packaged synthetic rendering opt-in. See the ship editing and attachment specs for interactions, collision, fluids and block entities. Defer arbitrary hull sizes and overworld lighting integration.

## 1. Capture the final state of each tick

Reuse the permission-3 commands, ticket, anchor and orbit from Phase 0A-4. The server owns one run and one mutable fixture. Keep the initial marked deck. Include local X and Z in [-8, 7] and Y in [0, 3] so the deck has three layers of workspace above it. These 1,024 cells fit inside the existing loaded target chunk and span four signed local sections. Only the server maps local coordinates to storage.

At the end of each ready Shipyard tick, including before motion starts and while nobody is watching, read the bounded volume once for the run. Compare with the last published image. This small fixed scan catches command and vanilla simulation changes without a new Mixin. It costs 1,024 reads per tick independent of viewer count. Measure that cost separately. Larger ships will need change notifications.

- Read only the already loaded chunk. Never request terrain to capture blocks or determine interest. On ticket release, loss of readiness or shutdown, stop the run using the existing cleanup path.
- Capture into temporary storage. Publish only after validating the entire image. Coalesce each cell to its final state. A → B → A in one tick produces no traffic or revision change.
- Start geometry revision at zero and advance once per nonempty batch, independently of motion ticks. Keep updating the authoritative image without viewers. Never read client data back into the simulation.
- Resolve new subscriptions after capture. Send each entering viewer one current image and pose. Send existing viewers at most one geometry batch for that tick. Never send the same change twice to a new viewer. Continue the existing motion stream independently.

## 2. Ordered geometry messages

Keep the immutable v1 packet layouts intact. Use separate development channels for mutable geometry. Require support for both new channels and the existing pose and stop channels before subscribing. Refuse incompatible clients with an actionable message. Do not silently show them a frozen ship.

| Channel | Payload in network byte order |
| --- | --- |
| `sync_start_v4` | Run UUID, v1 pose sample, nonnegative signed 64-bit revision, 1,024 unsigned 16-bit palette IDs |
| `sync_delta_v4` | Run UUID, signed 64-bit base and next revisions, unsigned 16-bit count, then count pairs of unsigned 16-bit cell index and unsigned 16-bit palette ID |
| `sync_pose_v1`, `sync_stop_v1` | Unchanged [pose and stop formats](ship-sync.md) |

Index cells as `(y * 16 + z + 8) * 16 + x + 8`. Indices 0–255 preserve the deck order. Require strictly increasing unique indices in [0, 1023], count in [1, 1024] and next = base + 1 without overflow. Start is 2,112 bytes. A delta is 34 + 4 × count bytes, including 38 bytes for one change. Validate lengths before allocation. Reject trailing bytes, unknown states and invalid poses. No registry IDs, storage positions or NBT cross the wire.

Keep palette IDs 0–3 unchanged. Add air at 4 and gold block at 5. Section 4 records the verified states. Use explicit stable IDs and bidirectional tests. Never substitute air for an unsupported block.

Apply decoded immutable messages in order on the client thread, scoped to the same connection and level. Validate the full batch before mutation. Ignore foreign UUIDs, duplicate starts for an active run and revisions already applied. A delta cannot create a scene. If an active stream has a revision gap or malformed geometry, discard the stale scene, report the reason and ignore deltas until a valid bootstrap. Provide `/litmus_airship sync resync` to request a fresh stop/start pair for the calling eligible viewer without restarting the run. Keep recovery explicit for this probe.

## 3. Rendering and eviction

Populate all four sections on start, including empty ones. Cells outside the fixture in those sections are known air. Other sections remain absent. Apply changed cells through `ShipyardClientChunkStore.edit`, drain dirty sections once before drawing, and reuse the existing one-block neighbor halo. Multiple edits to one section before a frame cause at most one rebuild. An emptied section releases its mesh but remains addressable for later edits.

Keep motion interpolation independent of geometry revision. Reuse one sampled pose for every draw pass. Resource reload rebuilds retained data without requesting a snapshot. Never write to the overworld or vanilla client chunk cache.

Separate enrollment from visibility. Start enrolls its initiator. Watch enrolls another eligible overworld player idempotently. Evaluate squared 3D distance from player feet to the authoritative world pivot once per server tick.

| Transition | Behavior |
| --- | --- |
| Enrolled, outside → distance ≤ 64 blocks | Bootstrap once with the latest revision and current pose. |
| Visible → distance ≥ 80 blocks | Send one stop, cease geometry and pose delivery, release all four sections and GPU buffers. Retain enrollment. |
| Between 64 and 80 blocks | Preserve previous visibility to prevent repeated loading near the boundary. |
| Disconnect, respawn or change dimension | Remove enrollment. Close client resources and discard old queued work. Never send on a disconnected connection. Require watch after return. |
| Operator stop or ticket release | End all subscriptions and clear enrollment. A subsequent start gets a fresh UUID. |

The whole small fixture enters and leaves together. Per-section distance selection for large hulls is deferred. Motion within the visible range never triggers geometry traffic.

## 4. Vanilla simulation experiment

### Verified 1.19.4 fixture states

| ID | Block and properties |
| --- | --- |
| 0–3 | Stone, yellow concrete, red concrete, blue concrete respectively |
| 4 | Air |
| 5 | Gold block |
| 6 | Redstone block (no properties) |
| 7, 8 | Redstone lamp lit=false, true respectively |
| 9, 10 | Piston facing=east, extended=false, true respectively |
| 11 | Piston head facing=east, short=false, type=normal |

A temporary end-of-tick observer on a disposable dedicated server without Carpet sampled X 3–9 at Y 129, Z 4. Power at X 3 and the lit lamp at X 4 appeared together at tick 3135. After removal at 3142 the lamp stayed lit through 3144 and went dark at 3145. With power at X 6, the east piston at X 7 extended at 3163. X 8 and 9 held moving_piston[facing=east,type=normal] until the head and gold appeared at 3165. Removing power at 3170 left a moving base and empty X 8 until the base settled at 3172. Gold stayed at X 9. This transient is withheld during capture. All directions and sticky mechanisms now use the same settlement rule.


Use real server-side changes in the disposable Shipyard. Validate a redstone lamp toggled by an adjacent redstone block, then a horizontal piston pushing a gold block into air. Keep the mechanism, power source and destination inside the fixture with room to extend. Validate vanilla resolved push, destruction and destination lists before movement. Reject foreign cells and obstructed destinations. Include reserved destinations in the hull until settlement. Verify vanilla tick timing directly before fixing additional palette IDs.

- Render the lamp's actual lit and unlit models. Keep the separate synthetic probe's manual light control.
- For a temporary moving piston state, retain the last complete image until the mechanism settles. Continue poses. Publish the settled base, head, source and destination together. Defer new bootstraps during this interval. No piston animation or block entity payload is required.
- If movement persists for more than 20 consecutive ticks, or another unsupported state appears, fail visibly and stop the run. Refuse invalid initial captures. Report the local cell and state so the operator can repair the fixture. Never publish partial geometry.

## 5. Implementation sequence and ownership

Use the existing Fabric source split. Classes below are relative to the Fabric package. No core dependencies on Minecraft, new production dependencies or Mixin hooks are planned.

| Stage | Responsibility and exit condition |
| --- | --- |
| 5a | Server `shipyard/SyncDeckFixture` and `shipyard/SyncRun` capture bounded images and compute final-state changes. Test signed coordinates, no-ops and ticking while stationary. |
| 5b | Common `sync/ShipUpdateCodec` and `sync/DeckPalette` define validated images and deltas. Server `shipyard/ShipSyncProbe` publishes ordered batches and handles resync. Test golden bytes and invalid input first. |
| 5c | Client `client/render/ShipSyncSession` applies revisions through the existing store and manager. Demonstrate the first visual checkpoint and seam edits before adding mechanisms. |
| 5d | Extend fixture validation and palette after the lamp and piston experiments. Record observed states and timing in this spec. |
| 5e | Server `shipyard/SyncRun` tracks per-viewer eligibility. Client session cleanup handles exit and re-entry. Verify resource ownership across repeated transitions. |

## 6. Acceptance and evidence

Run `./gradlew :core:test :fabric:build` and repeat the [development server and client setup](../docs/ship-sync.md) without Carpet. In a fresh disposable world use `probe activate`, wait for readiness, then use `sync create`, `sync start` and `sync run` under `/litmus_airship`. With the spectator viewing the deck from above, run the following in sequence, observing each change before continuing.

```mcfunction
/execute in litmus_airship:shipyard run setblock 4 128 4 minecraft:gold_block
/execute in litmus_airship:shipyard run setblock 4 128 4 minecraft:air
/execute in litmus_airship:shipyard run setblock 4 128 4 minecraft:stone
```

| ID | Exercise | Required observation |
| --- | --- | --- |
| SU01 | Perform the three interior edits above during motion. | Local (-4, 0, -4) shows gold, a hole, then stone. Each edit sends one 38-byte delta and rebuilds one section. No new snapshot or pose reset. |
| SU02 | Write repeatedly within one tick, revert a cell, then change two cells in one section. | Reverted cell omitted. Two final changes produce one 42-byte batch and one rebuild. No net change produces none. |
| SU03 | Edit local (-1, 0, 4), then (-1, 0, -1) in separate frames. Empty and refill one section. | Two then four sections invalidated. No stale seam faces, lost edits or leaked buffers. |
| SU04 | Test wrong UUID, duplicate, stale, truncated, unsorted, oversized, unknown palette and skipped revision inputs. | No partial application or rewind. Resync restores the latest image without disturbing other viewers. |
| SU05 | Toggle the lamp and extend and retract the piston. Introduce an unsupported block and simulate timeout. | Settled states match server observations. No transient hole, partial push or silent substitution. Invalid fixtures stop with a diagnostic. |
| SU06 | Cross 64 and 80 blocks repeatedly, including exact boundaries. Edit while away. Join a second viewer mid-turn. | One bootstrap per entry, zero traffic while outside, current geometry on return, independent viewer counters and zero live buffers after exit. |
| SU07 | Run 360 motion ticks and 1,000 visible frames without edits or range crossings. Reload resources, disconnect, switch worlds and release the ticket. | No additional geometry traffic, builds or uploads during motion. Reload uses retained data. Each teardown clears resources and rejects stale work. |

Record environment, commands, screenshots, server capture times, revisions, per-viewer payload counts and bytes, affected section keys, builds, uploads and live buffers in `docs/ship-updates.md` during implementation. Separate unit evidence from real-client observations. Close Phase 0A only after SU01–07 pass. Phase 0B then owns walking and collision on the moving deck.

## Phase 0B-2 cabin palette

Matching development builds extend the unsigned 16-bit palette without changing earlier IDs
or frame lengths. IDs 12 and 13 are the lower and upper halves of an open north-facing
oak door with left hinge and no power. ID 14 is a straight bottom stone stair facing
south. IDs 15–17 are dry oak fences connected east, east and west, or west respectively.
Codes 18–255 are reserved. From 256 upward, use the matching vanilla 1.19.4 registry states sorted by canonical block name and properties. Represent every vanilla state. Separately enforce the capability checks for Shipyard capture and player edits. Keep fixture codes for duplicate states. Use matching builds on both devices.

With the run stopped, `sync cabin` requires an unmodified marked floor and air in
all three layers above it. Check the complete volume before writing. Preserve
`sync create` for the flat fixture. Place a roofed cabin at X −2…2, Z 2…6 with
the entrance at (0,1,2), stairs at X −5 rising south to a landing, and a row of
fences at Z −3. These are stationary local shapes. Door operation is deferred.

## Phase 0B-8 local lighting

On a synchronized snapshot or accepted geometry batch, sample vanilla light
emission and direct overhead sky in the deck plus a one-cell border. Spread
block light along six directions, losing one level per cell. Fully light-blocking
states stop propagation. If either sample array changes, invalidate the four
deck sections together. Otherwise retain normal edit invalidation. Pose updates
do no lighting work. These samples affect only ship meshes. Nearby terrain and
entities retain overworld lighting.

### Sign text

Use the optional text_v1 channel with a ship UUID, unsigned short local
cell, one edit flag and four UTF-8 lines up to 96 UTF-16 code units each.
Reject malformed, trailing and out-of-range input. Transmit plain text
only. Server requests open a local editor. Accept one filtered reply per
verified interaction while the same sign and ship remain in reach.

### Spawner preview

Send optional spawner_v1 updates scoped to the visible ship UUID and local
cell. Send only an active bit and a bounded registry name. Empty names
clear previews. Refresh on bootstrap and configuration or activity changes.
Never transmit arbitrary entity tags. Render a detached miniature with
the local ship transform and discard it at session end.
