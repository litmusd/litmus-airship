# Phase 0B-5 — Direct fixture edits

Target the nearest ship outline shape along the eye ray in local space.
Survival reach is 4.5 blocks and creative reach is 5. A closer world hit
takes priority. Use the hit face to compute an adjacent local cell without
wrapping across the 16 × 4 × 16 fixture boundary.

The 28-byte client intent on `litmus_airship:edit_v1` carries the ship UUID,
geometry revision, unsigned short cell index, direction byte and action byte
(0 for one mining tick, 1 for main-hand use or placement). Reject stale or malformed requests.
The server independently checks the target and chooses the held item.

Accept main-hand vanilla building states in DeckPalette.
These include ordinary plain cubes (cobblestone, wool, planks and bricks),
glass, pillars, slabs, stairs, fences, torches and lanterns. Keep piston heads
read-only. Simulate falling blocks inside the slot and release an item below it. Show a rate-limited
action bar reason for unsupported materials or invalid placement.

Resolve pillar axes, slab halves and merges, stair direction and corners,
and fence connections in ship coordinates. Attach torches to a sturdy floor
or wall and lanterns to a floor or ceiling. Include detached lights in the
same edit and drop them at their transformed positions. Validate collision
parts for all changed cells before writing. Roll back prior writes on failure.
 Reject unknown terrain, conflicting hulls,
occupied cells, entity overlaps, protected positions and unpublished edits.
Validate the proposed image before writing. Broadcast via normal geometry
deltas. Charge inventory or durability only after a successful write.
Survival uses vanilla tool progress, harvest checks and drops in the overworld.
At most one mining contribution counts per server tick. Allow two missed ticks
without credit. Changing target, revision or tool resets progress. Creative
breaks instantly without drops or stack consumption.

On the client, outline the selected shape with the deck's render transform.
Forward attack, held attack and block use through the session while it owns
the nearest hit. Keep normal world input when the ship is absent or occluded.

### Mining feedback

Each accepted survival mining tick broadcasts a 31-byte `mining_v1` message
to compatible visible watchers. Encode ship UUID, geometry revision (long),
miner entity ID (int), local cell (unsigned short) and signed stage 0–9 or
−1 to clear. A client cancellation on the same channel carries only the
16-byte ship UUID and resets only the sender's progress. Ignore stale runs
and revisions. Render the highest current stage per cell using the frame's
deck transform. Clear on release, replacement, geometry change, session end
or five client ticks without refresh. Successful breaks emit vanilla sound
and particles at the transformed cell center. Spawn harvested stacks there
with normal pickup delay.

### Phase 0B-9 vanilla interaction

Revalidate the authoritative ray, world permissions, visibility and current
Shipyard image. Use the storage hit with the real overworld player. Dispatch
eligible block use before placement, including empty-hand use. Sneaking with
an item bypasses block use. Preserve ordinary item input on noninteractive
targets. Derive placement states from a Shipyard BlockPlaceContext with local
yaw and hit coordinates. Keep bounded slab merging and light attachment rules.

Allow vanilla doors, levers and redstone lamps. Validate both door halves
before placement, remove the pair together and drop one door. Check possible
door swings near switches against entities and terrain. Allow switch power
to reach guarded pistons. Vanilla propagates lever changes and
delays lamp shutoff. Synchronize the resulting geometry on the next scan.

### Ship menus

Open vanilla crafting tables and dry single or double chests with the real player.
Never send a Shipyard position or chest contents in geometry messages.
Bind only a menu opened by the verified interaction. Its owner must stay
alive, in the overworld, subscribed and within eight blocks of the current
projected center. Check that the same block and container instance still
exist. Reject ship edits while a menu is open. Ordinary menus retain their
vanilla validity logic.

Render chests as detached block entities under the shared frame
transform. Preserve waterlogging and return the source on removal. Before removing a chest,
retain its contents and rollback data. Restore the block entity on write
failure. On success, emit its contents once at the overworld position with
normal pickup delay and block drop rules.

For each occupied chest cell, send the 19-byte `lid_v1` message (run UUID,
unsigned short local index, 0 closed or 1 open) on first open and last close.
Send current open lids after a bootstrap. Animate the detached model without
rebuilding geometry, sharing inventory contents or relying on Shipyard
player proximity.

### Phase 0B-10 workstation adapters

Use the same menu binding for barrels, all three furnace variants, brewing
stands, hoppers and smithing tables. Vanilla menu slots and data fields
synchronize private inventory and progress. Public state changes (lit, open,
bottles and enabled) travel in geometry updates. Never broadcast raw block
entity NBT. Reuse Shipyard tickers for smelting, brewing and container
transfers. Hopper pickup of projected entities requires a separate adapter.

