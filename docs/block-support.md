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
At an edge expect a real stream that falls into the overworld. Use an
isolated test site. Water and lava can damage the surroundings.

Loopback tests confirmed pouring, collection, sideways spread, obsidian
formation and an empty cell outside the edge. Vanilla flow preferred the
open edge over an inward cell. Client liquid meshes and swimming still need
a graphical check. Body and eye depth use the player's center column.

### Bidirectional flow (0B-17)

The server samples exposed faces every five ticks, keeping the source in
its original space. Ordinary fluid ticks handle spreading, reactions and
decay. Each space can still generate sources under its own vanilla rules.
A recently supplied outlet ignores returning flow of the same type for
eight fluid tick intervals. New sources bypass this delay.

1. Place water at the east edge between three solid blocks so it can
   spill only east. Confirm moving water outside and falling water below.
   Run `/litmus_airship sync yaw 90`, wait for the turn to finish and
   verify the stream follows. Collect the source. Allow several seconds
   for the remaining stream to decay. Also try stopping the run.
2. Repeat with lava, allowing more time. Put a water source beside the
   lava outlet and check for obsidian. Try an external lava source at
   an empty side opening and verify that only flowing lava enters.
3. Put a solid roof above a hollow compartment. Direct an external
   waterfall onto the roof. Open a hole and repair it. Check that the
   cabin stays dry when sealed and drains after the repair.
4. In a disposable pool, surround a hollow stone cabin with source water.
   Breach its floor below the waterline and inspect the interior. Repair
   the hole and check that the ocean sources remain. Test air supply in
   survival with a second operator ready to close the hole.
5. Start far from spawn with the outlet loaded. Leave the area and use
   `execute if loaded` at the old outlet. Check the session remains active
   without forcing the destination chunk to stay loaded.

Loopback tests verified water leaving as level 1, falling as level 8,
a 90° turn with unchanged ship geometry, delayed drainage after source
removal and drainage on stop. Lava crossed both ways at level 2 and a
water source solidified ship lava into obsidian. A submerged floor breach
admitted water. The player air reading in a submerged cabin went from
300 to 266 after a roof breach and returned to 300 after repair. A distant
outlet unloaded while its session was active. An edit while terrain was
unavailable triggered the existing unsafe geometry stop.

The boundary samples cell centers. It transfers through air and liquid
cells only. Partial blocks and waterlogging across the boundary need more
coverage. The external water remains in the overworld behind a sealed
hull. Player body and eye contact are filtered, but rendering through
the hull and effects on other entities still need separate checks.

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

## Creatures and monster spawners (0B-18)

Use the setup above. Keep the floor intact and use a separate pen for
each test. Mobs stay in the overworld with normal AI and inventory.
Natural spawning in the Shipyard stays disabled. This does not change
normal overworld spawning.

1. In survival, use a cow egg on the deck. Check that one egg is consumed.
   Try another at an occupied point. Fence a pair of cows in and feed
   wheat. Try bones on a wolf. Turn with `/litmus_airship sync yaw 90`
   and translate with `/litmus_airship sync shift 2`. Check heading,
   pen collisions and drops. Repeat with fish in a water tank.
2. Place a five-block-wide, three-block-high wall with room around both
   ends. In normal difficulty at midnight, put a zombie on the other side.
   Check it walks around the wall before attacking. Use creative to recover.
3. As a creative operator run `/give @s minecraft:spawner`. Place the
   cage on deck, then use a zombie egg on it. Check the miniature rotates
   nearby and stops beyond the activation radius. Test at noon, midnight,
   in Peaceful and with spawn space filled. Verify no mob appears in
   storage with the console command
   `execute in litmus_airship:shipyard unless entity @e[type=zombie,distance=0..]`.
   The distance filter confines the selector to that dimension.
4. Switch to survival and try placing another cage. Expect refusal. Mine
   the original with a pickaxe and check for XP. Keep the ship stationary
   and stop nearby fluid edits during the test. Geometry revisions can
   invalidate a mining request.
5. At `/time set 3000` place two adult unemployed villagers near one
   lectern. Expect one librarian. Add a composter for the second villager.
   Turn the ship and remove the lectern before trading. Check the librarian
   loses the job. In a separate test exhaust a trade and check restocking
   during work hours.

### Dedicated server results

Loopback tests verified survival egg consumption, two cows breeding, a
zombie detour and attack, a hovering bee pushed by the hull, and a cow
and cod following a two-block shift and 90° turn. The cow's yaw reached
90°. One lectern produced one librarian. A composter produced a farmer.
Both kept their jobs through 45° and the untraded librarian lost the
profession on removal.

A creative operator configured a cage after survival placement was
rejected. The delay paused at range. A one-mob cap held, and blocked
space, Peaceful and daylight prevented zombie spawning. A rotated ship
spawned a zombie during a shift. The protocol client received active,
inactive and removed previews. Mining a cage raised the tester from
level zero to two in one trial.

### Limits

Local navigation currently handles same-layer ground pursuit and job
sites. Vanilla controls other goals. Multi-deck paths, specialized attacks,
custom spawn tables, taming, actual trade replenishment and graphical
preview quality need separate checks. Preview speed is illustrative.
The daylight check combines projected world light and a vertical roof
test. Ship blocks do not rewrite overworld lighting or sunlight damage.
Placing and reconfiguring a cage requires creative operator privileges.
Egg and cage item tags cannot inject custom entities or spawn tables.

## Coverage limits

The Fabric test writes `fabric/build/reports/ship-blocks.txt`. It checks
853 of 863 vanilla block items for palette eligibility and round trips all
their states. The 10 excluded items are bedrock, barrier, light, three
command blocks, end portal frame, jigsaw, structure block and
structure void. This audit does not exercise every item placement, use,
drop, renderer or interaction with mobs.

Bed sleeping and respawn are pending.
Special dispenser actions beyond the supported output list remain guarded.
Detached client models do not reproduce every animation, orientation or
banner pattern. Verify client visuals, swimming, slopes, specialty cart
inventory transfer and any automation intended for real use separately.
