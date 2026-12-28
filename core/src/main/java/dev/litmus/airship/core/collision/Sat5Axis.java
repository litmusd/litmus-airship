package dev.litmus.airship.core.collision;

import static java.lang.Math.abs;

import dev.litmus.airship.core.math.*;

public final class Sat5Axis {
    private Sat5Axis() {}

    private static final WorldVec X = new WorldVec(1, 0, 0),
            Y = new WorldVec(0, 1, 0),
            Z = new WorldVec(0, 0, 1);

    private static double dot(WorldVec a, WorldVec b) {
        return a.x() * b.x() + a.y() * b.y() + a.z() * b.z();
    }

    public static SatResult test(OrientedBox2D a, Aabb3d b) {
        if (a.hx() == 0
                || a.hy() == 0
                || a.hz() == 0
                || b.halfX() == 0
                || b.halfY() == 0
                || b.halfZ() == 0) return SatResult.separated();
        WorldVec offset =
                new WorldVec(
                        a.center().x() - b.centerX(),
                        a.center().y() - b.centerY(),
                        a.center().z() - b.centerZ());
        double best = Double.POSITIVE_INFINITY, sign = 1;
        WorldVec normal = Y;
        for (WorldVec axis : new WorldVec[] {Y, X, Z, a.localX(), a.localZ()}) {
            double distance = dot(offset, axis);
            double radiusA =
                    a.hx() * abs(dot(a.localX(), axis))
                            + a.hy() * abs(axis.y())
                            + a.hz() * abs(dot(a.localZ(), axis));
            double radiusB =
                    b.halfX() * abs(axis.x())
                            + b.halfY() * abs(axis.y())
                            + b.halfZ() * abs(axis.z());
            double depth = radiusA + radiusB - abs(distance);
            if (depth <= ShipTolerances.SHAPE_EPSILON) return SatResult.separated();
            if (depth < best) {
                best = depth;
                normal = axis;
                sign = distance < 0 ? -1 : 1;
            }
        }
        return SatResult.colliding(
                new WorldVec(
                        normal.x() * best * sign,
                        normal.y() * best * sign,
                        normal.z() * best * sign),
                best);
    }
}
