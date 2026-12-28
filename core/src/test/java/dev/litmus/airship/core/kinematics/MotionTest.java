package dev.litmus.airship.core.kinematics;

import static org.junit.jupiter.api.Assertions.*;

import dev.litmus.airship.core.math.*;

import org.junit.jupiter.api.Test;

class MotionTest {
    @Test
    void transfer() {
        var start = new ShipPose(0, 0, 0, 3.1);
        var end = new ShipPose(.4, 0, 0, 3.2);
        var q = new LocalPos(5, 3, -7);
        var local = new LocalVel(1, 2, 3);
        var stop = new ShipMotionTick(start, end, .1, new WorldVel(0, 0, 0), 0);
        var rotated = end.toWorld(new LocalVec(1, 2, 3));
        assertEquals(
                new WorldVel(rotated.x(), 2, rotated.z()),
                VelocityTransfer.releaseVelocity(stop, q, local));
        var tick = new ShipMotionTick(start, end, .1, new WorldVel(.2, -.4, .3), -.05);
        assertEquals(.1, tick.appliedDeltaYaw());
        var world = VelocityTransfer.releaseVelocity(tick, q, local);
        var back = VelocityTransfer.boardingLocalVelocity(tick, q, world);
        assertEquals(1, back.x(), 1e-12);
        assertEquals(2, back.y(), 1e-12);
        assertEquals(3, back.z(), 1e-12);
        var spin = new ShipMotionTick(start, start, 0, new WorldVel(0, 0, 0), 1);
        assertEquals(
                new WorldVel(-start.sinYaw(), 0, start.cosYaw()),
                VelocityTransfer.releaseVelocity(
                        spin, new LocalPos(1, 0, 0), new LocalVel(0, 0, 0)));
    }

    @Test
    void limits() {
        var d = new WorldVec(3, 4, 0);
        var step = RimSpeedLimiter.clamp(128, d, -.1);
        var v = step.deltaWorld();
        double speed = Math.hypot(v.x(), v.y());
        assertEquals(.8, speed + 128 * Math.abs(step.deltaYaw()), 1e-12);
        assertEquals(-50, speed / step.deltaYaw(), 1e-12);
        assertEquals(2, step.substeps());
        assertEquals(1, RimSpeedLimiter.clamp(0, new WorldVec(0, 0, 0), 0).substeps());
        assertThrows(IllegalArgumentException.class, () -> RimSpeedLimiter.clamp(-1, d, 0));
        assertThrows(IllegalArgumentException.class, () -> RimSpeedLimiter.clamp(1, d, Double.NaN));
    }
}
