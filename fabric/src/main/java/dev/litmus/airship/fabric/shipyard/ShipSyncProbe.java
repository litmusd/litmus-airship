package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.fabric.LitmusAirshipMod;
import dev.litmus.airship.fabric.sync.ShipSyncCodec;
import dev.litmus.airship.fabric.sync.ShipSyncCodec.*;

import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

final class ShipSyncProbe {
    private SyncRun<ServerPlayer> active;

    private static ResourceLocation channel(Kind kind) {
        return new ResourceLocation(LitmusAirshipMod.MOD_ID, kind.path);
    }

    private static void send(ServerPlayer player, Message message) {
        if (player.hasDisconnected()) return;
        var buffer = PacketByteBufs.create();
        buffer.writeBytes(ShipSyncCodec.encode(message));
        ServerPlayNetworking.send(player, channel(message.kind()), buffer);
    }

    static int execute(CommandSourceStack source, String action) {
        try {
            var level = ShipyardLevel.resolve(source.getServer());
            var yard = ShipyardProbe.of(level);
            var sync = yard.sync;
            switch (action) {
                case "status" -> {}
                case "stop" -> sync.stop();
                case "create" -> {
                    if (sync.active != null) throw new IllegalStateException("Stop current run first");
                    SyncDeckFixture.create(level, yard.readyChunk());
                }
                case "run" -> {
                    yard.readyChunk();
                    sync.requireRun().run();
                }
                case "start", "watch" -> {
                    var chunk = yard.readyChunk();
                    if (!(source.getEntity() instanceof ServerPlayer player)
                            || player.level.dimension() != Level.OVERWORLD)
                        throw new IllegalStateException("Requires an overworld player");
                    for (Kind kind : Kind.values())
                        if (!ServerPlayNetworking.canSend(player, channel(kind)))
                            throw new IllegalStateException("Client lacks " + kind.path);
                    if (action.equals("start")) {
                        if (sync.active != null) throw new IllegalStateException("Already started");
                        var origin = new Sample(0, player.getX(), player.getY() + 8, player.getZ(), 0);
                        sync.active = new SyncRun<>(origin, SyncDeckFixture.capture(chunk));
                    }
                    sync.requireRun().watch(player, message -> send(player, message));
                }
                default -> throw new IllegalArgumentException(action);
            }
            String status = sync.active == null ? "Sync inactive" : sync.active.status();
            source.sendSuccess(Component.literal(status), false);
            return 1;
        } catch (IllegalStateException error) {
            source.sendFailure(Component.literal(error.getMessage()));
            return 0;
        }
    }

    private SyncRun<ServerPlayer> requireRun() {
        if (active == null) throw new IllegalStateException("Use sync start first");
        return active;
    }

    void disconnect(ServerPlayer player) {
        if (active != null) active.disconnect(player);
    }

    void remove(ServerPlayer player) {
        if (active != null) active.remove(player);
    }

    void tick(ShipyardProbe yard) {
        if (active == null) return;
        if (!yard.ready()) stop();
        else active.tick();
    }

    void stop() {
        if (active != null) {
            LitmusAirshipMod.LOGGER.info("Stopping {}", active.status());
            active.stop();
            active = null;
        }
    }
}
