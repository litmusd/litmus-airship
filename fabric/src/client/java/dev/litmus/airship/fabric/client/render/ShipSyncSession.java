package dev.litmus.airship.fabric.client.render;

import dev.litmus.airship.core.math.WorldPos;
import dev.litmus.airship.fabric.entity.ShipPlayerMovement;
import dev.litmus.airship.fabric.entity.ShipItemMovement;
import dev.litmus.airship.fabric.sync.ShipUpdateCodec.*;
import java.util.UUID;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.HitResult;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class ShipSyncSession {
    public interface InputOwner {
        void airship$bindInput(ShipSyncSession session);
    }

    private final ShipMiningRenderer mining = new ShipMiningRenderer();
    private final ShipItemMovement items = new ShipItemMovement();
    private boolean miningHeld;
    private int nextPlace;
    private BlockState cell(int i) {
        var p = ShipTarget.local(i);
        return data.read(track.id,p.getX(),p.getY(),p.getZ()).orElseThrow();
    }

    private ShipTarget pick(float partial, dev.litmus.airship.core.math.ShipPose pose) {
        var client = Minecraft.getInstance();
        if (owner==null || client.player!=owner || client.level!=world || owner.isSpectator()
                || client.getCameraEntity()!=owner || client.gameMode==null) return null;
        var eye = owner.getEyePosition(partial);
        var target = ShipTarget.pick(pose,eye,owner.getViewVector(partial),
                client.gameMode.getPickRange(),this::cell,owner.getMainHandItem().is(net.minecraft.world.item.Items.BUCKET));
        return nearest(eye,client.hitResult,target);
    }

    static ShipTarget nearest(net.minecraft.world.phys.Vec3 eye, HitResult vanilla, ShipTarget target) {
        if (target==null || vanilla!=null && vanilla.getType()!=HitResult.Type.MISS
                && eye.distanceTo(vanilla.getLocation())<=target.distance()) return null;
        return target;
    }

    public boolean input(boolean place) {
        if (track==null || owner==null || owner.isUsingItem() || !owner.mayBuild()
                || !ClientPlayNetworking.canSend(EditRequest.CHANNEL)) return false;
        var hit = pick(1,track.physicsPose());
        if (hit==null) return false;
        if (place && !DeckPalette.usable(cell(hit.index()))
                && !DeckPalette.tool(owner.getMainHandItem())
                && !(owner.getMainHandItem().getItem() instanceof net.minecraft.world.item.BlockItem)) return false;
        var client = Minecraft.getInstance();
        if (client.gameMode.isDestroying()) client.gameMode.stopDestroyBlock();
        if (place && owner.tickCount<nextPlace) return true;
        if (place) nextPlace = owner.tickCount+4;
        else miningHeld = true;
        var buf = net.fabricmc.fabric.api.networking.v1.PacketByteBufs.create();
        new EditRequest(track.id,revision,hit.index(),hit.face(),place).write(buf);
        ClientPlayNetworking.send(EditRequest.CHANNEL,buf);
        owner.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        return true;
    }

    private void outline(WorldRenderContext ctx) {
        if (ctx.consumers()==null || Minecraft.getInstance().options.hideGui) return;
        var hit = pick(ctx.tickDelta(),track.frame(ctx.tickDelta()));
        if (hit==null) return;
        var p = ShipTarget.local(hit.index());
        var shape = cell(hit.index()).getShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,p);
        var lines = ctx.consumers().getBuffer(RenderType.lines());
        for (var part : shape.toAabbs())
            LevelRenderer.renderLineBox(ctx.matrixStack(),lines,part.move(p).inflate(.002),
                    .08f,.08f,.08f,.8f);
    }

    private ClientLevel world;
    private ShipPlayerMovement movement;
    private net.minecraft.client.player.LocalPlayer owner;
    private ShipRenderManager manager;
    private SyncTrack track;
    private ShipyardClientChunkStore<BlockState> data;
    private long revision, drawnRevision;

    long revision() { return revision; }
    private long rejected, poses, frames;

    static boolean matches(Object handler, Object level, Object currentHandler, Object currentLevel) {
        return level != null && level == currentLevel && handler == currentHandler;
    }

    public void register() {
        ClientPlayNetworking.registerGlobalReceiver(SpawnerView.CHANNEL,(client,handler,buffer,sender) -> {
            var update = SpawnerView.read(buffer);
            if (update==null) return;
            client.execute(() -> {
                if (handler==client.getConnection() && update.ship().equals(activeId()))
                    manager.preview(ShipTarget.local(update.index()),update);
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(ShipText.CHANNEL,(client,handler,buffer,sender) -> {
            var text = ShipText.read(buffer);
            if (text==null) return;
            client.execute(() -> {
                if (handler!=client.getConnection() || !text.ship().equals(activeId())) return;
                if (text.edit()) client.setScreen(new ShipSignScreen(text));
                else manager.text(ShipTarget.local(text.index()),text.lines());
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(LidUpdate.CHANNEL,(client,handler,buffer,sender) -> {
            var lid = LidUpdate.read(buffer);
            if (lid==null) return;
            client.execute(() -> {
                if (handler==client.getConnection() && lid.ship().equals(activeId()))
                    manager.lid(ShipTarget.local(lid.index()),lid.open());
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(MiningUpdate.CHANNEL,(client,handler,buffer,sender) -> {
            var update = MiningUpdate.read(buffer);
            if (update==null) return;
            client.execute(() -> {
                if (handler!=client.getConnection() || owner==null || client.player!=owner
                        || !update.ship().equals(activeId()) || revision!=update.revision()) return;
                if (update.miner()!=owner.getId() || miningHeld) mining.accept(update);
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (owner==null || track==null) return;
            mining.tick();
            manager.tickLids();
            if (miningHeld && (!client.options.keyAttack.isDown() || client.screen!=null
                    || pick(1,track.physicsPose())==null)) {
                miningHeld = false;
                mining.remove(owner.getId());
                if (client.getConnection()!=null && ClientPlayNetworking.canSend(MiningUpdate.CHANNEL)) {
                    var buf = net.fabricmc.fabric.api.networking.v1.PacketByteBufs.create();
                    buf.writeUUID(track.id);
                    ClientPlayNetworking.send(MiningUpdate.CHANNEL,buf);
                }
            }
        });
        for (Channel kind : Channel.values()) {
            var channel = new ResourceLocation(LitmusAirshipMod.MOD_ID, kind.path);
            ClientPlayNetworking.registerGlobalReceiver(channel, (client, handler, buffer, sender) -> {
                var level = client.level;
                var player = client.player;
                int length = buffer.readableBytes();
                int offset = buffer.readerIndex();
                UUID id = length < 16 ? null : new UUID(buffer.getLong(offset), buffer.getLong(offset + 8));
                try {
                    kind.checkLength(length, length < 34 ? 0 : buffer.getUnsignedShort(offset + 32));
                    byte[] bytes = new byte[length];
                    buffer.readBytes(bytes);
                    Packet message = ShipUpdateCodec.decode(kind, bytes);
                    client.execute(() -> {
                        if (player == client.player && matches(handler, level, client.getConnection(), client.level)
                                && level.dimension() == Level.OVERWORLD) {
                            if (world != level || owner != player) close();
                            accept(message);
                            if (manager != null) {
                                world = level;
                                owner = player;
                            }
                        }
                    });
                } catch (IllegalArgumentException invalid) {
                    client.execute(() -> {
                        if (player == client.player && matches(handler, level, client.getConnection(), client.level))
                            reject(kind, id, invalid.getMessage());
                    });
                }
            });
        }
        ClientTickEvents.END_WORLD_TICK.register(level -> {
            if (track!=null && world==level) items.tick(level,track.physicsPose(),track.motion(),
                    (x,y,z) -> cell(ShipImage.index(x,y,z)));
        });
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            ((InputOwner)client).airship$bindInput(this);
            if (manager != null && (world != client.level || owner != client.player)) close();
            if (track == null || owner == null) return;
            track.tick();
            if (movement == null) {
                movement = new ShipPlayerMovement();
                ShipPlayerMovement.bind(owner, movement);
            }
            float turn = movement.turnWithShip(owner, track.turnDegrees(), track.snapped());
            // Keep first-person hand sway relative to mouse input during a steady turn.
            owner.yBob += turn;
            movement.prepare(owner, track.physicsPose(), track.motion(), (x,y,z) ->
                    data.read(track.id, x, y, z).orElseThrow());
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

    void reject(Channel kind, UUID id, String reason) {
        if (id != null && activeId() != null && !id.equals(activeId())) return;
        LitmusAirshipMod.LOGGER.warn("Rejected sync message #{}: {}", ++rejected, reason);
        if (kind == Channel.DELTA || kind == Channel.START) close();
    }

    static ShipyardClientChunkStore<BlockState> store(Bootstrap start) {
        var data = new ShipyardClientChunkStore<>(Blocks.AIR.defaultBlockState());
        for (int x : new int[]{-8, 0})
            for (int z : new int[]{-8, 0}) data.load(Section.at(start.id(), x, 0, z));
        for (int i = 0; i < ShipImage.SIZE; i++) edit(data, start.id(), i, start.image().get(i));
        return data;
    }

    private static void edit(ShipyardClientChunkStore<BlockState> data, UUID id, int i, int state) {
        data.edit(id, i % 16 - 8, i / 256, i / 16 % 16 - 8, DeckPalette.state(state));
    }

    UUID activeId() {
        return track == null ? null : track.id;
    }

    long rejections() {
        return rejected;
    }

    void reload() {
        if (manager != null) manager.reload();
    }

    void accept(Packet message) {
        if (track != null && !track.id.equals(message.id())) return;
        // Leave headroom for camera subtraction and float matrix operations.
        Sample sample = message instanceof Bootstrap s ? s.sample()
                : message instanceof Pose p ? p.sample() : null;
        if (sample != null && (Math.abs(sample.x()) > Float.MAX_VALUE / 16
                || Math.abs(sample.y()) > Float.MAX_VALUE / 16
                || Math.abs(sample.z()) > Float.MAX_VALUE / 16)) {
            reject(message.channel(), message.id(), "Position outside render range");
            return;
        }
        if (message instanceof Bootstrap start) {
            if (start.id().equals(activeId())) return;
            var data = store(start);
            var next = new ShipRenderManager(data, new ShipLocalBlockView(start.id(), data));
            next.relight();
            var motion = new SyncTrack(start.id(), start.sample());
            close();
            this.data = data;
            revision = start.revision();
            drawnRevision = -1;
            manager = next;
            track = motion;
            poses = frames = 0;
            LitmusAirshipMod.LOGGER.info("Sync start {} {}", start.id(), start.sample());
        } else if (track != null) {
            if (message instanceof Stop) close();
            else if (message instanceof Delta delta) {
                if (delta.next() <= revision) return;
                if (delta.base() != revision) {
                    reject(Channel.DELTA, delta.id(), "Geometry gap at " + revision + ", use sync resync");
                    return;
                }
                for (var change : delta.edits()) edit(data, delta.id(), change.index(), change.state());
                manager.relight();
                mining.clear();
                revision = delta.next();
            } else if (message instanceof Pose pose && track.offer(pose)) poses++;
        }
    }

    private void close() {
        if (manager == null) return;
        if (movement != null) ShipPlayerMovement.bind(owner, null);
        movement = null;
        manager.close();
        items.clear();
        report("closed");
        data = null;
        manager = null;
        track = null;
        world = null;
        owner = null;
        mining.clear();
        miningHeld = false;
        nextPlace = 0;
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
            mining.draw(ctx,track.id,data);
            outline(ctx);
            if (frames++ % 500 == 0 || drawnRevision != revision) report("draw revision=" + revision);
            drawnRevision = revision;
        } finally {
            stack.popPose();
        }
    }
}
