package dev.litmus.airship.core.kinematics;

import dev.litmus.airship.core.math.*;

public final class VelocityTransfer {
    private VelocityTransfer() {}

    /** End-of-tick velocity of the ship material at q, independent of the tick chord. */
    private static WorldVel surface(ShipMotionTick tick, LocalPos q) {
        WorldVec r = tick.currPose().toWorld(new LocalVec(q.x(), q.y(), q.z()));
        WorldVel v = tick.linearVelocity();
        return new WorldVel(
                v.x() - tick.angularVelocity() * r.z(),
                v.y(),
                v.z() + tick.angularVelocity() * r.x());
    }

    public static WorldVel releaseVelocity(ShipMotionTick tick, LocalPos q, LocalVel local) {
        WorldVel v = surface(tick, q);
        WorldVec u = tick.currPose().toWorld(new LocalVec(local.x(), local.y(), local.z()));
        return new WorldVel(v.x() + u.x(), v.y() + u.y(), v.z() + u.z());
    }

    public static LocalVel boardingLocalVelocity(ShipMotionTick tick, LocalPos q, WorldVel world) {
        WorldVel v = surface(tick, q);
        LocalVec u =
                tick.currPose()
                        .toLocal(
                                new WorldVec(
                                        world.x() - v.x(), world.y() - v.y(), world.z() - v.z()));
        return new LocalVel(u.x(), u.y(), u.z());
    }
}
