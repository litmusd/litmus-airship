package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.fabric.LitmusAirshipMod;
import dev.litmus.airship.fabric.sync.ShipUpdateCodec;
import dev.litmus.airship.fabric.sync.ShipUpdateCodec.*;
import dev.litmus.airship.fabric.sync.ShipSyncCodec.*;

import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

final class ShipSyncProbe {
    private SyncRun<ServerPlayer> active;

    private static ResourceLocation channel(Channel kind) {
        return new ResourceLocation(LitmusAirshipMod.MOD_ID, kind.path);
    }

    private static boolean send(ServerPlayer player, Packet message) {
        if (player.hasDisconnected() || !player.connection.isAcceptingMessages()) return false;
        var buffer = PacketByteBufs.create();
        buffer.writeBytes(ShipUpdateCodec.encode(message));
        ServerPlayNetworking.send(player, channel(message.channel()), buffer);
        return true;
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
                case "start", "watch", "resync" -> {
                    yard.readyChunk();
                    if (!(source.getEntity() instanceof ServerPlayer player)
                            || player.level.dimension() != Level.OVERWORLD)
                        throw new IllegalStateException("Requires an overworld player");
                    for (Channel kind : Channel.values())
                        if (!ServerPlayNetworking.canSend(player, channel(kind)))
                            throw new IllegalStateException("Update the development client, missing " + kind.path);
                    if (action.equals("start")) {
                        if (sync.active != null) throw new IllegalStateException("Already started");
                        var origin = new Sample(0, player.getX(), player.getY() + 8, player.getZ(), 0);
                        sync.active = new SyncRun<>(origin, (viewer, pose) ->
                                viewer.distanceToSqr(pose.x(), pose.y(), pose.z()));
                    }
                    if (action.equals("resync")) sync.requireRun().resync(player);
                    else sync.requireRun().watch(player, message -> send(player, message));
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
        else try {
            long start = System.nanoTime();
            var capture = SyncDeckFixture.scan(yard.readyChunk());
            active.captureNanos(System.nanoTime() - start);
            if (capture.moving() == null) active.tick(capture.image());
            else active.hold(capture.moving());
        } catch (IllegalStateException | ArithmeticException failure) {
            String reason = "Sync stopped: " + failure.getMessage();
            LitmusAirshipMod.LOGGER.error(reason);
            yard.readyChunk().getLevel().getServer().getPlayerList()
                    .broadcastSystemMessage(Component.literal(reason), false);
            stop();
        }
    }

    void stop() {
        if (active != null) {
            LitmusAirshipMod.LOGGER.info("Stopping {}", active.status());
            active.stop();
            active = null;
        }
    }
}
