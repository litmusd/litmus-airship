package dev.litmus.airship.core.collision;

import dev.litmus.airship.core.math.*;

public final class OrientedBox2D {
    private final WorldPos center;
    private final double hx, hy, hz;
    private final WorldVec localX, localZ;

    private OrientedBox2D(
            WorldPos center, double hx, double hy, double hz, WorldVec localX, WorldVec localZ) {
        this.center = center;
        this.hx = hx;
        this.hy = hy;
        this.hz = hz;
        this.localX = localX;
        this.localZ = localZ;
    }

    public static OrientedBox2D fromLocalAabb(Aabb3d b, ShipPose p) {
        return new OrientedBox2D(
                p.toWorld(new LocalPos(b.centerX(), b.centerY(), b.centerZ())),
                b.halfX(),
                b.halfY(),
                b.halfZ(),
                new WorldVec(p.cosYaw(), 0, p.sinYaw()),
                new WorldVec(-p.sinYaw(), 0, p.cosYaw()));
    }

    public OrientedBox2D translate(WorldVec v) {
        return new OrientedBox2D(
                new WorldPos(center.x() + v.x(), center.y() + v.y(), center.z() + v.z()),
                hx,
                hy,
                hz,
                localX,
                localZ);
    }

    public WorldPos center() {
        return center;
    }

    public double hx() {
        return hx;
    }

    public double hy() {
        return hy;
    }

    public double hz() {
        return hz;
    }

    public WorldVec localX() {
        return localX;
    }

    public WorldVec localZ() {
        return localZ;
    }
}
