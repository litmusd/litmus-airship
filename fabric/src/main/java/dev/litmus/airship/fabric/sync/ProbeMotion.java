package dev.litmus.airship.fabric.sync;

import dev.litmus.airship.core.math.ShipTransform2D;
import dev.litmus.airship.fabric.sync.ShipSyncCodec.Sample;

/** The fixture publishes integer-degree turns, a four-block orbit, or an explicit hold. */
public enum ProbeMotion {
    STILL(0), ORBIT(1), LEFT(-1), RIGHT(1);

    public final double omega;

    ProbeMotion(int degrees) {
        omega = Math.toRadians(degrees);
    }

    public static ProbeMotion between(Sample from, Sample to) {
        if (from.x() != to.x() || from.z() != to.z()) return ORBIT;
        double turn = ShipTransform2D.shortestYawDelta(from.yaw(),to.yaw());
        return turn == 0 ? STILL : turn < 0 ? LEFT : RIGHT;
    }
}
