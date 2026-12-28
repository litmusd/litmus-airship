package dev.litmus.airship.core.math;

import static dev.litmus.airship.core.math.ShipTransform2D.*;

import static org.junit.jupiter.api.Assertions.*;

import static java.lang.Math.*;

import org.junit.jupiter.api.Test;

class TransformTest {
    @Test
    void drift() {
        var q = new LocalPos(128, 2, 0);
        double yaw = 0;
        for (int i = 0; i < 10_000_000; i++) {
            var pose = new ShipPose(0, 64, 0, yaw + .005);
            yaw = pose.yaw();
            var back = pose.toLocal(pose.toWorld(q));
            assertEquals(128, back.x(), 1e-11);
            assertEquals(2, back.y(), 1e-11);
            assertEquals(0, back.z(), 1e-11);
        }
        assertEquals(new LocalPos(128, 2, 0), q);
    }

    @Test
    void farOrigin() {
        double d = 30_000_000;
        for (double yaw : new double[] {PI / 2, .731, -2.6}) {
            var pose = new ShipPose(d, 64, -d, yaw);
            var q = new LocalPos(112.25, 1, 3.5);
            var near = new ShipPose(0, 64, 0, yaw).toWorld(q);
            var far = pose.toWorld(q);
            double tolerance = yaw == PI / 2 ? 1e-9 : ulp(d) / 2 + 1e-13;
            assertEquals(near.x(), far.x() - d, tolerance);
            assertEquals(near.z(), far.z() + d, tolerance);
            assertEquals(near.y(), far.y());
            assertEquals(
                    new WorldVec(.125, 1, -.25),
                    cameraRelativeOrigin(pose, new WorldPos(d - .125, 63, -d + .25)));
        }
    }

    @Test
    void wrapBoundaries() {
        for (double angle :
                new double[] {nextUp(PI), nextDown(-PI), Double.MAX_VALUE, -Double.MAX_VALUE}) {
            double wrapped = wrapYaw(angle);
            assertTrue(wrapped >= -PI && wrapped < PI);
        }
        assertEquals(toRadians(2), shortestYawDelta(toRadians(179), toRadians(-179)), 1e-14);
        assertEquals(-PI, lerpYaw(toRadians(179), toRadians(-179), .5), 1e-14);
    }

    @Test
    void conventions() {
        int[][] expected = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};
        for (int i = 0; i < 4; i++) {
            var pose = new ShipPose(2, 3, 4, i * PI / 2);
            var v = pose.toWorld(new LocalVec(0, 0, 1));
            assertEquals(expected[i][0], v.x(), 1e-14);
            assertEquals(expected[i][1], v.z(), 1e-14);
            assertEquals(1, pose.toLocal(v).z(), 1e-14);
            assertEquals(-pose.yaw(), renderRotateYRadians(pose.yaw()));
        }
        assertEquals(-PI, wrapYaw(PI));
        assertEquals(-PI, wrapYaw(-PI));
        assertEquals(0, lerpYaw(toRadians(359), toRadians(1), .5), 1e-14);
        assertThrows(IllegalArgumentException.class, () -> wrapYaw(Double.NaN));
        assertThrows(
                IllegalArgumentException.class,
                () -> new ShipPose(0, 0, 0, Double.POSITIVE_INFINITY));
    }
}
