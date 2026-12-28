package dev.litmus.airship.core.math;

public final class ShipPose {
    private final double wx, wy, wz, yaw, cosYaw, sinYaw;

    public ShipPose(double wx, double wy, double wz, double yaw) {
        Finite.check(wx, wy, wz);
        this.wx = wx;
        this.wy = wy;
        this.wz = wz;
        this.yaw = ShipTransform2D.wrapYaw(yaw);
        cosYaw = Math.cos(this.yaw);
        sinYaw = Math.sin(this.yaw);
    }

    public double wx() {
        return wx;
    }

    public double wy() {
        return wy;
    }

    public double wz() {
        return wz;
    }

    public double yaw() {
        return yaw;
    }

    public double cosYaw() {
        return cosYaw;
    }

    public double sinYaw() {
        return sinYaw;
    }

    public WorldPos toWorld(LocalPos q) {
        return new WorldPos(
                wx + (cosYaw * q.x() - sinYaw * q.z()),
                wy + q.y(),
                wz + (sinYaw * q.x() + cosYaw * q.z()));
    }

    public LocalPos toLocal(WorldPos p) {
        double x = p.x() - wx, z = p.z() - wz;
        return new LocalPos(cosYaw * x + sinYaw * z, p.y() - wy, -sinYaw * x + cosYaw * z);
    }

    public WorldVec toWorld(LocalVec v) {
        return new WorldVec(
                cosYaw * v.x() - sinYaw * v.z(), v.y(), sinYaw * v.x() + cosYaw * v.z());
    }

    public LocalVec toLocal(WorldVec v) {
        return new LocalVec(
                cosYaw * v.x() + sinYaw * v.z(), v.y(), -sinYaw * v.x() + cosYaw * v.z());
    }
}
