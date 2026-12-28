# Core Math, Kinematics, SAT & Section Broadphase Spec (`core/`)

- **Status**: Implemented in :core (Phase 0A-1)
- **Module**: `:core` (`dev.litmus.airship.core`)
- **Constitution**: Must satisfy all rules in [constitution.md](constitution.md)

## 1. Scope and Non-Goals

### In Scope
Pure Java 17, deterministic, zero-Minecraft-dependency foundations for Phase 0A through Stage 3:
1. Strong-typed three-space coordinates, direction vectors, velocity vectors, AABBs, and named numerical tolerances.
2. `SE(2) x R` scalar pose representation, exact `double` transforms, shortest-arc yaw interpolation, and OpenGL/JOML render sign convention.
3. Rim-speed-clamped kinematics (`v_rim_max = 0.8` blocks/tick), discrete substepping (`<= 2` substeps), and discrete vs instantaneous velocity separation for entity release/boarding.
4. 5-axis SAT for Y-rotated OBB vs world axis-aligned AABB, plus fixed-order multi-box resolution with pinch detection.
5. `long[64]` conservative section occupancy bitmap (16x16x16 local section, negative-coordinate safe) and half-angle rotational swept broadphase.
6. `O(1)` incremental block mass/lift/thrust statistics and pluggable ship performance envelope policy interface.

### Non-Goals
- No Minecraft/Fabric/JOML/Netty types (`Vec3`, `BlockPos`, `AABB`, `VoxelShape`, `Mth`).
- No chunk I/O, Shipyard slot allocation, or network serialization (owned by `fabric/`).
- No LCP/PGS solver, continuous-time SAT, matrix accumulation, or `VoxelShape` caching.

## 2. Strong-Typed Space & Tolerance Contracts

All floating-point inputs to constructors/transforms must reject `NaN` and `Infinity` (`IllegalArgumentException`).

### Value Types (`dev.litmus.airship.core.math`)
- `WorldPos(double x, double y, double z)` — authoritative overworld point.
- `LocalPos(double x, double y, double z)` — authoritative ship-local point relative to ship rotation pivot.
- `StoragePos(double x, double y, double z)` — internal Shipyard void dimension coordinate (explicitly distinct from `WorldPos` and `LocalPos`; never passed to external APIs or persistence as physical location).
- `BlockPos3i(int x, int y, int z)` — integer block coordinate.
- `ShipBlockRef(UUID shipId, BlockPos3i localBlock)` — stable external reference to a ship block.
- `WorldVec(double x, double y, double z)` / `LocalVec(double x, double y, double z)` — translation-invariant displacement or direction vectors.
- `WorldVel(double x, double y, double z)` / `LocalVel(double x, double y, double z)` — linear velocity vectors (blocks/tick).
- `Aabb3d(double minX, double minY, double minZ, double maxX, double maxY, double maxZ)` — immutable axis-aligned box requiring `min <= max` on all axes; exposes center, half-extents, `expand`, `translate`, `union`, `intersects`.

### Separated Tolerances (`ShipTolerances`)
Never share one global epsilon. Initial named defaults (immutable constants):
- `SHAPE_EPSILON = 1e-7` — geometric degeneracy / zero-length axis guard.
- `BROADPHASE_MARGIN = 1e-3` — conservative candidate AABB inflation.
- `CONTACT_SLOP = 1e-5` — residual penetration threshold for multi-box SAT convergence.
- `DETACH_MARGIN = 0.05` — support/envelope hysteresis margin for attachment state machine.
- `NETWORK_THRESHOLD = 1e-4` — pose/entity snapshot deadband threshold.

## 3. `SE(2) x R` Pose, Transforms & Velocity Transfer

### Angle & Sign Conventions
- Minecraft yaw convention: `yaw = 0` faces `+Z`; `yaw = +pi/2` (`90°`) faces `-X` (clockwise from top-down `+Y` view).
- `wrapYaw(double radians)` wraps any finite angle strictly into `[-pi, pi)` (`-pi` inclusive, `+pi` exclusive).
- `shortestYawDelta(double fromYaw, double toYaw)` returns the signed shortest delta in `[-pi, pi)`.
- `lerpYaw(double prevYaw, double currYaw, double alpha)` interpolates along the shortest arc and wraps to `[-pi, pi)`.
- `renderRotateYRadians(double lerpedYaw)` returns `-lerpedYaw` (converting MC clockwise yaw to OpenGL/JOML right-handed counter-clockwise `Axis.YP.rotation`).

### `ShipPose` & `ShipTransform2D`
`ShipPose` stores scalar `double wx, wy, wz, yaw` (wrapped to `[-pi, pi)`) and precomputes `cosYaw = Math.cos(yaw)` and `sinYaw = Math.sin(yaw)` once at construction. Never accumulate rotation matrices across ticks.

