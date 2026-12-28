package dev.litmus.airship.core.stats;

import dev.litmus.airship.core.math.*;

public record ShipPerformanceEnvelope(
        boolean canLiftOff,
        double maxAltitude,
        double maxLinearSpeed,
        double maxYawRate,
        double overloadDescentSpeed) {
    public ShipPerformanceEnvelope {
        Finite.check(maxAltitude, maxLinearSpeed, maxYawRate, overloadDescentSpeed);
        if (maxLinearSpeed < 0 || maxYawRate < 0 || overloadDescentSpeed < 0)
            throw new IllegalArgumentException("Negative speed");
    }
}
