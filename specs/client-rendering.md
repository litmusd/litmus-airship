# Client rendering — Phase 0A-3

**Status** — Implemented development experiment on Fabric 1.19.4. See [controls, measurements and screenshots](../docs/client-rendering.md).

**First visual checkpoint** — In a disposable overworld, show a textured 16 × 16 deck floating above the terrain. Walk around it while it turns continuously. A colored arrow along local +Z and a distinct corner make reversed yaw, an incorrect pivot and camera drift visible.

Follow the [constitution](constitution.md) and reuse [core transforms](core-math.md). This experiment uses synthetic client data. Phase 0A-4 will supply snapshots and poses from the [Shipyard](shipyard.md). Integrated updates and unloading remain part of Phase 0A-5.

## 1. Scope and boundaries

- Use the vanilla renderer. Keep all new implementation under `fabric/src/client` and enable the fixture and its controls automatically in development. Packaged clients must opt in at startup with `-Dlitmus.airship.renderProbe=true`. A dedicated server must start without loading client classes.
- Keep the active `ClientLevel` unchanged. Never install ship chunks in `ClientChunkCache`, place world blocks, request terrain chunks or read Shipyard storage coordinates. The deck has no collision or interaction.
- Bind mutable state and GPU resources to the current client world session. Ship-local blocks and pose samples are independent inputs. Rendering cannot update authoritative coordinates or physics.
- Defer wire formats, entity prediction, gameplay, Sodium support, fluid simulation and general block entity rendering. Record any unsupported materials explicitly.

## 2. Stages and ownership

Java paths are relative to `dev.litmus.airship.fabric.client`. Verify the minimal draw before committing to a mesh pipeline. The temporary draw path may submit geometry each frame only during 3a.

| Stage | Component | Behavior and exit condition |
| --- | --- | --- |
| 3a | `LitmusAirshipClientMod`, `render/ShipRenderProbe` | Register a development toggle and draw the marked deck at a fixed world anchor chosen once near the camera. Verify depth, texture, rotation direction and camera motion. Capture the first visual checkpoint. |
| 3b | `storage/ShipyardClientChunkStore` | Own sections keyed by ship identity and signed local section coordinates. Support load, replace, edit, read and unload. Keep absent sections distinguishable from known air. Test negative coordinates and isolation between ships. |
| 3c | `render/ShipLocalBlockView` | Supply local block, fluid, neighbor, tint, shade and light queries for mesh compilation. Verify face culling, connected shapes, ambient occlusion and lighting across a section seam. |
| 3d | `render/ShipRenderManager` | Compile section-relative vertices by render layer. Upload once per dirty section and reuse buffers. Track builds, uploads, draws and live buffers separately. |
| 3e | `render/RenderShipPose` | Sample two tick poses once per ship per frame. Share the result across sections and passes. Verify interpolation, translation and large-coordinate precision. |
| 3f | Client world lifecycle and `ShipRenderManager` | Exercise edits, section removal, resource reload, disconnect and world replacement. Dispose owned resources and reject stale work. |

### Verified vanilla rendering contract

Fabric `WorldRenderEvents.AFTER_ENTITIES` supplies a camera-oriented stack.
Push it once, apply the camera-relative ship transform, and nest section offsets.
Use vanilla chunk layer formats and shaders on the normal Fancy world target.
Solid, cutout-mipped foliage and translucent glass respect terrain depth.
Glass uses static quad order with zero index sorts. Overlapping translucent
surfaces and later vanilla translucent draws can blend incorrectly. Fabulous
targets, custom shaders, fluids and block entity renderers remain unverified.

Compile synchronously on the render thread with vanilla batched block models.
Use visual air for absent neighbors, synthetic tint and block light, and a
one-block invalidation halo. Clear owned buffers on atlas reload and rebuild
loaded sections on the next draw. Disconnect and level identity changes discard
the session. Skip missing context and mismatched worlds. Restore stacks and
layer state after drawing. No Mixin or vanilla buffer ownership is required.

## 3. Local geometry and frame contract