Save a container before mining it. Drain its slots before vanilla removal
and settle pending furnace experience at the projected center after commit.
On write failure restore saved inventory and processing state.

Anvils use the vanilla repair menu, including cost and wear. Require full
solid support for placement. Removing that support detaches the anvil as
an item on the deck while falling entity transfer is unavailable. Permit
the same open menu through wear changes and close it on destruction.

Resolve dry chest pair placement from vanilla facing and type. Capture only
reciprocal pairs inside the fixture. A join or split must publish both states
together. Bind the menu to both original container identities and the opened
shape. Splitting or joining closes stale menus. On a split, retain the other
half's inventory and drop only the removed half and its contents.

Use the synchronized facing and chest type in the detached client renderer.
Each half animates when either local cell has viewers. Leave item rendering
and overworld block entities unchanged.

### Automation

Keep scheduled power and neighbor updates in the isolated Shipyard fixture.
For a powered door swing check both halves at the current pose against loaded
terrain and entities. Ignore a blocked transition until another neighbor update.

Allow dust, wall and floor redstone torches, buttons, repeaters, comparators
and observers. Use vanilla placement look, block use and scheduled ticks.
Detach unsupported components in the same edit and publish neighbor and
shape updates after writing all planned cells. Use vanilla resolved piston moves
for normal and sticky pistons including honey and slime branches.

Use the current pose to query the overworld for plate contacts. Narrow
candidates with SAT before passing them to vanilla sensitivity, weighting
and release logic. Poll entry on unpowered plates after rider movement.

Bind dispenser and dropper menus to the same reach and identity checks as
other inventories. Keep internal dropper transfers in storage. At an edge,
bypass inventory discovery and eject into the overworld. Capture a single
vanilla output from a copied stack. Rotate its position, velocity and fireball
acceleration and add ship surface velocity once. Commit the new stack only
on successful spawn in loaded space. Allow ordinary item ejection, arrows,
eggs, snowballs, experience bottles, splash and lingering potions and fire
charges. Decline other special dispenser actions with an action bar message.
Keep the surrounding Shipyard void clear of foreign circuits and inventories.

### Fluids

Target source cells with empty buckets. Apply pickup and waterlogging in
storage with the vanilla bucket result. Render liquid layers separately.
Run vanilla ticks in each space. Clip spread outside storage and project
exposed faces at the current pose into resident overworld terrain. Exchange
only flowing water and lava, preserving each original source and vanilla
source generation. Attenuate horizontal flow and use falling flow downwards.
Only a connected submerged opening admits pressure from below. Solid walls
isolate compartments. Reactions may solidify lava or falling lava into water.
Recheck supplies on movement, repair and removal. Ignore recent outflow
on re-entry, let unsupported streams drain through vanilla ticks, and never
erase a player's replacement block. Skip missing terrain without loading it.
Sample the projected player body and eye separately for vanilla swimming.
Inside a sealed air compartment, ignore overlapping overworld liquid for
player eye and body contact, including current push. Keep local fluid contact.

### TNT and fire

For primed TNT and TNT carts, use the overworld entity for the fuse, passenger-space damage and terrain
blast. Apply a second structural explosion at the inverse-transformed
detonation point with the original blast radius and drop policy, clipping its destruction list to the fixture. Project
chain reactions and drops. Limit fire placement to storage and ignite
overlapping overworld entities. Reject fluid solidification into obstacles.

### Rails

Keep cart identity and riders in the overworld. Evaluate the local track
with a detached vanilla cart. Transform its result at the next ship pose.
Query projected carts for detector rails and apply activator effects to
the real cart. Add ship surface velocity once on rail exit.

### Compatibility audit

Enumerate vanilla block items and round-trip every state in enabled families.
Keep registry coverage distinct from functional gameplay checks. Bind loom,
stonecutter, cartography, grindstone and enchantment menus to the same
projected owner reach. Guard powered gate and trapdoor shape changes.

Offer use to the clicked block before applying the held tool. Keep cauldron
interactions in storage. Support powder snow pickup and placement, lighting
candles and campfires, axes, hoes, shovels, shears and direct bone meal on
fertilizable blocks. A charged anchor used on an overworld ship detonates
in both spaces with fire confined to storage. Never save a Shipyard spawn.

### Creatures and spawners

Handle vanilla spawn eggs at the verified adjacent cell. Validate local
clearance and loaded projected space before consuming an egg. Restrict
placing or configuring a spawner to creative operators. Use the registered
egg type without accepting arbitrary entity or block entity tags. Keep
vanilla spawner timing and check player range and nearby caps at the
transformed location. Spawn real mobs only in the overworld. Apply light,
difficulty and collision checks. Award vanilla XP on correct survival mining.