Exact transform equations:
- **Point `toWorld(LocalPos q)`** (rotate locally first, then add world translation to minimize large-coordinate rounding):
  - `x_w = wx + (c * q.x - s * q.z)`
  - `y_w = wy + q.y`
  - `z_w = wz + (s * q.x + c * q.z)`
- **Point `toLocal(WorldPos p)`** (subtract world origin first, then apply orthogonal transpose $R^T$):
  - `dx = p.x - wx`, `dy = p.y - wy`, `dz = p.z - wz`
  - `lx = c * dx + s * dz`, `ly = dy`, `lz = -s * dx + c * dz`
- **Vector `toWorld(LocalVec v)`**: `(c * v.x - s * v.z, v.y, s * v.x + c * v.z)` (no translation).
- **Vector `toLocal(WorldVec v)`**: `(c * v.x + s * v.z, v.y, -s * v.x + c * v.z)` (no translation).
- **Camera-relative world offset**: `cameraRelativeOrigin(ShipPose pose, WorldPos cameraPos)` computes `(pose.wx - cameraPos.x, pose.wy - cameraPos.y, pose.wz - cameraPos.z)` in `double` before any `float` cast in the client layer.

### Rim-Speed Limiter & Substep Budget (`RimSpeedLimiter`)
- Default hard rim speed cap: `DEFAULT_V_RIM_MAX = 0.8` blocks/tick; discrete substep length `DEFAULT_SUBSTEP_LENGTH = 0.5` blocks.
- Given `rMax >= 0`, requested linear step `deltaWorld`, and requested signed angular step `deltaYaw`:
  - `rimDisplacement = ||deltaWorld|| + rMax * |deltaYaw|`
  - If `rimDisplacement > vRimMax`, compute uniform scale factor `lambda = vRimMax / rimDisplacement` and scale **both** `deltaWorld` and `deltaYaw` by `lambda` (preserving turning radius).
  - Substep count: `substeps = Math.max(1, (int) Math.ceil(clampedRimDisplacement / substepLength))`. Under `vRimMax = 0.8` and `substepLength = 0.5`, `substeps` is guaranteed `<= 2`.

### Motion Tick & Instantaneous Velocity Separation (`ShipMotionTick`, `VelocityTransfer`)
- `ShipMotionTick` stores `prevPose`, `currPose`, signed `appliedDeltaYaw` (never reconstructed by subtracting wrapped yaws), instantaneous `linearVelocity` ($V_{\text{end}}$), and instantaneous `angularVelocity` ($\omega_{\text{end}}$).
- Define 2D horizontal rotation generator $J(x, y, z) = (-z, 0, x)$.
- **Entity release / jump-off / dispenser launch world velocity** (uses end-of-tick instantaneous velocities, NOT chord displacement, so a hard brake tick yields zero ship launch velocity):
  - `rEnd = toWorld(LocalVec(q.x, q.y, q.z))`
  - `vRelease = V_end + R_end * vLocal + omega_end * J(rEnd)`
- **World entity boarding local velocity** (exact inverse at contact pose):
  - `r = toWorld(LocalVec(q.x, q.y, q.z))`
  - `vLocal = R^T * (vWorld - V - omega * J(r))`

## 4. 5-Axis SAT & Multi-Box Resolution (`dev.litmus.airship.core.collision`)

### `OrientedBox2D` and `Sat5Axis`
- `OrientedBox2D.fromLocalAabb(Aabb3d localBox, ShipPose pose)` produces a Y-rotated OBB with world center, half-extents `(hx, hy, hz)`, and orthonormal horizontal axes `localX = (c, 0, s)` and `localZ = (-s, 0, c)`.
- `Sat5Axis.test(OrientedBox2D obb, Aabb3d worldBox)` tests exactly 5 candidate separating axes in fixed order:
  1. World `Y = (0, 1, 0)`
  2. World `X = (1, 0, 0)`
  3. World `Z = (0, 0, 1)`
  4. Ship Local `X = (c, 0, s)`
  5. Ship Local `Z = (-s, 0, c)`
- If any axis has separation `>= 0` (within `SHAPE_EPSILON`), returns `SatResult.separated()`.
- Otherwise returns `SatResult.colliding(WorldVec mtv, double penetration)` where `mtv` points from `worldBox` toward `obb` (moving `obb` by `+mtv` resolves penetration along the minimum-overlap axis).