Use deck blocks at local X and Z in `[-8, 7]`, Y = 0. The pivot is (0, 0, 0). The deck crosses four section columns, exposing negative indexing and seams. Add an isolated section outside the edit neighborhood as a rebuild control. Provide development controls to freeze, step, change yaw, run motion, edit a seam, unload and reset.

1. On each client tick advance the synthetic previous and current scalar poses. Initialize both from the first sample. A reset replaces both so unrelated samples never interpolate.
2. For a frame, interpolate translation in double and use `ShipTransform2D.lerpYaw` for the shortest arc. Derive the camera-relative origin with `cameraRelativeOrigin` before narrowing any coordinate to float.
3. Apply camera-relative translation, Y rotation by `renderRotateYRadians(yaw)`, then the local section offset to section-relative geometry. Account for transforms already present in the callback exactly once. Rotate normals with the geometry. Never accumulate a previous frame's matrix.
4. Pose or camera changes may affect visibility, draw transforms and translucent ordering. They must cause zero geometry rebuilds or vertex uploads after warm-up. Track index-only sorting separately.

### Local queries and invalidation

Use deterministic synthetic light and tint inputs. The overworld may supply frame-wide daylight and weather context. Never query overworld blocks at matching local coordinates. Where a neighboring section is missing, use a documented temporary visual fallback and invalidate dependent meshes when it arrives or leaves.

An edit dirties its own section and every section whose sampled neighborhood changed, including diagonal dependencies for ambient occlusion. Coalesce repeated edits before compilation. Replacing or removing a section invalidates its old mesh. A resource reload invalidates meshes using the old atlas. Release replaced buffers on the render thread. If work is asynchronous, reject results for obsolete sessions, resources or section revisions.

## 4. Acceptance matrix

| ID | Experiment | Required observation |
| --- | --- | --- |
| CR01 | Orbit the stationary deck, then turn it through 0°, 45°, 90° and 360°. Place terrain between camera and deck. | Textures remain anchored, terrain occludes the deck, and the +Z arrow faces −X at 90°. No duplicate image or changed vanilla rendering after hiding it. |
| CR02 | Compare two ships using identical local coordinates. Exercise −17, −16, −1, 0, 15 and 16 on each axis. | Reads and edits remain isolated. Missing data never falls through to terrain. The same overworld level and chunk cache remain in use with no ship writes. |
| CR03 | Span a seam with opaque blocks, a fence pair, cutout foliage and stained glass. Change the neighboring section and local light. | Interior faces disappear, fence arms connect and disconnect, lighting responds locally, and the layers remain visible from both sides. Document translucency limitations. |
| CR04 | Warm all sections, then translate and rotate for 1,000 frames, including 359° → 1°. | Draws continue with zero new geometry builds or vertex uploads. The midpoint is 0°. All passes report the same per-frame pose. |
| CR05 | Move a seam block, repeat the same edit, then unload and restore its neighbor. | Only affected sections rebuild. Identical writes do no work. The distant control mesh remains unchanged. No stale faces remain. |
| CR06 | Repeat identical camera-relative motion near the origin and near ±30 million blocks. Use synthetic double offsets for camera and ship if world limits intervene. | Compare projected marker positions against the double core reference. Require error below 0.001 block per axis within 128 blocks. Check visually for stepping and seam gaps. Record synthetic and actual world tests separately. |
| CR07 | Toggle the fixture ten times, reload resources, disconnect and open a different disposable world. | Owned live buffers return to baseline after teardown. No ghost deck, duplicate callbacks, stale uploads or rendering errors. |

## 5. Verification and handoff

Write tests first for deterministic indexing, invalidation, interpolation and resource ownership. Run `./gradlew :core:test :fabric:build`. Exercise the graphical cases with `./gradlew :fabric:runClient` and check dedicated-server isolation with `./gradlew :fabric:runServer` in disposable worlds only.

Record game and renderer settings, fixture controls, counter deltas, screenshots and unresolved cases. A headless build cannot establish visual acceptance. Review each stage against the constitution, fix findings and repeat affected checks before committing. Replace provisional hooks and assumptions here with observed contracts. Full Phase 0A requires later synchronization and integrated verification.
