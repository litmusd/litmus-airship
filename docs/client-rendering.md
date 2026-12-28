# Phase 0A-3 verification

Disposable flat overworld on a loopback 1.19.4 dedicated server, Fabric API 0.87.2,
no Carpet, vanilla renderer, Xvfb and Mesa llvmpipe. The test launch skipped the
remaining Loom asset downloads and muted music. No survival world was used.

The [first draw](rendering/first.jpg) used AFTER_ENTITIES and vanilla block
consumers. Changing the camera and inserting a stone wall verified anchoring
and depth. The final path replaces per-frame block submission with section meshes.

## Reproduce the cached deck

Development clients enable the probe automatically. On a separate device, install
Fabric API and the built mod JAR from `fabric/build/libs/` (exclude the sources
JAR) in the Minecraft 1.19.4 Fabric instance. Append
`-Dlitmus.airship.renderProbe=true` to the **client JVM arguments** and restart
the game. Check the client log for `Enabled client rendering probe (/airprobe)`.
Remove the flag and restart to disable it. The server needs no changes.

Join a disposable test world. Face south (+Z) and use
`/airprobe` to toggle the [deck](rendering/deck.jpg). The pivot starts 16
blocks south, four below a spectator or two above other players.

Use the following arguments after `/airprobe`.

- `status` reports cumulative counters for this session. `freeze`, `step`,
  `yaw 90` (−360 through 360 degrees), `reset` (stationary at the anchor)
  and `run` control motion. Each tick advances two degrees and moves X
  sinusoidally within two blocks of the anchor.
- `far` toggles a shared synthetic offset of +30 million X and −30 million Z.
- `edit` moves one fence post away from its partner. `unload` hides the
  positive X/Z quadrant and `restore` reinstates its last snapshot. Edits
  while absent are ignored. Toggle off and on to recreate the original pair.
- `dim` and `bright` set fixture block light to 4 and 15. F3+T reloads resources.

## Observations

Fancy graphics, ambient occlusion on, three-chunk render distance, 854 × 480.
[Visual checks](rendering/checks.jpg) show 45° and 90°, stone occlusion and the
reverse view, then section removal and dim light. The 0° and 360° views matched.
At 90° the arrow pointed right when looking south (−X). The connected fence,
leaves and cyan glass were visible from opposite sides. No visible seam gaps
appeared. Interior face culling uses vanilla neighbor checks. Hidden triangles
and AO values were not individually measured.

| Operation | Cumulative builds | Vertex uploads | Live buffers |
| --- | ---: | ---: | ---: |
| Motion, frames 468 through 1839 | 5 | 9 | 9 |
| Move fence | 7 | 12 | 9 |
| Repeat edit | 7 | 12 | 9 |
| Unload | 10 | 19 | 8 |
| Restore | 14 | 27 | 9 |
| Dim then brighten | 24 | 45 | 9 |
| Resource reload | 29 | 54 | 9 |

Draws increased from 4,212 to 16,551 during motion including synthetic far mode.
Real world tests stayed near spawn. Matrix tests compared 1,000 moving markers
at each of zero and ±30 million against double trigonometry within 0.001 block
per axis. Computing quaternion components in double before casting fixed a
precision failure with the float axis helper.

Ten off/on cycles and disconnects each logged zero live buffers at close.
The same client joined a second disposable server with the probe inactive.
Enabling it produced nine draws per frame again. Both servers ran without
Carpet. The environment lacked the optional narrator library. Built-in
reviewers failed to initialize for all six stages, so each received a separate
self-review against the spec and constitution.
