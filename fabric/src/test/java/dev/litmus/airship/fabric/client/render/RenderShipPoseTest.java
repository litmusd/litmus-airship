package dev.litmus.airship.fabric.client.render;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.litmus.airship.core.math.*;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class RenderShipPoseTest {
    @Test
    void shortestArc() {
        var a = new ShipPose(0, 0, 0, Math.toRadians(359));
        var b = new ShipPose(2, 4, 6, Math.toRadians(1));
        var mid = RenderShipPose.sample(a, b, .5);
        assertEquals(0, mid.yaw(), 1e-12);
        assertEquals(1, mid.wx());
        assertEquals(2, mid.wy());
        assertEquals(3, mid.wz());
    }

    @Test
    void markerPrecision() {
        for (double d : new double[] {0, 30000000, -30000000})
            for (int i = 0; i < 1000; i++) {
                double angle = i * .017;
                var a = new ShipPose(d + .123, 80.3, -d - .456, angle);
                var b = new ShipPose(d + .223, 80.4, -d - .356, angle + .02);
                var pose = RenderShipPose.sample(a, b, .375);
                var stack = new PoseStack();
                RenderShipPose.apply(stack, pose, new WorldPos(d - 3, 79, -d + 2));
                stack.translate(-80, 0, 96);
                var marker = stack.last().pose().transformPosition(new Vector3f(8, 1, 2));
                double yaw = angle + .0075;
                assertEquals(3.1605 - 72 * Math.cos(yaw) - 98 * Math.sin(yaw), marker.x, .001);
                assertEquals(2.3375, marker.y, .001);
                assertEquals(-2.4185 - 72 * Math.sin(yaw) + 98 * Math.cos(yaw), marker.z, .001);
            }
    }
}
