package dev.litmus.airship.fabric.client.render;

import dev.litmus.airship.core.math.WorldPos;
import dev.litmus.airship.fabric.LitmusAirshipMod;
import dev.litmus.airship.fabric.client.storage.ShipyardClientChunkStore;
import dev.litmus.airship.fabric.client.storage.ShipyardClientChunkStore.Section;
import dev.litmus.airship.fabric.sync.*;
import dev.litmus.airship.fabric.sync.ShipSyncCodec.*;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.fabricmc.fabric.api.resource.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class ShipSyncSession {
    private ClientLevel world;
    private ShipRenderManager manager;
    private SyncTrack track;
    private long rejected, poses, frames;

    static boolean matches(Object handler, Object level, Object currentHandler, Object currentLevel) {
        return level != null && level == currentLevel && handler == currentHandler;
    }

    public void register() {
        for (Kind kind : Kind.values()) {
            var channel = new ResourceLocation(LitmusAirshipMod.MOD_ID, kind.path);
            ClientPlayNetworking.registerGlobalReceiver(channel, (client, handler, buffer, sender) -> {
                var level = client.level;
                try {
                    if (buffer.readableBytes() != kind.size)
                        throw new IllegalArgumentException("Wrong length for " + kind);
                    byte[] bytes = new byte[kind.size];
                    buffer.readBytes(bytes);
                    Message message = ShipSyncCodec.decode(kind, bytes);
                    client.execute(() -> {
                        if (matches(handler, level, client.getConnection(), client.level)
                                && level.dimension() == Level.OVERWORLD) {
                            if (world != level) close();
                            accept(message);
                            if (manager != null) world = level;
                        }
                    });
                } catch (IllegalArgumentException invalid) {
                    client.execute(() -> {
                        if (matches(handler, level, client.getConnection(), client.level))
                            LitmusAirshipMod.LOGGER.warn("Rejected sync message #{}: {}", ++rejected, invalid.getMessage());
                    });
                }
            });
        }
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (manager != null && world != client.level) close();
            if (track != null) track.tick();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            close();
            rejected = 0;
        });
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                new SimpleSynchronousResourceReloadListener() {
                    public ResourceLocation getFabricId() {
                        return new ResourceLocation(LitmusAirshipMod.MOD_ID, "sync_meshes");
                    }
                    public void onResourceManagerReload(ResourceManager resources) {
                        ShipSyncSession.this.reload();
                    }
                });
        WorldRenderEvents.AFTER_ENTITIES.register(this::draw);
    }

    static ShipyardClientChunkStore<BlockState> store(Start start) {
        var data = new ShipyardClientChunkStore<>(Blocks.AIR.defaultBlockState());
        for (int x = -8; x < 8; x++)
            for (int z = -8; z < 8; z++) {
                data.load(Section.at(start.id(), x, 0, z));
                data.edit(start.id(), x, 0, z, DeckPalette.state(start.deck().at(x, z)));
            }
        return data;
    }

    java.util.UUID activeId() {
        return track == null ? null : track.id;
    }

    long rejections() {
        return rejected;
    }

    void reload() {
        if (manager != null) manager.reload();
    }

    void accept(Message message) {
        // Leave headroom for camera subtraction and float matrix operations.
        Sample sample = message instanceof Start s ? s.sample()
                : message instanceof Pose p ? p.sample() : null;
        if (sample != null && (Math.abs(sample.x()) > Float.MAX_VALUE / 16
                || Math.abs(sample.y()) > Float.MAX_VALUE / 16
                || Math.abs(sample.z()) > Float.MAX_VALUE / 16)) {
            LitmusAirshipMod.LOGGER.warn("Rejected sync message #{}: position outside render range", ++rejected);
            return;
        }
        if (message instanceof Start start) {
            if (start.id().equals(activeId())) return;
            var data = store(start);
            var next = new ShipRenderManager(data, new ShipLocalBlockView(start.id(), data));
            var motion = new SyncTrack(start.id(), start.sample());
            close();
            manager = next;
            track = motion;
            poses = frames = 0;
            LitmusAirshipMod.LOGGER.info("Sync start {} {}", start.id(), start.sample());
        } else if (track != null && track.id.equals(message.id())) {
            if (message instanceof Stop) close();
            else if (message instanceof Pose pose && track.offer(pose)) poses++;
        }
    }

    private void close() {
        if (manager == null) return;
        manager.close();
        report("closed");
        manager = null;
        track = null;
        world = null;
    }

    private void report(String event) {
        LitmusAirshipMod.LOGGER.info("Sync {} poses={} gaps={} rejected={} {}",
                event, poses, track.gaps(), rejected, manager.status());
    }


    private void draw(WorldRenderContext ctx) {
        if (manager == null || ctx.world() != world || ctx.camera() == null
                || ctx.matrixStack() == null || ctx.projectionMatrix() == null) return;
        var camera = ctx.camera().getPosition();
        var stack = ctx.matrixStack();
        stack.pushPose();
        try {
            RenderShipPose.apply(stack, track.frame(ctx.tickDelta()), new WorldPos(camera.x, camera.y, camera.z));
            manager.draw(ctx);
            if (frames++ % 500 == 0) report("draw");
        } finally {
            stack.popPose();
        }
    }
}
