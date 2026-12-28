package dev.litmus.airship.core.stats;

public final class IncrementalShipStats {
    public record Entry(BlockPhysicalProps props, boolean isHelm) {}

    private static final ShipPropulsionStats EMPTY = new ShipPropulsionStats(0, 0, 0, 0, 0);
    private ShipPropulsionStats stats = EMPTY;

    public ShipPropulsionStats snapshot() {
        return stats;
    }

    public void onBlockAdded(BlockPhysicalProps block, boolean isHelm) {
        stats =
                new ShipPropulsionStats(
                        Math.incrementExact(stats.blockCount()),
                        stats.helmCount() + (isHelm ? 1 : 0),
                        stats.totalMass() + block.mass(),
                        stats.totalLift() + block.lift(),
                        stats.totalThrustPower() + block.thrustPower());
    }

    /**
     * Caller supplies the previous properties of the removed block. No per-block history is
     * retained.
     */
    public void onBlockRemoved(BlockPhysicalProps block, boolean isHelm) {
        java.util.Objects.requireNonNull(block);
        int count = stats.blockCount() - 1, helms = stats.helmCount() - (isHelm ? 1 : 0);
        if (helms < 0 || helms > count)
            throw new IllegalStateException("No matching block to remove");
        stats =
                count == 0
                        ? EMPTY
                        : new ShipPropulsionStats(
                                count,
                                helms,
                                Math.max(0, stats.totalMass() - block.mass()),
                                Math.max(0, stats.totalLift() - block.lift()),
                                Math.max(0, stats.totalThrustPower() - block.thrustPower()));
    }

    public void recount(Iterable<Entry> blocks) {
        var replacement = new IncrementalShipStats();
        for (Entry b : blocks) replacement.onBlockAdded(b.props(), b.isHelm());
        stats = replacement.snapshot();
    }
}
