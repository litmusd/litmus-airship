package dev.litmus.airship.fabric.client.render;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.litmus.airship.core.math.*;

import org.joml.Quaternionf;

final class RenderShipPose {
    private RenderShipPose() {}

    static ShipPose sample(ShipPose a, ShipPose b, double t) {
        return new ShipPose(
                a.wx() + (b.wx() - a.wx()) * t,
                a.wy() + (b.wy() - a.wy()) * t,
                a.wz() + (b.wz() - a.wz()) * t,
                ShipTransform2D.lerpYaw(a.yaw(), b.yaw(), t));
    }

    static void apply(PoseStack stack, ShipPose pose, WorldPos camera) {
        var delta = ShipTransform2D.cameraRelativeOrigin(pose, camera);
        stack.translate(delta.x(), delta.y(), delta.z());
        double half = ShipTransform2D.renderRotateYRadians(pose.yaw()) * 0.5;
        stack.mulPose(new Quaternionf(0, (float) Math.sin(half), 0, (float) Math.cos(half)));
    }
}
