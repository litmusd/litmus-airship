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

For the original Phase 0B-1 trial, only full collision blocks in the bottom layer provided support. The fixture
did not resolve walls, ceilings, steps or contact with overworld obstacles.
Do not run this experiment through terrain. See the cabin trial below.

## Phase 0B-2 — Test the cabin from a second device

Use matching builds on the development server and the remote Fabric client.
An older client cannot decode the six new block states. Use an isolated test
world, a level 3 operator or higher, survival mode and clear space overhead.
Keep offline development servers off public networks.

Run these commands in player chat. After activation, wait for ticking readiness
before creating the deck. Skip creation if you already have the pristine flat
deck. Stop any active run before installing the cabin. Installation refuses
changed floors or occupied space above the deck. Install once per fixture.

```mcfunction
/litmus_airship probe activate
/litmus_airship sync create
/litmus_airship sync cabin
/litmus_airship sync start
/tp @s ~0.5 ~9.5 ~0.5 0 0
```

Stay still between start and teleport. You should land facing south, centered
on the open door. Walk forward through it and into the back wall. Jump inside
to check the two-block ceiling. Return outside. Facing the entrance, look to
your right for the stairs and behind you to the left for the fence. Try both
directions on the stairs and jump against the fence. Run
`/litmus_airship sync run` and repeat during the orbit. After stopping and
starting again the pivot changes to the new start position. The cabin remains
in the Shipyard. Release the ticket with `/litmus_airship probe release`.

### Checks on January 1, 2027

The dedicated loopback server installed the cabin, refused a second installation,
and confirmed both door halves, the second stair, a connected fence and the roof
with vanilla block queries. The server then released the ticket and stopped.
Automated tests used the vanilla shapes for movement, including 0° and 45°
doorway crossings, a rotating wall, low headroom, stair support, roof boarding,
fences and deck exits. The full build passed 20 core and 45 Fabric tests.

Remote player movement and rendering still need a live client trial. The door
stays open. Terrain collision, block interaction and latency compensation remain
outside this experiment.

### Check ship-relative heading on the remote client

Board before starting the orbit. Face the cabin entrance, start the orbit and
leave the mouse still for one turn (360 server ticks). The entrance should
stay centered. Jump, look up and down, turn toward a different landmark and
repeat in third person. Walking forward should follow the new heading.
After walking off, the world heading should stay steady as the ship turns.

The client applies ship yaw once before movement. Vanilla look packets carry
the result. The view interpolates only the deck turn, so mouse movement remains
immediate. On a pose gap the turn follows the deck's snap. Automated tests
cover the angle and attachment logic. Live camera behavior needs a remote client.

## Phase 0B-3 — Cross between a ship and a stationary dock

Use a disposable overworld on a development server with a matching remote
client and permission level 3. The dock is permanent. Stopping synchronization
and releasing the ticket leave the smooth stone and gold blocks in the world.

1. Stand on a full block with open space overhead. Run
   `/litmus_airship probe activate` and wait for ticking readiness.
   Run `/litmus_airship sync create` once for a fresh deck.
2. Run `/litmus_airship sync start`, then `/litmus_airship sync dock`.
   The dock appears east or west of the deck. The command reports its inner
   corner and refuses an occupied site.
3. In survival, run `/tp @s ~ ~9.5 ~`. Walk across the middle of the seam
   in both directions without jumping. Stop on the dock and run
   `/litmus_airship sync yaw 45`. The player and view should stay fixed
   while the deck turns. Wait 45 ticks plus one hold tick.
4. Run `/litmus_airship sync yaw 0` and wait for the turn to finish.
   Board again, run `/litmus_airship sync resume` and jump off a free edge
   to check momentum. Allow room and health for a fall. On a separate pass,
   let the moving deck carry you toward the gold wall and check for clipping.
5. Use `/litmus_airship sync pause` and `/litmus_airship sync status`.
   Setting yaw to zero restores heading only. The orbit moves the pivot.
   Finish with `/litmus_airship sync stop` and `/litmus_airship probe release`.

### Dedicated server verification on January 1, 2027

A loopback protocol client crossed the seam at X = 8, stayed at X = 8.4
during a 45° turn and returned to ship support at X = 7.6. Resuming the
orbit transferred the player back to world support. In a second run the
player stopped at X ≈ 7.666 beside the gold wall at X = 8. Repeating dock
installation failed safely. The server also completed a turn from 7° to −10°.

These checks cover server movement. Camera motion, keyboard input and network
latency still need a remote client. The hull can pass through terrain. Only
the player's extra displacement is checked against loaded world shapes.
