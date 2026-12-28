# Phase 0A-3 verification

Disposable flat overworld on a loopback 1.19.4 dedicated server, Fabric API 0.87.2,
no Carpet, vanilla renderer, Xvfb and Mesa llvmpipe. The test launch skipped the
remaining Loom asset downloads and muted music. No survival world was used.

The [first draw](rendering/first.jpg) used AFTER_ENTITIES and vanilla block
consumers. Changing the camera and inserting a stone wall verified anchoring
and depth. The final path replaces per-frame block submission with section meshes.
