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

## SS03–06 client observations

Ran the development server and client with `./gradlew -PwithoutCarpet :fabric:runServer` and `./gradlew -PwithoutCarpet :fabric:runClient` using separate disposable run directories, Fabric Loader 0.16.9, Xvfb and software OpenGL. The server listened only on loopback. Used the spec's permission-3 commands, with the server console executing player commands as the connected spectator. The synthetic probe was off during the measurements.

**SS03.** Capture refused both a chest and dirt at a surface cell. Restoring stone allowed start. With player feet at (0.5, 60, 0.5), the received pivot was (0.5, 68, 0.5). Viewed from above and from the side, the yellow +Z arrow and server-only blue corner were visible. Inspection confirmed that only the local store receives cells. No vanilla cache mutation or overworld write occurs in the sync path.

![Stationary capture and moving deck from a second angle](rendering/ship-sync.png)

**SS04.** After `sync run`, server status at tick 565 showed one snapshot and 565 poses. Client counters below show 3,000 moving frames with no new builds or uploads. F3+T then rebuilt four sections from retained data. The reload stalled rendering long enough for one gap, handled by snapping to the newest sample.

| Event | Frames | Poses | Builds | Uploads | Draws | Live buffers |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Motion | 2,001 | 32 | 4 | 4 | 8,004 | 4 |
| Motion | 5,001 | 540 | 4 | 4 | 20,004 | 4 |
| Resource reload | 5,501 | 627 | 8 | 8 | 22,004 | 4 |
| Disconnect | 6,335 | 768 | 8 | 8 | 25,340 | 0 |

**SS05.** The server continued with zero viewers. Reconnected and ran `sync watch` twice at tick 2,595. The received UUID and sample matched server status. Total snapshots rose from one to two and stayed there. A second simultaneous subscriber is covered by the server test. This experiment used one real client.

**SS06.** Changing to the Nether released all buffers after 1,091 frames. Watch was refused there. Returning to the overworld required a fresh watch. Stop released the buffers, repeated stop was harmless and start supplied a new UUID at tick zero. Teleports for camera positioning produced vanilla movement warnings. No validation settings were changed.

Independent Codex review found an overflow risk from extreme finite coordinates. The client now rejects those before replacing the scene. Added regression tests for invalid replacement, asynchronous identity checks, lifecycle transitions and asymmetric seam markers. On the updated client a second run reached 554 poses with one snapshot, four builds, four uploads and no gaps. Ticket release closed all buffers at frame 4,357 and unloaded the target the following tick. The separate `/airprobe` then showed nine live buffers and closed with zero. Reactivating and shutting down the server mid-run also closed all sync buffers.
