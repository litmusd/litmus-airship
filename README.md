# litmus-airship

Lightweight Fabric 1.19.4 airship mobile-base mod designed for large multiplayer + AI-player survival worlds.

Architecture follows **Route B**: a dedicated server-side void Shipyard dimension, an independent client-side local chunk store and camera-relative renderer, continuous 360-degree yaw kinematics (`SE(2) x R`, no pitch/roll or general rigid-body physics), and local-frame entity attachment.

## Download from Forgejo

Every push triggers **Build Fabric mod** on Forgejo. Open **Actions → Build Fabric mod**
and select the successful run for the commit you want to test.
Download `litmus-airship-fabric` under **Artifacts**, extract the ZIP and put the
JAR in your Fabric 1.19.4 instance’s `mods/` folder alongside Fabric API.
See the [client probe instructions](docs/client-rendering.md#reproduce-the-cached-deck) to enable `/airprobe`.

## Toolchain

- Minecraft `1.19.4` (Mojang official mappings)
- Java `17`
- Fabric Loader `0.16.9` / Fabric API `0.87.2+1.19.4` / Fabric Loom `1.8.13`
- Carpet `1.4.101` (optional at runtime; dev runtime only)

## Module Layout

- `core/` — Pure Java 17 math, kinematics, 5-axis SAT collision, section occupancy/broadphase, and `O(1)` ship stats policies (zero Minecraft/Fabric dependencies).
- `fabric/src/main/` — Common/server Shipyard dimension, gameplay blocks, entity attachment, networking, and thin public Java API.
- `fabric/src/client/` — Client chunk store, `ShipLocalBlockView`, `ShipRenderManager`, assembly preview, and local riding/walking prediction.
- `specs/` — Versioned architecture constitution and module behavioral contracts.

## Commands

```bash
./gradlew :core:test
./gradlew :core:test :fabric:build
```

## Specifications and Design

- Architecture Constitution: [specs/constitution.md](specs/constitution.md)
- Phase 0A Core Math & Collision Spec: [specs/core-math.md](specs/core-math.md)
- Phase 0A-2 [Shipyard void dimension spike](specs/shipyard.md)
- Phase 0A-3 [Client rendering spike](specs/client-rendering.md)
- Phase 0A-4 [Shipyard snapshot and pose synchronization](specs/ship-sync.md)
- Phase 0A-5 [Live Shipyard updates and unloading](specs/ship-updates.md)
- Phase 0B [Player attachment and cabin collisions](specs/entity-attachment.md) and [deck, cabin and dock test instructions](docs/entity-attachment.md)
- Phase 0B-5 [Direct ship building and mining](specs/ship-editing.md)
- High-level Architecture & Roadmap (Outline): `litmus技术文档 / 自研轻量化飞艇模组（Fabric 1.19.4）架构设计与实施计划`

## License

Licensed under the [GNU Affero General Public License v3.0 (AGPL-3.0-only)](LICENSE).
