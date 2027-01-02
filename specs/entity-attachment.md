# Phase 0B — One player on the synchronized deck

Use the existing development fixture in an unobstructed test area. The server owns
the attachment. The watching local player predicts the same surface contact from
the synchronized image and tick pose. Keep vanilla movement packets and validation.
Only walking players attach. Flying players collide without attaching. Exclude spectators, passengers and dead players.

## Contact and motion

* WORLD enters SUPPORTED only on downward contact with an occupied deck top.
  Use five-axis SAT for the world footprint crossing onto the rotated deck.
  Never board through the underside or from proximity alone.
* While attached, store the feet in local coordinates. Integrate relative movement
  there, using the player's local axis-aligned footprint. Project once per pose.
  No input means no local drift, even across yaw wrap or a full orbit.
* A jump enters SHIP_AIRBORNE. Preserve deck motion until landing, clearing
  the edge by the detach margin or descending below a missing deck surface.
  Support requires actual overlap. Removing the floor must allow gravity to act.
* On departure add instantaneous linear and tangential surface velocity exactly
  once. Clear state on external relocation, loss of the scene, death or world change.
  Never suppress floating checks outside verified support.

## Acceptance

Exercise standing, walking, jumping, landing, leaving an edge and falling through
a hole at 0 and 45 degrees. Test rotating and translating through 360 degrees,
negative cells and lifecycle teardown. Check the Fabric build and use a disposable
world. Phase 0B-1 covers the flat floor. Moving
mechanisms, other entities, remote prediction and latency testing remain later work.

## Phase 0B-2 — Cabin collision

The server and local watcher use the same tick-local collision solver. Query
the synchronized block states in the swept player bounds, including tall
fences. Resolve fresh vanilla collision shapes with a local axis-aligned player
box. Never enlarge its cross section for yaw. Allow a grounded step only if
there is room above the player and the step advances farther. Use actual
shape support for elevated grounding and floating checks. Clip upward speed
at the ceiling and remove blocked horizontal velocity in the local frame.

At 0° and 45° walk through the open doorway, stop at a solid wall, jump into
the roof, climb and descend both stairs, and stop at a fence even during a
normal jump. Repeat motion with changing poses. Keep deck holes and departure
behavior. Use the fixed dry palette and an unobstructed world. Terrain contact,
interaction, dynamic push-out and network reconciliation are separate slices.

## Ship-relative view

At the start of a local player tick, add the shortest signed change in ship
yaw to the player's current heading if already SUPPORTED or SHIP_AIRBORNE.
Preserve pitch and mouse input. Apply the turn before movement and let vanilla
send the resulting player rotation. The server must not add it again.

The camera interpolates only this turn with the same endpoints as the deck.
On a skipped pose the deck and view snap together. Held ticks add zero.
Boarding preserves the incoming world heading, and after release the last
heading persists without further turns. Never carry a turn across sessions.

## Phase 0B-3 — Player crossings

After vanilla movement and before applying the projected pose, check stationary
world collision boxes. Actual support under the world footprint takes priority
over deck support, including when a passing ship overlaps a dock. Keep vanilla
movement on the dock, without adding ship velocity. Board only on contact after
leaving world support. Do not use the outer hull bounds as evidence of support.
Normal airborne exits retain the one-time velocity transfer.

Clip additional ship displacement against loaded world shapes. Never fetch
missing chunks. Refuse projection through unknown terrain or a conflicting solid
when no legal supported position exists. Check rotated local body contact with
five-axis SAT as well as vanilla world-axis clearance. Test straight and rotated
contacts, thin obstacles, unknown cells, walking both ways and a passing ship.
This protects players. It does not stop the ship itself against terrain.

### Stationary dock fixture

In a disposable overworld, use `sync dock` at the same standing position as
`sync start` before starting, or with a stopped, level, zero-yaw pose. The
platform is a real 5 by 7 world floor on the closer of the two X grid edges,
with a two-block wall at the positive Z end of the inner edge. Keep a central
passage. The gap is at most half a block. Require integer floor height,
loaded chunks, world bounds, empty air and no entities throughout the site.
Never overwrite an existing platform. The dock persists after sync stop.

