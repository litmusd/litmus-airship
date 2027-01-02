# Phase 0B block support

Use a fresh disposable development deck with matching client and server.
Keep the fixture isolated. Test across the slot edge and at nonzero yaw.
The goal is vanilla simulation in storage, with projected effects in loaded
overworld space and no player stored in the Shipyard.

## Setup

Use matching development checkouts. The dedicated server can run here
with `./gradlew -PwithoutCarpet :fabric:runServer` in a fresh run directory.
Use a separate machine for `./gradlew :fabric:runClient`. The packaged
server JAR leaves probe mixins disabled. Join as an operator, stand still
in open space in a flat overworld and run these in chat. Wait for ticking
readiness after activation. Create the fixture just once per fresh world.

```mcfunction
/litmus_airship probe activate
/litmus_airship sync create
/litmus_airship sync start
/tp @s ~0.5 ~9.5 ~0.5 0 45
```

Test stationary first. Use `/litmus_airship sync run` for motion.
Check `/litmus_airship sync status` for capture failures. Stop the run
with `/litmus_airship sync stop` before resetting the world. Use a fresh
fixture for destructive tests. The slot is 16 by 16 with four layers
including the deck. In the server console, inspect a known storage cell
using `execute in litmus_airship:shipyard run data get block 8 129 10`
for a block entity or `execute in litmus_airship:shipyard if block 8 129 10 stone`
for a material. Do not teleport players into storage.

## Pistons

Place a sticky piston, a gold block in front and power behind. Cycle power
and verify both extension and pull. Repeat against terrain and the edge.
Both must prevent the extension. Verify a player can be pushed into clear
space. Repeat with a slime branch and a honey branch separated by air.

Dedicated loopback tests verified a player push, a blocked terrain push,
an edge refusal, a sticky gold pull and a slime side branch moving both ways.
Resolving before the retracting head was removed broke the first pull test.
The guard now consumes vanilla's resolved list after head removal.

## Fluids

Pour water into a basin. Pick the source back up with an empty bucket.
Fill a lower slab, then mine it and check the remaining water. Swim in
two stacked sources and check the air meter. Test lava against water.
At an edge expect falling droplets without a permanent overworld source.

Loopback tests confirmed pouring, collection, sideways spread, obsidian
formation and an empty cell outside the edge. Vanilla flow preferred the
open edge over an inward cell. Client liquid meshes and swimming still need
a graphical check. Body and eye depth use the player's center column.

## TNT and fire

Use only a disposable world. A blast can destroy real terrain. Place a dirt
block beside the hull and two adjacent TNT blocks on the ship. Light one
with flint and steel. Check the fuse in the overworld, chain reaction, hull
damage and destroyed dirt. Test fire on a separate deck.

Loopback verified those blast outcomes, rejected fire placement outside
the slot, waterlogged a slab and confirmed survival health fell to 16
on contact with ship lava. The two blast calculations use independent
vanilla occlusion and resistance in each space.

## Rails

Place a detector rail, then use a minecart item on it. Mount the cart and
turn 45 degrees. Verify the rail remains powered. Replace it with a powered
line backed by a solid block to launch the cart off the deck.

The loopback player remained mounted. Starting at (0.5, 2.5), the cart
reached (-1.414, 2.121) after a 45 degree turn. The detector stayed on.
After launch both passenger and cart crossed the edge and fell together.
Visual interpolation, powered slopes and specialty carts need further checks.

## Menus and storage

Loopback opened stonecutter, loom, cartography, enchanting and grindstone
menus and toggled a trapdoor. A survival player placed a red shulker with
seven diamonds and saw all seven in its menu. Creative mining produced one
packed box with exactly seven diamonds. Check visual facing on the client.

## Additional checks

- Drop sand onto a lower layer, then gravel through an opening. Expect
  settled sand and a single overworld gravel item. Place a bed with room
  for both halves and try again across the boundary. Check that the failed
  placement consumes nothing.
- Insert and read a book on a lectern. Cross a tripwire and watch its
  powered state. Put a diamond in a dropper facing out at the edge and pulse
  it once. Check the slot emptied and one item appeared outside.
- Edit a sign and reconnect. Check the text survives and the orientation
  follows the hull. Build a level-one beacon on nine gold blocks and select
  Speed. Move beyond its range and check the effect expires.
- Fill a cauldron with a water bucket, light a candle and place and collect
  powder snow. On separate disposable decks, charge an anchor with glowstone
  and use a stick on it, then detonate a TNT cart beside a dirt target.

Loopback checks verified gravity outcomes, both bed halves, lectern insertion
and opening, tripwire power, dropper output, saved sign text after a new
session and rejection of a duplicate reply, beacon Speed, cauldron filling,
candle lighting, powder snow pickup and both blast types. Graphical checks,
range expiry and every placement orientation remain manual.

## Coverage limits

The Fabric test writes `fabric/build/reports/ship-blocks.txt`. It checks
852 of 863 vanilla block items for palette eligibility and round trips all
their states. The 11 excluded items are bedrock, barrier, light, three
command blocks, end portal frame, jigsaw, spawner, structure block and
structure void. This audit does not exercise every item placement, use,
drop, renderer or interaction with mobs.

Bed sleeping and respawn are pending. Overflow is a droplet effect only.
Special dispenser actions beyond the supported output list remain guarded.
Detached client models do not reproduce every animation, orientation or
banner pattern. Verify client visuals, swimming, slopes, specialty cart
inventory transfer and any automation intended for real use separately.
