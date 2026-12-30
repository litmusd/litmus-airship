# Live ship updates

Fabric 1.19.4 experiment. Capture one loaded fixture per ready tick, publish ordered geometry independently of motion, then verify rendering, mechanisms and range transitions. No new hooks or dependencies.

## Connecting from another device

Download the matching Forgejo build artifact `litmus-airship-fabric`. Extract the mod JAR into the Minecraft 1.19.4 Fabric profile’s `mods` folder alongside Fabric API. Replace any older copy. Ship synchronization registers automatically without Gradle or JVM flags on the client. The optional `/airprobe` command controls a separate synthetic scene.

Run the development server with `./gradlew -PwithoutCarpet :fabric:runServer` in a disposable world. Connect from the launcher using the server address. With permission level 3 or higher, follow the [fixture workflow](../specs/ship-sync.md#1-fixture-and-operator-workflow). Joining alone does not enroll a viewer. Use `/litmus_airship sync watch` for an existing run and move within 64 blocks of the pivot.

## Unit evidence

5a covers signed indexing, immutable capture data, no-op publication and multiple changes without motion. The probe switches from the legacy deck to the volume with the v2 sender in 5b.

5b covers stationary ticks, absent viewers, same-tick entry, targeted resync, exact network bytes, ordered indices, malformed lengths and full-volume deltas through the maximum revision. The first end-of-tick scan initializes revision zero. Start reports pending until this scan validates.

## Client evidence

Java 17, Fabric 1.19.4 Loader 0.16.9, loopback dedicated server, Xvfb and software OpenGL. Ran Gradle with -PwithoutCarpet and separate disposable run directories for :fabric:runServer and :fabric:runClient using cached assets (-x :fabric:downloadAssets). From the console used litmus_airship probe activate, waited for ticking, then sync create. Ran sync start and sync run as RenderTester with pivot (0.5,68,0.5) and spectator camera at (0.5,86,4.5), pitch 90.

![Gold, air and restored stone during orbit](rendering/ship-updates.png)

SU01–03 on run eb1cf682. Executed the three setblock commands from the spec. Revisions 1–3 appeared at frames 123, 169 and 211 with 5, 6 and 7 cumulative builds and uploads. One snapshot, three one-cell batches (37 bytes each by codec), 30 poses. Same-tick gold then stone at (4,128,4) plus gold at X 5 and 6 gave revision 4, one additional batch (40 bytes by codec), eight builds. At tick 266 the mean scan took 33,794 ns over 280 samples. The temporary simulation observer ran outside this measurement.

Setting gold at (7,128,12) dirtied local sections (-1,0,0) and (0,0,0). At (7,128,7) all four were affected, including (-1,0,-1) and (0,0,-1). Counts rose to 10 then 14 builds. Filling (0,128,0) through (7,128,7) with air then stone gave 18 then 22 builds, 17 then 21 uploads, three then four live buffers. Section keys inferred from halo tests and positions.

SU04 used malformed input unit tests and live sync resync. At tick 734 one snapshot and eight batches had been sent. Resync closed four buffers at frame 4411 and bootstrapped revision 8 at tick 735. Stop closed all four again. SU07 motion from frames 1835 to 4001 advanced from 298 to 664 poses while builds and uploads stayed at 22 and 21.

SU05 used temporary end-of-tick observation of the seven cells in the spec. The observer was removed after measuring. Unit tests exercise 20 held ticks with continued poses, deferred subscriptions, settled publication, initial rejection and timeout at tick 21.

## Mechanisms and two clients

![Unlit, powered, extended and retracted fixture](rendering/ship-mechanisms.png)

On run 5feed6f3, placed redstone_lamp at (4,129,4), piston[facing=east] at (7,129,4), gold at (8,129,4) and air at (9,129,4). Used Shipyard setblock to alternate redstone_block and air at X 3 then 6 on this row. The lamp switched models and then dimmed after power removal (revisions 1–3). Each piston action produced one settled revision (4 and 5), with gold remaining at X 9 after retraction. The five deltas totaled 203 bytes. Builds and uploads progressed through 4, 5, 6, 7, 9 and 11. Dirt at (1,130,2) rejected an initial capture and stopped a subsequent active run with local (-7,2,-6) and the block name in chat. Timeout was simulated in tests.

SU06 used a stationary pivot at (0.5,68,0.5) and teleported RenderTester vertically above it. At Y 147 the viewer remained visible. Y 148 closed all buffers. At Y 134 a gold edit advanced revision to 6 while geometry bytes stayed at 1,291. Returning to Y 132 restored four buffers at revision 6. Repeating Y 148 and 132 yielded two stops and three starts in total. Teleports produced vanilla movement warnings.

Started the orbit, enrolled GuestTester via sync watch and ran sync resync as RenderTester. GuestTester joined at tick 28 and kept drawing while RenderTester restarted at tick 35. At tick 785, 1,125 scans averaged 20,323 ns including capture and validation, excluding diff and delivery.

| Viewer | Starts | Deltas | Geometry bytes | Poses (56 B) | Stops (16 B) |
| --- | ---: | ---: | ---: | ---: | ---: |
| RenderTester | 4 | 5 | 4555 | 784 | 3 |
| GuestTester | 1 | 0 | 1088 | 757 | 0 |

SU07 on GuestTester reached 4,501 frames and 762 poses with four builds and uploads. F3+T on RenderTester rebuilt from retained data (four to eight builds and uploads, one interpolation gap). Disconnecting GuestTester and switching RenderTester to the Nether closed both scenes at zero live buffers. At tick 819 the server had zero viewers. Returning required watch, which bootstrapped at tick 854. Probe release closed all buffers at frame 1,177.

The live trials preceded the final guards for a closing connection, deferred entry in the hysteresis band and a completely occupied eastward piston path. These edge paths have separate regression tests. The protocol tests cover malformed payloads without injecting corrupt traffic into Minecraft.

## Final regression

Run 11f360a1 repeated SU01 and SU02 after review fixes. Gold and stone on the same cell within one tick left revision zero and 1,088 bytes. The 80/64 crossing closed the scene and reloaded it, giving 2,176 bytes. Gold, air and stone during motion brought that to 2,287 bytes in three deltas with one build and upload each. Piston extension and retraction brought the total to 2,376 bytes. Two gold writes at X 5 and 6 in one tick produced exactly 40 more bytes and one build at frame 1,656. Disconnect closed all buffers at frame 1,732.

Independent read-only Codex processes reviewed each stage after the built-in review agents failed to initialize. Corrections included pending initial capture, active UUID checks, piston containment, range transitions during settlement and avoiding delivery to closed connections. The required built-in review remains outstanding.
