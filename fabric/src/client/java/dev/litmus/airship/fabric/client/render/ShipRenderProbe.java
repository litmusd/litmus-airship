package dev.litmus.airship.fabric.client.render;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.*;

import com.mojang.brigadier.arguments.DoubleArgumentType;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.LitmusAirshipMod;

import net.fabricmc.fabric.api.client.command.v2.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.fabricmc.fabric.api.resource.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.phys.Vec3;

public final class ShipRenderProbe {
    private DeckFixture deck;
    private ClientLevel world;
    private ShipRenderManager manager;
    private Vec3 anchor;
    private ShipPose previous, current;
    private boolean running, far;
    private int ticks;

    private void close() {
        if (manager != null) {
            manager.close();
            LitmusAirshipMod.LOGGER.info("Deck closed {}", manager.status());
        }
        deck = null;
        manager = null;
        world = null;
        anchor = null;
        previous = current = null;
    }

    public void register() {
        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, access) -> {
                    var root =
                            literal("airprobe")
                                    .executes(ctx -> command(ctx.getSource(), "toggle", 0));
                    for (String action :
                            new String[] {
                                "status", "run", "freeze", "step", "reset", "far", "edit", "unload",
                                "restore", "dim", "bright"
                            }) {
                        root.then(
                                literal(action)
                                        .executes(ctx -> command(ctx.getSource(), action, 0)));
                    }
                    var degrees = argument("degrees", DoubleArgumentType.doubleArg(-360, 360));
                    degrees.executes(
                            ctx ->
                                    command(
                                            ctx.getSource(),
                                            "yaw",
                                            DoubleArgumentType.getDouble(ctx, "degrees")));
                    root.then(literal("yaw").then(degrees));
                    dispatcher.register(root);
                });
        ClientTickEvents.END_CLIENT_TICK.register(
                client -> {
                    if (world != client.level) close();
                    if (manager != null && running) advance();
                });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> close());
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(
                        new SimpleSynchronousResourceReloadListener() {
                            @Override
                            public ResourceLocation getFabricId() {
                                return new ResourceLocation(LitmusAirshipMod.MOD_ID, "deck_meshes");
                            }

                            @Override
                            public void onResourceManagerReload(ResourceManager resources) {
                                if (manager != null) manager.reload();
                            }
                        });
        WorldRenderEvents.AFTER_ENTITIES.register(this::draw);
    }

    private int command(FabricClientCommandSource source, String action, double degrees) {
        if (world != source.getWorld()) close();
        if (action.equals("toggle")) {
            if (manager != null) {
                close();
                return 1;
            }
            world = source.getWorld();
            var player = source.getPlayer();
            anchor = player.position().add(0, player.isSpectator() ? -4 : 2, 16);
            deck = new DeckFixture();
            manager = new ShipRenderManager(deck.data, deck.view);
            far = false;
            running = true;
            reset();
            return 1;
        }
        if (manager == null) {
            source.sendFeedback(Component.literal("Use /airprobe to start"));
            return 0;
        }
        switch (action) {
            case "status" -> source.sendFeedback(Component.literal(manager.status()));
            case "edit" -> deck.edit();
            case "unload" -> deck.unload();
            case "restore" -> deck.restore();
            case "dim" -> deck.view.light(4);
            case "bright" -> deck.view.light(15);
            case "run" -> running = true;
            case "freeze" -> {
                running = false;
                previous = current;
            }
            case "step" -> {
                running = false;
                advance();
                previous = current;
            }
            case "reset" -> {
                running = false;
                reset();
            }
            case "far" -> far = !far;
            case "yaw" -> {
                running = false;
                previous =
                        current =
                                new ShipPose(
                                        current.wx(),
                                        current.wy(),
                                        current.wz(),
                                        Math.toRadians(degrees));
            }
        }
        return 1;
    }

    private void reset() {
        ticks = 0;
        previous = current = new ShipPose(anchor.x, anchor.y, anchor.z, 0);
    }

    private void advance() {
        previous = current;
        current =
                new ShipPose(
                        anchor.x + 2 * Math.sin(++ticks * .025),
                        anchor.y,
                        anchor.z,
                        current.yaw() + Math.toRadians(2));
    }

    private void draw(WorldRenderContext ctx) {
        if (manager == null
                || world != ctx.world()
                || ctx.matrixStack() == null
                || ctx.projectionMatrix() == null
                || ctx.camera() == null) return;
        var stack = ctx.matrixStack();
        var camera = ctx.camera().getPosition();
        var pose = RenderShipPose.sample(previous, current, ctx.tickDelta());
        double d = far ? 30000000 : 0;
        if (far) pose = new ShipPose(pose.wx() + d, pose.wy(), pose.wz() - d, pose.yaw());
        stack.pushPose();
        try {
            RenderShipPose.apply(stack, pose, new WorldPos(camera.x + d, camera.y, camera.z - d));
            manager.draw(ctx);
        } finally {
            stack.popPose();
        }
    }
}
