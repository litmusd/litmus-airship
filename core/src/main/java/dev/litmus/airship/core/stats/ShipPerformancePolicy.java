package dev.litmus.airship.core.stats;

@FunctionalInterface
public interface ShipPerformancePolicy {
    ShipPerformanceEnvelope evaluate(
            ShipPropulsionStats stats, double currentY, double rMax, boolean hasFuelOrFuelFree);
}
