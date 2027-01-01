# Phase 0B-5 — Direct fixture edits

Target the nearest ship outline shape along the eye ray in local space.
Survival reach is 4.5 blocks and creative reach is 5. A closer world hit
takes priority. Use the hit face to compute an adjacent local cell without
wrapping across the 16 × 4 × 16 fixture boundary.

The 28-byte client intent on `litmus_airship:edit_v1` carries the ship UUID,
geometry revision, unsigned short cell index, direction byte and action byte
(0 for one mining tick, 1 for placement). Reject stale or malformed requests.
The server independently checks the target and chooses the held item.

Use main-hand stone, gold blocks and red, yellow or blue concrete. Other
fixture states remain read-only. Reject unknown terrain, conflicting hulls,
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