### `MultiBoxResolver`
- Resolves a ship-attached entity `OrientedBox2D` against an ordered list of candidate `Aabb3d` world obstacles using fixed deterministic order and `maxIterations` (default `4`, valid range `1..8`).
- Each iteration applies MTVs for boxes with penetration `> CONTACT_SLOP`, updates total world correction, and stops early once an entire pass has no penetration `> CONTACT_SLOP`.
- Returns `ResolutionResult(WorldVec totalCorrection, int iterationsUsed, double maxResidualPenetration, ResolutionStatus status)`:
  - `CLEAR` (no initial overlap), `CONVERGED` (resolved within `CONTACT_SLOP`), or `PINCHED` (still penetrating after `maxIterations` — signals `entity` layer to escalate to push-back / detach / ship-step clip).

## 5. Section Occupancy Bitmap & Swept Broadphase

### `SectionOccupancyBitmap`
- Represents one `16 x 16 x 16` ship-local block section using `long[64]` (512 bytes payload, 4096 bits).
- Local coordinates `(lx, ly, lz)` in `[0, 15]` map to `bitIndex = (ly << 8) | (lz << 4) | lx`, word `bitIndex >>> 6`, mask `1L << (bitIndex & 63)`.
- Provides negative-safe section indexing helpers `sectionCoord(int blockCoord) = Math.floorDiv(blockCoord, 16)` and `localInSection(int blockCoord) = Math.floorMod(blockCoord, 16)`.
- Maintains `occupiedCount`, tight `occupiedLocalBounds` (recomputed lazily only when removing a boundary bit or on demand, cached via dirty flag), and `isEmpty()`.
- Conservative semantics: caller marks any block that is not strictly permanently non-colliding (e.g., air) as occupied; bitmap never stores `VoxelShape` references.

### `SectionBroadphase`
- Single-pose world AABB of a local section bounds `Aabb3d localBounds` under `ShipPose`:
  - Center: `a_w = pose.toWorld(localCenter)`
  - Half-extents: `hx_w = |c| * hx + |s| * hz`, `hy_w = hy`, `hz_w = |s| * hx + |c| * hz` (exact without transforming 8 corners).
- Swept world AABB over a step from `startPose` to `endPose` with signed angular step `deltaYaw` and ship max horizontal radius `rMax`:
  - Take `union(aabbAtStart, aabbAtEnd)`.
  - Expand `X` and `Z` by half-angle rotational sagitta margin `m = 2.0 * rMax * sin(abs(deltaYaw) / 4.0)^2` (never `1 - cos` to avoid catastrophic cancellation at small angles) plus `BROADPHASE_MARGIN`. Expand Y by `BROADPHASE_MARGIN` as well. For steps exceeding one revolution use a full diameter as the rotational margin.

## 6. `O(1)` Incremental Ship Stats & Performance Policy (`dev.litmus.airship.core.stats`)

- `BlockPhysicalProps(double mass, double lift, double thrustPower)` — immutable non-negative block contribution.
- `ShipPropulsionStats(int blockCount, int helmCount, double totalMass, double totalLift, double totalThrustPower)` — immutable snapshot.
- `IncrementalShipStats` — supports `O(1)` `onBlockAdded(BlockPhysicalProps, boolean isHelm)` and `onBlockRemoved(BlockPhysicalProps, boolean isHelm)` plus `recount(Iterable<...>)` for exact resync; guards floating-point drift on removal (clamps to `>= 0` when `blockCount == 0`).
- `ShipPerformancePolicy` — pure functional interface:
  - `evaluate(ShipPropulsionStats stats, double currentY, double rMax, boolean hasFuelOrFuelFree)` → `ShipPerformanceEnvelope(boolean canLiftOff, double maxAltitude, double maxLinearSpeed, double maxYawRate, double overloadDescentSpeed)`.
- Includes one clean reference implementation `DefaultShipPerformancePolicy` (configurable weights/caps, `0` descent speed when `totalLift >= totalMass && currentY <= maxAltitude`, bounded safe descent speed when overloaded or above ceiling, emergency low crawl speed when `hasFuelOrFuelFree == false`, all speed caps clamped under `RimSpeedLimiter`).

## 7. Class & File Structure

Layout under `core/src/main/java/dev/litmus/airship/core/`:

