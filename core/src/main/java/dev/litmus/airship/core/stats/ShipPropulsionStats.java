package dev.litmus.airship.core.stats;

import dev.litmus.airship.core.math.*;

public record ShipPropulsionStats(
        int blockCount,
        int helmCount,
        double totalMass,
        double totalLift,
        double totalThrustPower) {
    public ShipPropulsionStats {
        Finite.check(totalMass, totalLift, totalThrustPower);
        if (helmCount < 0
                || helmCount > blockCount
                || totalMass < 0
                || totalLift < 0
                || totalThrustPower < 0)
            throw new IllegalArgumentException("Invalid propulsion totals");
    }
}
