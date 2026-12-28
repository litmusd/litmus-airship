# Litmus Airship

Standalone Fabric 1.19.4 airship mobile-base mod (`modId = litmus_airship`, package `dev.litmus.airship`). This project has zero build or runtime dependency on `litmus-server`, `litmus-engine`, or `litmus-controller`; future Litmus integration discovers optional APIs from the bridge side.

## Build and Verification

From this repository root:

- Pure core unit tests (fast, no Minecraft runtime): `./gradlew :core:test`
- Full build (compile common + client + package jars + core tests): `./gradlew :core:test :fabric:build`
- Dev server / client launch (disposable test worlds only): `./gradlew :fabric:runServer` / `./gradlew :fabric:runClient`

Never touch existing survival worlds or commit local `run/` artifacts.

## Architecture and Module Boundaries

- `core/` is pure Java 17 and must remain completely free of Minecraft, Fabric, Mixin, Carpet, JOML, and Netty imports. Keep strong-typed three-space math, `SE(2) x R` transforms, rim-speed kinematics, 5-axis SAT, `long[64]` section occupancy & broadphase, and `O(1)` ship stats policies here.
- `fabric/` uses Loom `splitEnvironmentSourceSets()`:
  - `fabric/src/main` holds common and server code (`shipyard`, `gameplay`, `entity`, `api`) and must never import Minecraft client classes.
  - `fabric/src/client` holds client-only storage, rendering, preview overlays, and local prediction.
- **Thin Mixin rule**: Mixin classes may only contain minimal 1-3 line delegation hooks into ordinary testable Java service classes. Never place business logic, math, or state machines directly inside Mixin classes.
- **No global mutable singletons**: Bind all runtime ship/session/render state to explicit server, level, or client lifecycle objects so single-player world switches never leak state.
- Keep Carpet strictly optional at runtime (`modCompileOnly` + dev `modRuntimeOnly`).

## Spec Coding Workflow

All implementation work in this repository follows `specs/constitution.md` and module-scoped living specs under `specs/`:

1. Read `specs/constitution.md` and the relevant module spec before proposing changes.
2. Before writing implementation code for a new module or substantial change, present a concise class/file blueprint (and Mixin hook list if touching `fabric/`) for review.
3. For deterministic domains (`core/`, state machines, wire protocols), write spec-driven tests first, then implement until green. For exploratory Minecraft 1.19.4 internals (rendering hooks, dimension lifecycle), run a minimal Spike first and then lock the verified contract back into the module spec.
4. Keep `specs/` lean and synchronized: one living spec per subsystem, updated in place when behavior changes. Never leave chronological append-only change logs or stale drafts in `specs/`.
5. Before each commit, audit the diff against `specs/constitution.md` (8 invariants, 3 numerical principles, anti-pattern blacklist, v1 veto list) and run `./gradlew :core:test :fabric:build`.
