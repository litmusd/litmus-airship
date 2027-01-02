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

The original cabin test used a fixed open door. Phase 0B-9 enables door use.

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
   in both directions without jumping. Return to the deck before testing
   motion. Leave room and health for a fall.

### Phase 0B-4 — Approach and back away

For an east dock, run `/litmus_airship sync shift 2`. Reverse all shift
signs for a west dock. Check `/litmus_airship sync status` for
`blocked=terrain`. The deck should stop at or just short of the edge.
Try `/litmus_airship sync yaw 45` and check that the corner stops before
entering the dock. Use `/litmus_airship sync shift -5` and wait two seconds
for clearance. Try the turn again. It should now complete in open space.

### Phase 0B-5 — Build while moving

1. With the matching client build, use `/give @s minecraft:stone 32` and
   `/give @s minecraft:diamond_pickaxe`. In survival, aim at an outlined
   deck block a couple of blocks away. Right-click with stone in the main
   hand. Expect one stone consumed and a solid block on the ship.
2. Hold left-click with the pickaxe until the block disappears. Verify
   tool wear and a cobblestone drop. In creative, check instant breaking
   and unchanged stack counts. Avoid mining the floor under your feet.
3. Build a short wall and walk into it. Try placing a block inside yourself
   or beyond the deck edge. Rejected placements should cost nothing.
   Repeat during `/litmus_airship sync shift -3` away from an east dock or
   during a clear turn. The wall and selection outline should follow the deck.
4. Use `/litmus_airship sync pause` and land safely before
   `/litmus_airship sync stop` and `/litmus_airship probe release`.
   The dock and Shipyard edits persist. Skip creation on a repeat run.

### Phase 0B-8 building checks

Use matching client and server jars with the v4 geometry channels. The deck
still allows three layers above its floor within a 16 × 4 × 16 volume.

1. In survival, place cobblestone two blocks away. Place one torch on top
   and one on the side. Each placement should consume one item. Walk through
   the torches and mine the cobblestone from an exposed face with a pickaxe.
   Both torches should detach and drop with the cobblestone.
2. At night, compare the deck before and after placing a torch near a section
   seam (local X or Z zero). Check the glow across the seam and through glass.
   Hang a lantern under a ceiling, turn the ship and remove the ceiling.
   The light should follow the ship and disappear on removal. This lighting
   affects ship blocks only. Overlapping stained glass can show sorting artifacts.
3. Place planks, bricks, wool and stained glass. Attach logs to a side and
   the top and check the axes. Try bottom and top slabs, merge two matching
   halves, climb stairs and check corners and fence connections after a turn.
   In a floor opening, place a bottom slab against the lower half of a side.
   Land half a block below deck level and step back up.
4. Try sand and TNT. Expect a reason on the action bar and
   unchanged inventory. Try a torch under a ceiling and on a bottom slab.
   Both should be rejected. Fluids and block entities remain unsupported.

A disposable dedicated server with a loopback protocol client accepted
cobblestone and a north-facing wall torch, consuming one of each. Breaking
the support sent one two-cell delta, dropped cobblestone and returned the
torch through pickup. Sand stayed at four with an action bar rejection.
The server also confirmed a standing torch in the expected Shipyard cell.

### Dedicated server verification on January 1, 2027

Before hull collision was enabled, a loopback protocol client crossed the seam at X = 8, stayed at X = 8.4
during a 45° turn and returned to ship support at X = 7.6. Resuming the
orbit transferred the player back to world support. In a second run the
player stopped at X ≈ 7.666 beside the gold wall at X = 8. Repeating dock
installation failed safely. The server also completed a turn from 7° to −10°.

With hull collision enabled, an east dock at X = 8 blocked the first
turn. A two-block retreat followed by a four-block approach stopped the
pivot at X = 0 and the rider at X = 0.5. The server consumed one of four
stones, accepted mining with one durability point used and published another
placement between motion samples 44 and 45. The trial used protocol packets.
Mouse controls and visual alignment need a graphical client.

### Phase 0B-6 — Sneaking, mining feedback and dropped items

Use matching client and development server builds. In survival, move into
open space away from the dock before testing turns.

