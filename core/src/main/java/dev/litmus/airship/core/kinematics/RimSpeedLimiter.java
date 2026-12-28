package dev.litmus.airship.core.kinematics;

import dev.litmus.airship.core.math.*;

public final class RimSpeedLimiter {
    private RimSpeedLimiter() {}

    public static final double DEFAULT_V_RIM_MAX = .8, DEFAULT_SUBSTEP_LENGTH = .5;

    public record Step(WorldVec deltaWorld, double deltaYaw, int substeps) {
        public Step {
            java.util.Objects.requireNonNull(deltaWorld);
            Finite.check(deltaYaw);
            if (substeps < 1 || substeps > 2)
                throw new IllegalArgumentException("Invalid substep count");
        }
    }

    public static Step clamp(double rMax, WorldVec d, double deltaYaw) {
        Finite.check(rMax, deltaYaw);
        if (rMax < 0) throw new IllegalArgumentException("Negative radius");
        double rim = Math.hypot(Math.hypot(d.x(), d.y()), d.z()) + rMax * Math.abs(deltaYaw);
        Finite.check(rim);
        if (rim > DEFAULT_V_RIM_MAX) {
            double scale = DEFAULT_V_RIM_MAX / rim;
            d = new WorldVec(d.x() * scale, d.y() * scale, d.z() * scale);
            deltaYaw *= scale;
            rim = DEFAULT_V_RIM_MAX;
        }
        return new Step(d, deltaYaw, Math.max(1, (int) Math.ceil(rim / DEFAULT_SUBSTEP_LENGTH)));
    }
}
