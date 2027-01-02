package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.fabric.LitmusAirshipMod;
import dev.litmus.airship.core.math.ShipPose;
import dev.litmus.airship.fabric.entity.ShipPlayerMovement;
import dev.litmus.airship.fabric.entity.ShipExternalCollision;
import dev.litmus.airship.fabric.entity.ShipItemMovement;
import dev.litmus.airship.fabric.sync.ShipImage;
import dev.litmus.airship.fabric.sync.EditRequest;
import dev.litmus.airship.fabric.sync.MiningUpdate;
import dev.litmus.airship.fabric.sync.DeckPalette;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import dev.litmus.airship.fabric.sync.LidUpdate;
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
    final java.util.List<net.minecraft.world.phys.AABB> pistonSweep = new java.util.ArrayList<>();
    final ShipRails rails = new ShipRails();
    final ShipSigns signs = new ShipSigns();
    private final ShipSpawnerViews previews = new ShipSpawnerViews();
    final ShipFluidBoundary fluids = new ShipFluidBoundary();
    SyncRun<ServerPlayer> currentRun() { return active; }
    private final dev.litmus.airship.fabric.entity.ShipMobMovement mobs = new dev.litmus.airship.fabric.entity.ShipMobMovement();
    private final ShipItemMovement items = new ShipItemMovement();

    private final Map<ServerPlayer, ShipPlayerMovement> riders = new HashMap<>();

    private final Map<ServerPlayer, ShipEditor> editors = new HashMap<>();

    private Set<LidUpdate> openLids = Set.of();
    private final Set<ServerPlayer> newViewers = new HashSet<>();

    private void sendLid(ServerPlayer viewer, LidUpdate update) {
        if (viewer.hasDisconnected() || !ServerPlayNetworking.canSend(viewer,LidUpdate.CHANNEL)) return;
        var buffer = PacketByteBufs.create();
        update.write(buffer);
        ServerPlayNetworking.send(viewer,LidUpdate.CHANNEL,buffer);
    }

    private void updateLids() {
        var next = new HashSet<LidUpdate>();
        editors.forEach((player,editor) -> {
            var lid = editor.openLid(player);
            if (lid!=null && active.visible(player)) next.add(lid);
        });
        // Bootstrap can follow a stop that just closed the last menu. Recompute
        // first, so the new client sees only lids that are still open.
        if (newViewers.isEmpty() && next.equals(openLids)) return;
        for (var viewer : riders.keySet()) {
            if (!active.visible(viewer)) continue;
            if (newViewers.contains(viewer)) {
                for (var lid : next) sendLid(viewer,lid);
                continue;
            }
            for (var lid : openLids) if (!next.contains(lid))
                sendLid(viewer,new LidUpdate(lid.ship(),lid.index(),false));
            for (var lid : next) if (!openLids.contains(lid)) sendLid(viewer,lid);
        }
        newViewers.clear();
        openLids = next;
    }

    void broadcast(MiningUpdate update) {
        for (var viewer : riders.keySet()) {
            if (!active.visible(viewer) || viewer.hasDisconnected()
                    || !ServerPlayNetworking.canSend(viewer,MiningUpdate.CHANNEL)) continue;
            var buf = PacketByteBufs.create();
            update.write(buf);
            ServerPlayNetworking.send(viewer,MiningUpdate.CHANNEL,buf);
        }
    }

    static void registerEdits() {
        ShipSigns.register();
        ServerPlayNetworking.registerGlobalReceiver(MiningUpdate.CHANNEL,(server,player,handler,buf,sender) -> {
            if (buf.readableBytes()!=16) return;
            var ship = buf.readUUID();
            server.execute(() -> {
                var level = server.getLevel(ShipyardLevel.KEY);
                if (level==null) return;
                var sync = ShipyardProbe.of(level).sync;
                var editor = sync.editors.get(player);
                if (editor!=null && sync.active!=null && sync.active.matches(ship)) editor.cancel(sync);
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(EditRequest.CHANNEL,(server,player,handler,buf,sender) -> {
            var request = EditRequest.read(buf);
            if (request==null) return;
            server.execute(() -> {
                var level = server.getLevel(ShipyardLevel.KEY);
                if (level==null || player.hasDisconnected()) return;
                var yard = ShipyardProbe.of(level);
                var sync = yard.sync;
                var editor = sync.editors.get(player);
                if (editor!=null && sync.active!=null) editor.handle(player,yard,sync.active,request);
            });
        });
    }

    private void unbind(ServerPlayer player) {
        newViewers.remove(player);
        var editor = editors.remove(player);
        if (editor!=null) {
            editor.cancel(this);
            editor.releaseMenu(player);
        }
        if (riders.remove(player) != null) ShipPlayerMovement.bind(player, null);
    }

    private void movePlayers() {
        var sample = active.sample();
        var pose = new ShipPose(sample.x(), sample.y(), sample.z(), sample.yaw());
        var image = active.image();
        for (var entry : riders.entrySet()) {
            var player = entry.getKey();
            if (!active.visible(player)) continue;
            var movement = entry.getValue();
            movement.prepare(player, pose, active.motion(), (x,y,z) ->
                    DeckPalette.state(image.get(ShipImage.index(x, y, z))));
            movement.apply(player);
        }
    }

    private static ResourceLocation channel(Channel kind) {
        return new ResourceLocation(LitmusAirshipMod.MOD_ID, kind.path);
    }

    private boolean send(ServerPlayer player, Packet message) {
        if (message instanceof Stop) unbind(player);
        if (player.hasDisconnected() || !player.connection.isAcceptingMessages()) return false;
        var buffer = PacketByteBufs.create();
        buffer.writeBytes(ShipUpdateCodec.encode(message));
        ServerPlayNetworking.send(player, channel(message.channel()), buffer);
        if (message instanceof Bootstrap) {
            var movement = new ShipPlayerMovement();
            riders.put(player, movement);
            editors.put(player,new ShipEditor());
            newViewers.add(player);
            ShipPlayerMovement.bind(player, movement);
        }
        return true;
    }

    static int execute(CommandSourceStack source, String action) {
        return execute(source, action, 0);
    }

    static int execute(CommandSourceStack source, String action, int degrees) {
        try {
            var level = ShipyardLevel.resolve(source.getServer());
            var yard = ShipyardProbe.of(level);
            var sync = yard.sync;
            switch (action) {
                case "status" -> {}
                case "stop" -> sync.stop();
                case "dock" -> {
                    if (source.getLevel().dimension() != Level.OVERWORLD)
                        throw new IllegalStateException("Build the dock in the overworld");
                    DockFixture dock;
                    if (sync.active == null) {
                        var at = source.getPosition();
                        dock = DockFixture.plan(at.x,at.y+8,at.z);
                    } else {
                        sync.active.requireStationary();
                        var at = sync.active.sample();
                        if (Math.abs(at.yaw()) > 1e-10)
                            throw new IllegalStateException("Set yaw to zero before adding the dock");
                        dock = DockFixture.plan(at.x(),at.y(),at.z());
                    }
                    String result = dock.install(source.getLevel());
                    source.sendSuccess(Component.literal(result),false);
                    return 1;
                }
                case "cabin" -> {
                    if (sync.active != null) throw new IllegalStateException("Stop current run first");
                    CabinFixture.install(level, yard.readyChunk());
                    source.sendSuccess(Component.literal("Cabin installed on the test deck"), false);
                    return 1;
                }
                case "create" -> {
                    if (sync.active != null) throw new IllegalStateException("Stop current run first");
                    SyncDeckFixture.create(level, yard.readyChunk());
                }
                case "shift" -> sync.requireRun().shift(degrees);
                case "pause" -> sync.requireRun().pause();
                case "yaw" -> sync.requireRun().yaw(degrees);
                case "run", "resume" -> {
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
                        var hull = new Hull();
                        var world = source.getServer().overworld();
                        sync.active.guard((a,b,image) -> {
                            if (a.tick()!=b.tick() && !sync.pistonSweep.isEmpty()) {
                                var terrain = new dev.litmus.airship.fabric.entity.LoadedTerrain(world,
                                        net.minecraft.world.phys.shapes.CollisionContext.empty());
                                var obstruction = Hull.check(sync.pistonSweep,a,b,terrain::shapes);
                                if (obstruction!=null) return obstruction;
                            }
                            var blocked = hull.test(world,a,b,image);
                            if (blocked!=null || a.tick()==b.tick()) return blocked;
                            return ShipExternalCollision.guard(sync.riders.keySet(),sync.mobs.bodies(),
                                    new ShipPose(a.x(),a.y(),a.z(),a.yaw()),
                                    new ShipPose(b.x(),b.y(),b.z(),b.yaw()),
                                    (x,y,z) -> DeckPalette.state(image.get(ShipImage.index(x,y,z))));
                        });
                    }
                    if (action.equals("resync")) sync.requireRun().resync(player);
                    else sync.requireRun().watch(player, message -> sync.send(player, message));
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
        unbind(player);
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
            if (capture.moving()==null) pistonSweep.clear();
            if (capture.moving() == null) active.tick(capture.image());
            else active.hold(capture.moving());
            if (capture.moving()==null) fluids.tick(yard.readyChunk(),ShipAutomation.pose(active));
            signs.update(yard,active,riders.keySet(),newViewers);
            previews.update(yard,active,riders.keySet(),newViewers);
            updateLids();
            movePlayers();
            ShipAutomation.pressPlates(yard.readyChunk(),active);
            var sample = active.sample();
            mobs.tick(yard.readyChunk().getLevel().getServer().overworld(),ShipAutomation.pose(active),active.motion(),
                    (x,y,z) -> DeckPalette.state(active.image().get(ShipImage.index(x,y,z))));
            items.tick(yard.readyChunk().getLevel().getServer().overworld(),
                    new ShipPose(sample.x(),sample.y(),sample.z(),sample.yaw()),active.motion(),
                    (x,y,z) -> DeckPalette.state(active.image().get(ShipImage.index(x,y,z))));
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
            openLids = Set.of();
            mobs.clear();
            items.clear();
            active = null;
            rails.clear();
            signs.clear();
            previews.clear();
            fluids.clear();
            pistonSweep.clear();
        }
    }
}
