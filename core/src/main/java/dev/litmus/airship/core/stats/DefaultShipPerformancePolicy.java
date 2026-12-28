package dev.litmus.airship.core.stats;

import static java.lang.Math.*;

import dev.litmus.airship.core.kinematics.RimSpeedLimiter;
import dev.litmus.airship.core.math.*;

/**
 * Reference tuning. Lift surplus raises the ceiling, thrust per mass sets cruise speed. Linear and
 * angular caps may be used together. Descent takes priority.
 */
public record DefaultShipPerformancePolicy(
        double baseAltitude,
        double altitudePerSurplus,
        double altitudeCap,
        double thrustWeight,
        double cruiseCap,
        double crawlCap,
        double yawCap,
        double descentCap)
        implements ShipPerformancePolicy {
    public DefaultShipPerformancePolicy() {
        this(128, 4, 320, .5, .6, .05, .05, .15);
    }

    public DefaultShipPerformancePolicy {
        Finite.check(
                baseAltitude,
                altitudePerSurplus,
                altitudeCap,
                thrustWeight,
                cruiseCap,
                crawlCap,
                yawCap,
                descentCap);
        if (baseAltitude > altitudeCap
                || altitudePerSurplus < 0
                || thrustWeight < 0
                || cruiseCap < 0
                || crawlCap < 0
                || crawlCap > cruiseCap
                || yawCap < 0
                || descentCap <= 0)
            throw new IllegalArgumentException("Invalid performance tuning");
    }

    @Override
    public ShipPerformanceEnvelope evaluate(
            ShipPropulsionStats stats, double currentY, double rMax, boolean hasFuelOrFuelFree) {
        Finite.check(currentY, rMax);
        if (rMax < 0) throw new IllegalArgumentException("Negative radius");
        double surplus = stats.totalLift() - stats.totalMass();
        double ceiling = min(altitudeCap, baseAltitude + max(0, surplus) * altitudePerSurplus);
        boolean safe = surplus >= 0 && currentY <= ceiling;
        double descent = safe ? 0 : min(descentCap, RimSpeedLimiter.DEFAULT_V_RIM_MAX);
        boolean piloted = stats.helmCount() > 0;
        double speed =
                piloted
                        ? min(
                                hasFuelOrFuelFree ? cruiseCap : crawlCap,
                                stats.totalThrustPower() / max(1, stats.totalMass()) * thrustWeight)
                        : 0;
        double budget = RimSpeedLimiter.DEFAULT_V_RIM_MAX - descent;
        double linear = min(speed, budget);
        double yaw =
                speed == 0
                        ? 0
                        : min(
                                yawCap * min(1, speed / cruiseCap),
                                rMax == 0 ? yawCap : (budget - linear) / rMax);
        return new ShipPerformanceEnvelope(piloted && safe, ceiling, linear, yaw, descent);
    }
}
