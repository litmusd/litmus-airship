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
