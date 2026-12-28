package dev.litmus.airship.fabric.client.render;

import com.mojang.math.Axis;

import dev.litmus.airship.core.math.ShipTransform2D;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Client-only experiment. The anchor is captured once, independent of later camera motion. */
public final class ShipRenderProbe {
    private ClientLevel world;
    private Vec3 anchor;
    private int ticks;

    public void register() {
        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, access) ->
                        dispatcher.register(
                                ClientCommandManager.literal("airprobe")
                                        .executes(
                                                ctx -> {
                                                    var player = ctx.getSource().getPlayer();
                                                    world =
                                                            anchor == null
                                                                    ? ctx.getSource().getWorld()
                                                                    : null;
                                                    anchor =
                                                            world == null
                                                                    ? null
                                                                    : player.position()
                                                                            .add(0, -4, 16);
                                                    ticks = 0;
                                                    return 1;
                                                })));
        ClientTickEvents.END_CLIENT_TICK.register(
                client -> {
                    if (world != client.level) {
                        world = null;
                        anchor = null;
                    }
                    if (anchor != null) ticks++;
                });
        WorldRenderEvents.AFTER_ENTITIES.register(this::draw);
    }

    private void draw(WorldRenderContext ctx) {
        if (anchor == null || world != ctx.world() || ctx.consumers() == null) return;
        var stack = ctx.matrixStack();
        var offset = anchor.subtract(ctx.camera().getPosition());
        stack.pushPose();
        try {
            stack.translate(offset.x, offset.y, offset.z);
            stack.mulPose(
                    Axis.YP.rotation(
                            (float)
                                    ShipTransform2D.renderRotateYRadians(
                                            Math.toRadians(ticks + ctx.tickDelta()))));
            for (int x = -8; x < 8; x++)
                for (int z = -8; z < 8; z++) {
                    boolean arrow =
                            (x == 0 && z >= -4 && z <= 5)
                                    || (z >= 2 && z <= 5 && Math.abs(x) == 5 - z);
                    var block =
                            arrow
                                    ? Blocks.RED_CONCRETE
                                    : x == -8 && z == -8 ? Blocks.GOLD_BLOCK : Blocks.OAK_PLANKS;
                    stack.pushPose();
                    try {
                        stack.translate(x, 0, z);
                        Minecraft.getInstance()
                                .getBlockRenderer()
                                .renderSingleBlock(
                                        block.defaultBlockState(),
                                        stack,
                                        ctx.consumers(),
                                        LightTexture.FULL_BRIGHT,
                                        OverlayTexture.NO_OVERLAY);
                    } finally {
                        stack.popPose();
                    }
                }
        } finally {
            stack.popPose();
        }
    }
}
