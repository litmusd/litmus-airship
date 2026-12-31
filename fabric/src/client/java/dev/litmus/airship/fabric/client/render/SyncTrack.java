package dev.litmus.airship.fabric.client.render;

import dev.litmus.airship.core.math.ShipPose;
import dev.litmus.airship.fabric.sync.ShipSyncCodec.*;

import java.util.UUID;

final class SyncTrack {
    final UUID id;
    private Sample pending;
    private ShipPose previous, current;
    private long tick, gaps;

    SyncTrack(UUID id, Sample initial) {
        this.id = id;
        tick = initial.tick();
        previous = current = pose(initial);
    }

    private static ShipPose pose(Sample s) {
        return new ShipPose(s.x(), s.y(), s.z(), s.yaw());
    }

    boolean offer(Pose next) {
        if (!id.equals(next.id()) || next.sample().tick() <= (pending == null ? tick : pending.tick()))
            return false;
        pending = next.sample();
        return true;
    }

    void tick() {
        previous = current;
        if (pending == null) return;
        current = pose(pending);
        if (pending.tick() - tick > 1) {
            previous = current;
            gaps++;
        }
        tick = pending.tick();
        pending = null;
    }

    ShipPose physicsPose() { return current; }
    boolean orbiting() { return tick > 0; }

    long gaps() {
        return gaps;
    }

    ShipPose frame(double delta) {
        return RenderShipPose.sample(previous, current, delta);
    }
}
