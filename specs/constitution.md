# Litmus Airship Architecture Constitution

This document freezes the non-negotiable architectural principles, invariants, structural rules, and scope boundaries for `litmus-airship`. Every module spec, implementation blueprint, and code review must be audited against this file.

## 1. Tech Stack and Scope Lock

| Item | Frozen Constraint |
| :--- | :--- |
| Repository & Mod ID | `/home/potato/Projects/litmus/litmus-airship`, Mod ID `litmus_airship`, root package `dev.litmus.airship` |
| Minecraft & Loader | MC `1.19.4`, Java `17`, Mojang official mappings, Fabric Loom `1.8.13`, Fabric Loader `0.16.9`, Fabric API `0.87.2+1.19.4` |
| Coupling Boundary | Standalone gameplay mod; zero build/runtime dependency on `litmus-server`; Carpet `1.4.101` optional at runtime |
| Renderer Priority | Phase 0 to Stage 2 target MC 1.19.4 vanilla renderer via isolated `ShipRenderManager`; Sodium compatibility deferred to Stage 3 |
| Early Gate | Pause for real-world dual-client + simulated-latency review immediately after **Phase 0C** before starting Stage 1 |

## 2. Three Numerical Principles

1. **Spatial Separation**: `Ship Local` owns physical truth, `World` receives one-way projection, and `Camera-Relative` drives rendering.
2. **Temporal Unification**: One physics tick, one network snapshot, and one render frame each consume one single consistent ship pose.
3. **Error Isolation**: Rendering error never feeds back into physics; network quantization never feeds back into authoritative integration; world projection error never feeds back into local state.

## 3. Eight Architecture Invariants

1. Strictly separate `World Space`, `Ship Local Space`, and `Shipyard Storage Space`. All external references (beds, landmarks, public API) must use stable `ShipBlockRef(shipId, localBlock)` and never leak Shipyard storage slot coordinates.
2. Points, direction vectors, velocity vectors, and bounding boxes must use distinct transform semantics; never share a single untyped `transform(Vec3)`.
3. Rigid ship translation and rotation must keep ship-local terrain immutable: cruising or turning must never trigger full-ship chunk mesh rebuilds, invalidate local navigation paths, or re-sync ship chunks.
4. Broadphase bounding boxes only generate candidates and never make final physical decisions (attachment, detachment, collision, occlusion, and terrain avoidance must never rely solely on outer AABBs).
5. Terrain-avoidance hot paths must **never synchronously load or generate overworld chunks**, and unloaded chunks must never be treated as air.
6. Static ship mutations (placing blocks, piston extensions) and motion collision share the same external non-penetration invariant.
7. Never persist Shipyard storage coordinates as a player's or entity's saved physical position or respawn point.
8. Solve numerical stability through coordinate-frame design, hard kinematic rim-speed limits, and conservative broadphase — not through complex floating-point compensation or general rigid-body solvers.

## 4. Gameplay Architecture Boundaries (v1)

- **Three core functional blocks only**: `Airship Helm`, `Steam Buoyancy Core`, and `Steam Engine`. No separate water-only naval buoyancy mode in v1.
- **No pitch, roll, or tipping physics**: Buoyancy and thrust act strictly as `O(1)` incremental block statistics that govern takeoff eligibility, max altitude, acceleration/cruise limits, and controlled safe descent when overloaded or damaged.
- **Assembly & live editing**: Flood-fill from Helm with configurable natural-terrain blacklist tag + max block/slot bounds + client outline preview confirmation. Live building/breaking inside slot bounds is allowed with no real-time split/disconnect flood-fill; breaking the last Helm forces safe hover until replaced.
- **Control & Bot parity**: Direct helm piloting (`WASD` + vertical + cruise/hover lock + one-click smooth 90-degree integer-grid dock alignment, lightweight HUD only). Multiple helms per ship with per-helm priority preemption (same priority = first-come-first-served). Human inputs and future Carpet/Bot actions converge on one server-side `ShipControlCommand`.
- **Stage 1-2 vs Stage 3**: Stage 1-2 enforce ship-vs-terrain collision only; ship-vs-ship collision and carrier/sub-craft docking belong to Stage 3.

## 5. Structural Anti-Pattern Blacklist

These implementation patterns are explicitly forbidden:

- **No MC/Fabric imports in `core/`**: Enforced physically by Gradle module dependencies.
- **No `Mth.sin` / `Mth.cos` in physics or transform paths**: MC's 65536-entry `float` lookup table produces up to `0.0123` block error at radius `128`. Use `Math.cos` / `Math.sin` in `double` cached per pose.
- **No business logic in Mixin classes**: Mixins must be 1-3 line forwarding shells into testable Java services.
- **No global mutable singletons**: Bind runtime state to `MinecraftServer`, `ServerLevel`, or client session lifecycle.
- **No silent exception swallowing or test-hacking branches**: Never swallow errors in empty `catch` blocks or add special-case `if` branches solely to pass a unit test.
- **No single global epsilon**: Keep `SHAPE_EPSILON`, `BROADPHASE_MARGIN`, `CONTACT_SLOP`, `DETACH_MARGIN`, and `NETWORK_THRESHOLD` semantically separate.

## 6. Explicitly Vetoed v1 Over-Optimizations

Do not introduce any of the following in v1:
custom `sin/cos` lookup tables, small-angle Taylor approximations, quaternion SLERP, per-tick matrix re-orthogonalization, `BigDecimal`, global fixed-point coordinates, hand-written SIMD, global object pools, wholesale `StrictMath`/`Math.fma` conversion, LCP/PGS multi-contact solvers, Conservative Advancement / continuous-time SAT, cached `VoxelShape` references, or Phase 1 five-state crash-recovery WAL.

## 7. Mechanical Guard Enforcement

| Rule | Enforcement Mechanism |
| :--- | :--- |
| `core/` zero MC dependency | `core/build.gradle.kts` declares JUnit only |
| Server/client class isolation | Loom `splitEnvironmentSourceSets()` in `fabric/build.gradle.kts` |
| Space & vector type safety | Distinct Java `record` types (`WorldPos`, `LocalPos`, `WorldVec`, `LocalVec`, `WorldVel`, `LocalVel`) |
| No `Mth` / forbidden APIs in physics | Automated source/static guard test + pre-commit review checklist |
| Spec-to-code fidelity | Golden unit tests in `:core:test` + independent review pass before each milestone commit |
