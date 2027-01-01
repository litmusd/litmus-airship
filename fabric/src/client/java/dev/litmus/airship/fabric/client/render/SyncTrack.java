package dev.litmus.airship.fabric.client.render;

import dev.litmus.airship.core.math.ShipPose;
import dev.litmus.airship.fabric.sync.ProbeMotion;
import dev.litmus.airship.core.math.ShipTransform2D;
import dev.litmus.airship.fabric.sync.ShipSyncCodec.*;

import java.util.UUID;

final class SyncTrack {
    final UUID id;
    private Sample pending, received;
    private ProbeMotion motion = ProbeMotion.STILL;
    private ShipPose previous, current;
    private long tick, gaps;
    private float turnDegrees;
    private boolean snapped;

    SyncTrack(UUID id, Sample initial) {
        this.id = id;
        tick = initial.tick();
        received = initial;
        previous = current = pose(initial);
    }

    private static ShipPose pose(Sample s) {
        return new ShipPose(s.x(), s.y(), s.z(), s.yaw());
    }

    boolean offer(Pose next) {
        if (!id.equals(next.id()) || next.sample().tick() <= (pending == null ? tick : pending.tick()))
            return false;
        motion = ProbeMotion.between(received,next.sample());
        received = pending = next.sample();
        return true;
    }

    void tick() {
        previous = current;
        turnDegrees = 0;
        snapped = false;
        if (pending == null) return;
        current = pose(pending);
        // Compute the full turn before collapsing the render endpoints on a gap.
        turnDegrees = (float) Math.toDegrees(ShipTransform2D.shortestYawDelta(previous.yaw(), current.yaw()));
        snapped = pending.tick() - tick > 1;
        if (snapped) {
            previous = current;
            gaps++;
        }
        tick = pending.tick();
        pending = null;
    }

    float turnDegrees() { return turnDegrees; }
    boolean snapped() { return snapped; }

    ShipPose physicsPose() { return current; }
    ProbeMotion motion() { return motion; }

    long gaps() {
        return gaps;
    }

    ShipPose frame(double delta) {
        return RenderShipPose.sample(previous, current, delta);
    }
}
