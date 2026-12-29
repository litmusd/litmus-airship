# Phase 0A-4 verification

Scope follows the [ship synchronization spec](../specs/ship-sync.md). One immutable server deck drives the existing renderer. Live edits and interest management remain in 0A-5.

## SS01 and coordinate mapping

The common codec uses fixed-size big-endian payloads. Golden vectors check UUID order, signed doubles, tick, yaw and the complete palette. Tests cover invalid lengths, negative ticks, nonfinite values, invalid palette bytes, defensive copying and all 256 signed deck coordinates.

The full Gradle build passed after adding deck value equality, a shared block palette and invalid pose tests. A separate self-review and advisory Gemini Helium review covered the codec. The required built-in reviewer failed during initialization before reading files.
A separate read-only Codex process completed the independent review. Added both directions of all four Minecraft palette mappings and rejection of air, dirt and chests in response.