## Phase 0B-4 — Ship against terrain

Before publishing an initial or changed hull, check its solid local shapes
against loaded overworld collision shapes. Reject unsafe capture. Before
moving, check 16 discrete fractions of the rendered step with five-axis SAT.
This is a bounded probe experiment and does not guarantee continuous contact
detection for arbitrarily thin shapes. Allow face contact. On penetration
or missing terrain cancel the order, publish the previous pose with a new
sequence number and zero motion, retain subscribers and report the reason
in `sync status`. Allow a new order away from contact. No sliding or damage.

At a flush east dock, `sync shift 1` and `sync yaw 45` should stop immediately.
Use `sync shift -5` to back away before turning. Reverse X signs for a west
dock. A fractional initial gap may remain after the last accepted step.

### Sneaking

Keep vanilla crouch speed and edge backoff. For each X, Z and diagonal
probe, count either world support or a supporting ship shape under the
candidate feet. Transform the offset into the deck frame before testing it.
A dock crossing works in both directions. An opening or exposed edge stops
a crouched player when the last supported part of the footprint would leave.

### Dropped items

Track ordinary ItemEntity instances by UUID within the current session on
each side. Use the item's footprint, zero step height, deck shapes and the
same loaded terrain guard as riders. A new throw above deck can collide
with the cabin before landing. Resolve other arrivals on descending contact.
Apply friction on support and transfer motion once on exit. A hole or a
stopped session must leave gravity enabled. Preserve vanilla item lifetime,
merging, pickup delay and inventory transfer. Skip fluids and no-gravity items.

## Phase 0B-7 — External collision

For a synchronized player outside attachment, including creative flight,
test the full body against the current local block shapes before accepting
movement. Sweep each axis in short steps to handle diagonal approaches.
The underside clips ascent at head height. Permit a centered passage through
an opening with enough clearance. Test the same movement on the server before
vanilla can restore a packet endpoint. Reject invalid travel by correcting to
the previous position. Keep spectator bypass and ordinary landing attachment.

For a moving hull, test each visible external player's inverse displacement
between the old and proposed local frames. Resolve it against the same shapes.
A blocked component requires a push. Validate the destination against the
hull and loaded world shapes. Plan all pushes before applying any. If one
fails, hold the last safe pose without damage. A successful push preserves
the player's heading and flight state. Attached riders keep their existing
movement path. This probe covers subscribed players only.

## Ship creatures

Bind nearby overworld mobs to the server run only. Carry grounded mobs
using their actual dimensions and step height. Rotate their headings and
release surface velocity once on departure. Flying mobs collide without
boarding. Exclude passengers and clear bindings on departure or stop.
Apply ship liquid depth and sealed cabin checks to living mobs. Carry XP
orbs by the dropped item path. Keep vanilla identity, breeding, taming,
equipment and damage. Natural Shipyard spawning remains disabled.

Route grounded attack targets and assigned workstations on the same
deck layer through supported local cells with mob-sized clearance. Cache
local waypoints across turns, recheck the next cell, and let vanilla move
control handle velocity. Reject ordinary melee through a ship wall.

For supported ground navigation, resolve entity and coordinate move requests
on the same deck layer. Choose random land and default stroll positions
from reachable cells in range, excluding the start. Reject enclosed or
unreachable destinations. Preserve vanilla goal selection, speed and stop
requests. Release local routes on departure or after 400 ticks without a
new destination. Combat and work routes take priority. Leave navigation
for unsupported mobs and precomputed vanilla paths to vanilla.

Assign one reachable local workstation per supported adult villager during
work hours. Respect existing world jobs and traded professions. Assign
the profession on arrival, use vanilla restock limits and release the claim
when unreachable or removed. Never write storage coordinates into memories.

Use the same positive yaw delta as the player for mob heading. Include
unattached nearby mobs in the pre-move hull push plan. Reject the pose
before moving any entity if terrain blocks a push. Bind swimmers in ship
water above a floor without waiting for bottom contact.