1. Hold Shift and walk forward and diagonally. Approach a free edge and a
   one-block hole. Expect slow walking and a stop before losing support.
   Repeat on a turn, then check a level dock crossing in both directions.
2. Place stone two blocks away on intact flooring. Start mining by hand
   to see the cracks clearly. Release attack halfway through, then switch
   targets. The old cracks should disappear. Finish with a pickaxe and
   check the break sound, particles and cobblestone. A second player using
   `/litmus_airship sync watch` should see the same progress.
3. Stand clear of the drop. Press Q to throw another stack toward a cabin
   wall. Use `/litmus_airship sync shift 3` and, after the shift stops,
   `/litmus_airship sync yaw 90`. Resting items should stay on their local
   blocks. Walk over one to pick it up. Remove support below another to
   check that it falls. A drop over open air can fall through immediately.

A dedicated server trial with a protocol client received stages 0–9 and a
clear. Cobblestone stayed at Y = −51 through a three-block shift and 90°
turn, then fell to Y = −60 through an opening. Two stone items merged and
were picked up together. A gold block item fell on ticket release. These
checks did not exercise a graphical client or real keyboard input.

### Phase 0B-7 — Approaching from outside

Use a matching client and development server. Start a fresh deck in open
space without a dock. Stay subscribed with `sync start` or `sync watch`.

1. In creative flight, rise into the underside of an intact block and
   hold jump. Your head should stop at the lower face. Try descending from
   above and approaching the deck edge sideways at floor height.
2. Break one floor block. Fly up through the center of the opening. Repeat
   offset toward a solid neighbor and check that the neighbor blocks you.
   Spectator mode should still pass through the intact deck.
3. In creative flight hover just east of the deck with your feet level
   with the floor block's side. Run `/litmus_airship sync shift 2`. Expect
   a push without changing your heading. Repeat near a stationary wall
   above floor level. If there is no safe space for you, `sync status`
   should report `blocked=player blocked by terrain`.
4. Check a turning corner with `/litmus_airship sync yaw 15`. Then switch
   to survival, land on top and confirm normal walking and attachment.

In a dedicated server packet trial the deck bottom was Y = −52. Creative
flight reached feet Y = −53.8. Further ascent was rejected until the cell
was opened. A wall at X = 9 stopped the pivot at X = 0.375 with the player
at X ≈ 8.675. Removing the wall allowed a further one-block push. A 15°
turn preserved flight and a subsequent survival landing registered support.
The trial did not measure camera smoothness on a graphical client.

## Phase 0B-9 — Vanilla block use on the moving deck

Use the same v4 build on the development server and remote client. Start a
fresh deck in a disposable world using the flat deck instructions above.

1. Place an oak door with two clear cells. Open and close it with an empty
   hand. Try holding a building block, then sneak while using it to place
   against the door. Break its upper half and check for one door drop.
2. Mount a lever on a redstone lamp. Toggle it twice and check the delayed
   shutoff. Remove the lamp and check that the lever drops.
3. Use a crafting table, craft an item and have a server operator run
   `litmus_airship sync yaw 45` while the menu is open. Check crafting
   still works. Have the operator teleport you out of range and check that the menu closes.
4. Place a single chest with clear space above it. Check the latch faces you.
   Shift-click seven items into the chest. Reopen it, move the ship two
   blocks, transfer them out and back, then close the menu and mine the chest.
   Check the chest and all seven items drop once on the deck.
5. Have another player run `/litmus_airship sync watch` while a chest is open.
   Both players should see an open lid. Open it from both sides, move an
   item between players via the chest and close one menu. The lid should
   stay open until the last player closes the menu. Try resync with only
   one opener. The fresh snapshot should show the chest closed.
6. Open another chest and stop sync. Expect immediate menu closure. Verify
   ordinary overworld crafting and chest interactions after stopping.

Two loopback protocol clients verified the following in disposable worlds.

- Both halves of a placed door opened together. The lever switched a lamp
  on and off and dropped when its support was removed.
- A player crafted four planks from one oak log during a 45° turn. A chest
  placed at that angle faced local north. Moving out of range closed the
  crafting menu.
