# Phase 0A-2 verification

Scope is one development fixture in a dedicated Shipyard, with no production activation policy.
Use disposable worlds only. The server was bound to loopback with seed 345321,
view and simulation distances 3, Java 17, Minecraft 1.19.4, Loader 0.16.9,
Fabric API 0.87.2, litmus_airship and no Carpet (`-PwithoutCarpet`).

## Isolation

In fresh yard-a the server resolved litmus_airship:shipyard separately.
A temporary vanilla forceload at (0,0) reported `sections=16 nonEmpty=0 structures=0`
before writes. Removed that ticket and stopped cleanly. The overworld control
(3,129,3) was air. Random tick speed was 3 and mob spawning enabled.

## Active simulation

- SY01 and SY07 — Excluding the dimension resource in a temporary Gradle run
  produced "Shipyard unavailable" on activation and creation. The overworld control
  remained air. A non-operator protocol client in the overworld received
  `command.unknown.command`. Console create before readiness and duplicate create
  were refused. The fixture was absent after the unauthorized attempt.
- SY03 baseline — In yard-a at ticks 965–7000, 80 lit hydrated wheat plants
  remained at age zero. The overworld control grew. Mapped 1.19.4 bytecode
  gates tickChunk behind ChunkMap.anyPlayerCloseEnoughForSpawning.
- SY02–04 — In fresh yard-final, activation at tick 251 yielded 25 full chunks
  and nine block-ticking chunks within 7 × 7 for one radius-2 region ticket.
  Zero players in Shipyard. Repeater input 293, output 301. At tick 521 the
  furnace had produced one iron ingot, 80 plants had total age 3, light 13,
  moisture 7, and 266 proximity bypasses were counted. Shipyard rain was false
  while overworld rain was true. The development hook excludes Shipyard from
  NaturalSpawner.spawnForChunk. The void biome has an empty spawn list.
