# Phase 0A-4 verification

Scope follows the [ship synchronization spec](../specs/ship-sync.md). One immutable server deck drives the existing renderer. Live edits and interest management remain in 0A-5.

## SS01 and coordinate mapping

The common codec uses fixed-size big-endian payloads. Golden vectors check UUID order, signed doubles, tick, yaw and the complete palette. Tests cover invalid lengths, negative ticks, nonfinite values, invalid palette bytes, defensive copying and all 256 signed deck coordinates.

The full Gradle build passed after adding deck value equality, a shared block palette and invalid pose tests. A separate self-review and advisory Gemini Helium review covered the codec. The required built-in reviewer failed during initialization before reading files.
A separate read-only Codex process completed the independent review. Added both directions of all four Minecraft palette mappings and rejection of air, dirt and chests in response.

## Server fixture and subscriptions

Development registration reuses the level-owned Shipyard probe and its permission-3 command root. The fixture reads the already loaded target. The immutable run owns an independent clock and sends one shared pose per tick. Unit tests exercise stationary startup, 360 ticks, a second subscriber at tick 90, duplicate watch and removal.

SS02 ran on a disposable flat dedicated server on loopback with Java 17, Fabric 1.19.4 and `-PwithoutCarpet`. Both `sync start` and `sync create` refused before activation. After `/litmus_airship probe activate`, status showed loaded and ticking. The first `/litmus_airship sync create` succeeded and the second refused a nonempty chunk. Console start without a player and run before start both failed. Prepared SS03 with the following server command in that disposable world.

```mcfunction
execute in litmus_airship:shipyard if block 0 128 0 minecraft:red_concrete run setblock 0 128 0 minecraft:blue_concrete
```
Independent Codex review identified a disconnect callback that could send after closure. Split silent removal from connected stops. Regression tests cover silent disconnect, ticks without viewers, resubscription, repeated stop and all per-tick yaw and rim bounds. Full build passed.
