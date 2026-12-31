## Phase 0B-1 — Player movement on a flat deck

The [attachment specification](../specs/entity-attachment.md) covers a single
walking player in an unobstructed area. Use a fresh disposable world and matching
client and server builds. The server commands require the development environment
and permission level 3. The client automatically uses the synchronized scene.

### Reproduce

1. Follow the [fixture workflow](../specs/ship-sync.md#1-fixture-and-operator-workflow)
   through `sync start`. Stay in survival. The top is nine blocks above your
   original feet. On flat ground, use `/tp @s ~ ~9.5 ~` and let gravity land you.
2. Walk and jump. Check the server log for WORLD → SUPPORTED, followed by
   SHIP_AIRBORNE and SUPPORTED. Use `/litmus_airship sync run` to start the orbit.
   One degree elapses per server tick. Walk across tick 45, stand still for
   360 ticks, then jump. Compare the logged local landing coordinates.
3. Walk off the edge. Expect WORLD and a fall to terrain. Allow space and
   health for the fall. Use `sync stop` and start a new stationary run.
4. From the new start position, teleport with `/tp @s ~1.5 ~9.5 ~1.5`.
   After landing, remove the supporting cell with
   `/execute in litmus_airship:shipyard run setblock 9 128 9 air`.
   The player should fall through. Restore stone, repeat the landing, then
   use `/litmus_airship probe release`. Check for a fall and zero live buffers.

### Verification on December 31, 2026

Ran a loopback dedicated server and a Fabric 1.19.4 client using Xvfb,
software OpenGL, keyboard input and separate disposable run directories.
Both used `-PwithoutCarpet`. The client used cached assets. The flat world's
ground was at Y = −60 and the deck surface at −51. Flight checks stayed enabled.

* The first trial demonstrated stationary walking and jumping, moving jumps,
  edge departure, a one-cell hole and ticket release. Both removal cases ended
  at ground level. Long setup teleports produced vanilla movement warnings.
  Closing the first X window externally caused a BadDrawable exit after testing.
* Review found that repeated or skipped poses could distort departure velocity.
  The fixture now differentiates the prescribed orbit at the current yaw.
  Tests verify release speed, repeated and skipped samples, SAT corner rejection
  and loss of support. The live trial verifies departure, without measuring its
  instantaneous velocity.
* In the repeat trial, run fb3021ed, the player walked through tick 45 at
  Y = −51. After a moving jump the local landing was (3.726943, 1, 2.830811).
  A second jump after tick 393 returned to the same point to six decimals.
  Walking off at local X = −8.437 returned the player to Y = −60.
  Stop closed all four buffers. Both processes exited successfully.
* The second client session received 651 poses and recorded 206 tick gaps,
  zero rejected messages and four mesh builds. Network smoothing and
  two-client latency testing remain Phase 0C work.

### Implementation boundaries

Server subscriptions and the client session each own a movement instance.
Server updates use vanilla-accepted displacement since the last projection.
The client applies compensation after self movement using the current tick pose.
A displacement over two blocks on any axis clears an existing attachment as
an external relocation. Smaller corrections share the walking path. This
heuristic is for the test fixture. There is no custom movement protocol.

Only full collision blocks in the bottom layer provide support. The fixture
does not resolve walls, ceilings, steps or contact with overworld obstacles.
Do not run this experiment through terrain. The next slice should exercise
local collision shapes at doors, stairs and fences.
