package dev.litmus.airship.core.kinematics;

import dev.litmus.airship.core.math.*;

import java.util.Objects;

public record ShipMotionTick(
        ShipPose prevPose,
        ShipPose currPose,
        double appliedDeltaYaw,
        WorldVel linearVelocity,
        double angularVelocity) {
    public ShipMotionTick {
        Objects.requireNonNull(prevPose);
        Objects.requireNonNull(currPose);
        Objects.requireNonNull(linearVelocity);
        Finite.check(appliedDeltaYaw, angularVelocity);
    }
}
