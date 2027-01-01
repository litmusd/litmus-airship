# Phase 0B-5 — Direct fixture edits

Target the nearest ship outline shape along the eye ray in local space.
Survival reach is 4.5 blocks and creative reach is 5. A closer world hit
takes priority. Use the hit face to compute an adjacent local cell without
wrapping across the 16 × 4 × 16 fixture boundary.

The 28-byte client intent on `litmus_airship:edit_v1` carries the ship UUID,
geometry revision, unsigned short cell index, direction byte and action byte
(0 for one mining tick, 1 for placement). Reject stale or malformed requests.
The server independently checks the target and chooses the held item.