- After a two-block shift, seven diamonds moved out of a chest and back.
  Breaking the chest left one seven-diamond stack on the deck and no stack
  in the Shipyard. A second viewer received inventory changes and withdrew
  the same quantity in a separate shared chest trial.
- The second client received the current lid state on joining. The last
  close cleared the lid. Resync closed the menu without replaying a stale
  open event. Graphical verification still requires a remote Fabric client.

## Phase 0B-10 — Storage and workstations

Use matching Phase 0B-10 builds on both devices. The geometry channel is
still v4. Start a flat deck in the disposable development world. Try the
following with the ship stationary, then have an operator turn it by 45°
while a menu is open.

1. Place two adjacent chests facing the same way, with air above both.
   Open each end. Expect six inventory rows, a centered latch and both
   lids moving together. Put distinct stacks in the first and last rows.
   With a second watcher looking inside, mine one half. Their menu should
   close. Check the remaining chest has three rows and retains its stack.
   Only the removed half and its own items should drop. Check ordinary
   overworld chests and chest item models as well.
2. Sneak to place a downward hopper on a barrel. Aim at its rim to open
   the hopper. Insert three diamonds. Expect three in the barrel and none
   in the hopper after a few seconds. Loose item pickup is outside this test.
3. Smelt raw iron with coal in a furnace and a blast furnace. Cook raw pork
   in a smoker. Watch the lit models, progress bars and output. Mine a
   furnace containing items and check the contents and pending XP.
4. Put blaze powder, a water bottle and nether wart into a brewing stand.
   Check the bottle model, progress and resulting awkward potion.
5. Place an anvil on a full block. Rename an iron pickaxe in survival with
   ten levels. Check that nine remain. Remove its support and check that
   the anvil drops as an item. At a smithing table, combine a diamond sword
   and a netherite ingot using the 1.19.4 recipe.

Dedicated server trials used disposable worlds and loopback protocol clients.
All workstation menus opened. The furnace returned iron ingots, a hopper
supplied three diamonds to a barrel, brewing produced an awkward potion,
renaming cost one level and smithing produced a netherite sword. A furnace
with seeded recipe history returned 35 XP and seven ingots. In a two-player
split test the observer's menu closed, seven diamonds dropped and four
gold ingots remained in the surviving chest. During an orbit the blast furnace
produced an iron ingot and the smoker produced a cooked porkchop. The player
retrieved the cooked porkchop through the still-open menu after a full turn.
Graphics and visual timing still need the remote client check.

## Phase 0B-11 — Redstone and automation

Use matching development builds with a flat disposable deck and the v4
geometry channel. Keep the piston experiment on a separate fixture. Keep
the space outside the storage slot empty. This stage uses the isolated
Shipyard for vanilla circuit ticks and projects sensor contacts and output.

1. Connect a lever through dust and a repeater to a lamp. Cycle the repeater
   delay, toggle the lever and break the dust. Check the lamp follows with
   a delay. Try a stone button and watch it release. Mount a redstone torch
   on a wall and mine the wall. Check that one torch drops on deck.
2. Read a barrel with a comparator. Change its contents and toggle subtract
   mode. Point an observer at a block you can change, with its output facing
   a dropper. Let the placement pulse settle before counting subsequent pulses.
3. Walk onto and off a stone plate wired to a lamp. Throw an item on a wood
   plate and then a light weighted plate. Check the weight with dust. Repeat
   after a 45° turn. Check that standing in a door swing blocks a powered
   transition, then move away and cycle the power again.
4. Open a dropper and insert two ingots. Pulse once facing a barrel and
   verify one ingot in each inventory. Repeat facing off the edge and check
   that a single item appears in the overworld. Test an arrow dispenser
   before and after a 90° turn. A water bucket should remain in place with
   an unsupported-action hint. Avoid shooting toward players or builds.

Dedicated server checks with a loopback player covered dust, repeater and
lamp propagation, button release, comparator mode and removal, door
obstruction, stone, oak and light weighted plates, observer pulses, the
dispenser menu and rotated arrow output. An edge test initially transferred
to a foreign barrel. Intercepting the outward dropper tick before inventory
lookup kept the barrel empty and produced one overworld item on retest.
A neighboring internal barrel still received one ingot. Graphical checks
and projectile impacts against moving ship geometry remain outside this trial.
