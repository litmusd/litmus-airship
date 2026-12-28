package dev.litmus.airship.core.math;

import static java.lang.Math.PI;

public final class ShipTransform2D {
    private ShipTransform2D() {}

    public static double wrapYaw(double radians) {
        Finite.check(radians);
        double a = radians % (2 * PI);
        if (a >= PI) return a - 2 * PI;
        return a < -PI ? a + 2 * PI : a;
    }

    public static double shortestYawDelta(double from, double to) {
        return wrapYaw(wrapYaw(to) - wrapYaw(from));
    }

    public static double lerpYaw(double from, double to, double alpha) {
        return wrapYaw(wrapYaw(from) + alpha * shortestYawDelta(from, to));
    }

    public static double renderRotateYRadians(double yaw) {
        Finite.check(yaw);
        return -yaw;
    }

    public static WorldVec cameraRelativeOrigin(ShipPose p, WorldPos camera) {
        return new WorldVec(p.wx() - camera.x(), p.wy() - camera.y(), p.wz() - camera.z());
    }
}
