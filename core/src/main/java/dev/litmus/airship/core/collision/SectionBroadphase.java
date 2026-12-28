package dev.litmus.airship.core.collision;

import static java.lang.Math.*;

import dev.litmus.airship.core.math.*;

/** Candidate generation only. The supplied radius must cover all corners relative to the pivot. */
public final class SectionBroadphase {
    private SectionBroadphase() {}

    public static Aabb3d worldAabb(Aabb3d b, ShipPose pose) {
        WorldPos center = pose.toWorld(new LocalPos(b.centerX(), b.centerY(), b.centerZ()));
        double c = abs(pose.cosYaw()), s = abs(pose.sinYaw());
        double x = c * b.halfX() + s * b.halfZ(), z = s * b.halfX() + c * b.halfZ();
        return new Aabb3d(
                center.x() - x,
                center.y() - b.halfY(),
                center.z() - z,
                center.x() + x,
                center.y() + b.halfY(),
                center.z() + z);
    }

    public static Aabb3d sweptWorldAabb(
            Aabb3d bounds, ShipPose start, ShipPose end, double deltaYaw, double rMax) {
        Finite.check(deltaYaw, rMax);
        if (rMax < 0) throw new IllegalArgumentException("Negative radius");
        // Beyond one revolution use the full diameter instead of a periodic margin.
        double sine = sin(min(abs(deltaYaw), 2 * PI) / 4);
        double margin = ShipTolerances.BROADPHASE_MARGIN;
        double horizontal = 2 * (rMax * sine * sine) + margin;
        return worldAabb(bounds, start)
                .union(worldAabb(bounds, end))
                .expand(horizontal, margin, horizontal);
    }
}