| Package | Types | Responsibility |
| :--- | :--- | :--- |
| `math` | `WorldPos`, `LocalPos`, `StoragePos`, `BlockPos3i`, `ShipBlockRef`, `WorldVec`, `LocalVec`, `WorldVel`, `LocalVel`, `Aabb3d`, `ShipTolerances`, `ShipPose`, `ShipTransform2D` | Strong-typed coordinates/vectors, `SE(2) x R` transforms, yaw wrap/lerp, render angle sign |
| `kinematics` | `RimSpeedLimiter`, `ShipMotionTick`, `VelocityTransfer` | Outer-rim speed clamping, substep count, instantaneous release & boarding velocities |
| `collision` | `OrientedBox2D`, `Sat5Axis`, `SatResult`, `MultiBoxResolver`, `ResolutionResult`, `SectionOccupancyBitmap`, `SectionBroadphase` | 5-axis OBB-vs-AABB SAT, fixed-order multi-box resolution, `long[64]` section cache & swept broadphase |
| `stats` | `BlockPhysicalProps`, `ShipPropulsionStats`, `IncrementalShipStats`, `ShipPerformancePolicy`, `ShipPerformanceEnvelope`, `DefaultShipPerformancePolicy` | `O(1)` incremental mass/lift/thrust tracking & performance envelope evaluation |

Implementation stages (split into commits of up to seven files with related tests):
1. `math` core types + `ShipPose` / `ShipTransform2D` + golden numerical tests.
2. `kinematics` (`RimSpeedLimiter`, `ShipMotionTick`, `VelocityTransfer`) + tests.
3. `collision` (5-axis SAT + `MultiBoxResolver` + `SectionOccupancyBitmap` + `SectionBroadphase`) + tests.
4. `stats` (`O(1)` incremental stats + default policy) + static architecture guard test (verifying zero forbidden imports in `:core`).

## 8. Golden Acceptance Test Matrix

All tests live in `core/src/test/java` and must pass via `./gradlew :core:test`:

| ID | Case | Acceptance Criterion |
| :--- | :--- | :--- |
| `T01` | $10^7$-tick continuous rotation drift | Stationary entity `LocalPos` remains bit-for-bit identical across $10^7$ pose updates; `toLocal(toWorld(q))` stays within `1e-11` at `r = 128` |
| `T02` | Origin vs 30,000,000-block parity | Relative world offsets `toWorld(q) - pose.origin` at `(0, 64, 0)` and `(30_000_000, 64, -30_000_000)` agree within `1e-9` for the cardinal golden case (additional arbitrary rotations allow half a world-coordinate ULP plus arithmetic rounding); camera-relative double subtraction preserves local precision |
| `T03` | `±pi` wrap & render sign golden table | `0° / 90° / 180° / 270° / 359° -> 1°`: `toWorld(0,0,1)` matches `(0,0,1)`, `(-1,0,0)`, `(0,0,-1)`, `(1,0,0)`; `lerpYaw(359°, 1°, 0.5) == 0°`; `renderRotateYRadians(yaw) == -yaw` |
| `T04` | Hard-stop jump-off (no chord slingshot) | Ship moving fast on tick `t-1` stops completely on tick `t` (`V_end = 0, omega_end = 0`): `VelocityTransfer.releaseVelocity` equals `R_end * vLocal` with zero residual ship velocity |
| `T05` | Boarding/release velocity round-trip | At arbitrary `V, omega, yaw, q`, `boardingLocalVelocity(releaseWorldVelocity(vLocal))` recovers `vLocal` within `1e-12` |
| `T06` | Rim-speed clamp & turning radius | At `rMax = 128`, excessive `(deltaWorld, deltaYaw)` is uniformly scaled so `||Δw'|| + rMax*|Δθ'| <= 0.8 + 1e-12`, ratio `||Δw'|| / |Δθ'|` is preserved, and `substeps <= 2` |
| `T07` | 5-axis SAT at 0° and 45° | Exact separation and MTV on all 5 axes; moving OBB by `+mtv` eliminates overlap; degenerate/non-overlapping touching boxes behave cleanly |
| `T08` | Multi-box dual-wall pinch convergence | Corner slide converges within `<= 4` iterations (`CONVERGED`); impossible opposing walls compressing an entity smaller than its width report `PINCHED` without oscillation or `NaN` |
| `T09` | Negative-coordinate section bitmap | Block coords `-1`, `-16`, `-17`, `0`, `15`, `16` map cleanly via `floorDiv`/`floorMod`; `long[64]` add/remove keeps `occupiedCount` and `occupiedLocalBounds` exact |
| `T10` | Swept broadphase containment | Over a rotating/translating step, sampled intermediate poses at `alpha in [0, 1]` for all 8 local section corners lie strictly inside `SectionBroadphase.sweptWorldAabb` |
| `T11` | `O(1)` incremental stats & degradation | Adding/removing wool, buoyancy cores, engines, and stone blocks matches full recount; fuel-free flag toggles crawl vs cruise; overloaded or above-ceiling ship outputs positive bounded descent rate |
| `T12` | Invalid input rejection | `NaN` / `Infinity` coordinates, inverted AABBs (`min > max`), and negative `rMax` throw `IllegalArgumentException` |
