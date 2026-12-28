# Phase 0A-2 verification

Scope is one development fixture in a dedicated Shipyard, with no production activation policy.
Use disposable worlds only. The server was bound to loopback with seed 345321,
view and simulation distances 3, Java 17, Minecraft 1.19.4, Loader 0.16.9,
Fabric API 0.87.2, litmus_airship and no Carpet (`-PwithoutCarpet`).

## Isolation

In fresh yard-a the server resolved litmus_airship:shipyard separately.
A temporary vanilla forceload at (0,0) reported `sections=16 nonEmpty=0 structures=0`
before writes. Removed that ticket and stopped cleanly. The overworld control
(3,129,3) was air. Random tick speed was 3 and mob spawning enabled.
