# Phase 0B block support

Use a fresh disposable development deck with matching client and server.
Keep the fixture isolated. Test across the slot edge and at nonzero yaw.
The goal is vanilla simulation in storage, with projected effects in loaded
overworld space and no player stored in the Shipyard.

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
