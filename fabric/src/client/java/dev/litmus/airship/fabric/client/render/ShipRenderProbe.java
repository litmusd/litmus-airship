package dev.litmus.airship.fabric.client.render;

import com.mojang.math.Axis;

import dev.litmus.airship.core.math.ShipTransform2D;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Client-only experiment. The anchor is captured once, independent of later camera motion. */
public final class ShipRenderProbe {
    private ClientLevel world;
    private Vec3 anchor;
    private int ticks;
    private ShipRenderManager manager;

    private String status() {
        return manager == null ? "off" : manager.status();
    }

    private void close() {
        if (manager != null) manager.close();
        manager = null;
        world = null;
        anchor = null;
    }

    public void register() {
        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, access) ->
                        dispatcher.register(
                                ClientCommandManager.literal("airprobe")
                                        .then(
                                                ClientCommandManager.literal("status")
                                                        .executes(
                                                                ctx -> {
                                                                    ctx.getSource()
                                                                            .sendFeedback(
                                                                                    Component
                                                                                            .literal(
                                                                                                    status()));
                                                                    return 1;
                                                                }))
                                        .executes(
                                                ctx -> {
                                                    var player = ctx.getSource().getPlayer();
                                                    if (manager != null) close();
                                                    else {
                                                        world = ctx.getSource().getWorld();
                                                        anchor = player.position().add(0, -4, 16);
                                                        var deck = new DeckFixture();
                                                        manager =
                                                                new ShipRenderManager(
                                                                        deck.data, deck.view);
                                                    }
                                                    ticks = 0;
                                                    return 1;
                                                })));
        ClientTickEvents.END_CLIENT_TICK.register(
                client -> {
                    if (world != client.level) {
                        close();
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
            manager.draw(ctx);
        } finally {
            stack.popPose();
        }
    }
}
