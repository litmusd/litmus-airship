package dev.litmus.airship.fabric.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;

import dev.litmus.airship.fabric.client.storage.ShipyardClientChunkStore;
import dev.litmus.airship.fabric.client.storage.ShipyardClientChunkStore.Section;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

final class ShipRenderManager implements AutoCloseable {
    private record Key(Section section, RenderType layer) {}

    private final SectionMeshes<Key, VertexBuffer> meshes =
            new SectionMeshes<>(VertexBuffer::close);
    private final ShipyardClientChunkStore<BlockState> data;
    private final ShipLocalBlockView view;
    private final Map<Section,Map<BlockPos,ShipChest>> chests = new HashMap<>();
    private final Map<Section,List<net.minecraft.world.level.block.entity.BlockEntity>> models = new HashMap<>();
    private final Map<BlockPos,List<String>> signs = new HashMap<>();

    private record Preview(net.minecraft.world.entity.Mob mob,boolean active) {}
    private final Map<BlockPos,Preview> previews = new HashMap<>();

    void preview(BlockPos pos,dev.litmus.airship.fabric.sync.SpawnerView update) {
        previews.remove(pos);
        var level = Minecraft.getInstance().level;
        if (level==null || update.type().isEmpty()) return;
        net.minecraft.world.entity.EntityType.byString(update.type()).ifPresent(type -> {
            if (type.create(level) instanceof net.minecraft.world.entity.Mob mob)
                previews.put(pos,new Preview(mob,update.active()));
        });
    }

    void text(BlockPos pos,List<String> lines) { signs.put(pos,lines); }
    private final Set<BlockPos> open = new HashSet<>();

    void lid(BlockPos pos, boolean raised) {
        if (raised) open.add(pos);
        else open.remove(pos);
    }

    void tickLids() {
        for (var section : chests.values()) for (var chest : section.values()) {
            var pos = chest.getBlockPos();
            chest.triggerEvent(1,chest.raised(open) ? 1 : 0);
            ChestBlockEntity.lidAnimateTick(null,pos,chest.getBlockState(),chest);
        }
    }

    private long frames, builds, uploads, draws;

    ShipRenderManager(ShipyardClientChunkStore<BlockState> data, ShipLocalBlockView view) {
        this.data = data;
        this.view = view;
    }

    void relight() { view.relight(); }

    String status() {
        return "frames="
                + frames
                + " builds="
                + builds
                + " uploads="
                + uploads
                + " draws="
                + draws
                + " sorts=0 live="
                + meshes.size();
    }

    private void rebuild(Section s) {
        var previous = chests.remove(s);
        models.remove(s);
        var blocks = data.snapshot(s);
        if (blocks.isPresent()) builds++;
        var layers = new LinkedHashMap<RenderType, BufferBuilder>();
        var random = RandomSource.create();
        var pose = new PoseStack();
        if (blocks.isPresent())
            for (int i : blocks.get().keySet()) {
                int x = i & 15, y = i >> 8, z = (i >> 4) & 15;
                var pos = new BlockPos(16 * s.x() + x, 16 * s.y() + y, 16 * s.z() + z);
                var state = view.getBlockState(pos);
                var fluid = state.getFluidState();
                if (!fluid.isEmpty()) {
                    var liquid = layers.computeIfAbsent(ItemBlockRenderTypes.getRenderLayer(fluid),layer -> {
                        var b = new BufferBuilder(4096);
                        b.begin(layer.mode(),layer.format());
                        return b;
                    });
                    Minecraft.getInstance().getBlockRenderer().renderLiquid(pos,view,liquid,state,fluid);
                }
                if (state.getBlock() instanceof net.minecraft.world.level.block.ChestBlock) {
                    var chest = previous==null ? null : previous.get(pos);
                    if (chest==null || chest.getBlockState()!=state) chest = new ShipChest(pos,state);
                    chests.computeIfAbsent(s, ignored -> new HashMap<>()).put(pos,chest);
                    continue;
                }
                if (state.getRenderShape()==net.minecraft.world.level.block.RenderShape.ENTITYBLOCK_ANIMATED
                        && state.getBlock() instanceof net.minecraft.world.level.block.EntityBlock provider) {
                    var model = provider.newBlockEntity(pos,state);
                    if (model!=null) models.computeIfAbsent(s,key -> new ArrayList<>()).add(model);
                    continue;
                }
                var buffer =
                        layers.computeIfAbsent(
                                ItemBlockRenderTypes.getChunkRenderType(state),
                                layer -> {
                                    var b = new BufferBuilder(4096);
                                    b.begin(layer.mode(), layer.format());
                                    return b;
                                });
                pose.pushPose();
                pose.translate(x, y, z);
                Minecraft.getInstance()
                        .getBlockRenderer()
                        .renderBatched(state, pos, view, pose, buffer, true, random);
                pose.popPose();
            }
        for (var layer : RenderType.chunkBufferLayers()) {
            var key = new Key(s, layer);
            var builder = layers.get(layer);
            var vertices = builder == null ? null : builder.endOrDiscardIfEmpty();
            if (vertices == null) {
                meshes.remove(key);
                continue;
            }
            var gpu = new VertexBuffer();
            try {
                gpu.bind();
                gpu.upload(vertices);
                uploads++;
            } catch (RuntimeException | Error failure) {
                gpu.close();
                throw failure;
            } finally {
                VertexBuffer.unbind();
            }
            meshes.put(key, gpu);
        }
    }

    void draw(WorldRenderContext ctx) {
        RenderSystem.assertOnRenderThread();
        frames++;
        var dirty = data.drainDirty();
        if (!dirty.isEmpty()) dev.litmus.airship.fabric.LitmusAirshipMod.LOGGER.debug("Rebuilding {}", dirty);
        for (var s : dirty) rebuild(s);
        for (var layer : RenderType.chunkBufferLayers()) {
            layer.setupRenderState();
            try {
                var shader = RenderSystem.getShader();
                if (shader == null) continue;
                meshes.forEach(
                        (key, gpu) -> {
                            if (key.layer != layer) return;
                            var s = key.section;
                            var stack = ctx.matrixStack();
                            stack.pushPose();
                            try {
                                stack.translate(s.x() * 16, s.y() * 16, s.z() * 16);
                                gpu.bind();
                                gpu.drawWithShader(
                                        stack.last().pose(), ctx.projectionMatrix(), shader);
                                draws++;
                            } finally {
                                stack.popPose();
                            }
                        });
            } finally {
                VertexBuffer.unbind();
                layer.clearRenderState();
            }
        }
        drawChests(ctx);
    }

    private void drawChests(WorldRenderContext ctx) {
        if (ctx.consumers()==null) return;
        var dispatcher = Minecraft.getInstance().getBlockEntityRenderDispatcher();
        var stack = ctx.matrixStack();
        previews.forEach((pos,preview) -> {
            if (!view.getBlockState(pos).is(Blocks.SPAWNER)) return;
            var mob = preview.mob();
            float scale = .53125f/Math.max(1,Math.max(mob.getBbWidth(),mob.getBbHeight()));
            stack.pushPose();
            try {
                stack.translate(pos.getX()+.5,pos.getY()+.4,pos.getZ()+.5);
                float angle = preview.active() ? (mob.level.getGameTime()%120+ctx.tickDelta())*3 : 0;
                stack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(angle));
                stack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-30));
                stack.translate(0,-.2,0);
                stack.scale(scale,scale,scale);
                Minecraft.getInstance().getEntityRenderDispatcher().render(mob,0,0,0,0,ctx.tickDelta(),
                        stack,ctx.consumers(),LevelRenderer.getLightColor(view,pos));
            } finally { stack.popPose(); }
        });
        for (var section : models.values()) for (var model : section) {
            var pos = model.getBlockPos();
            if (model instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign) {
                var lines = signs.get(pos);
                if (lines!=null) for (int i=0;i<4;i++)
                    if (!sign.getMessage(i,false).getString().equals(lines.get(i)))
                        sign.setMessage(i,net.minecraft.network.chat.Component.literal(lines.get(i)));
            }
            var renderer = dispatcher.getRenderer(model);
            if (renderer==null) continue;
            stack.pushPose();
            try {
                stack.translate(pos.getX(),pos.getY(),pos.getZ());
                renderer.render(model,ctx.tickDelta(),stack,ctx.consumers(),LevelRenderer.getLightColor(view,pos),
                        OverlayTexture.NO_OVERLAY);
            } finally {
                stack.popPose();
            }
        }
        for (var section : chests.values()) for (var chest : section.values()) {
            var pos = chest.getBlockPos();
            stack.pushPose();
            try {
                stack.translate(pos.getX(),pos.getY(),pos.getZ());
                var renderer = dispatcher.getRenderer(chest);
                if (renderer!=null) renderer.render(chest,ctx.tickDelta(),stack,ctx.consumers(),LevelRenderer.getLightColor(view,pos),
                        OverlayTexture.NO_OVERLAY);
            } finally {
                stack.popPose();
            }
        }
    }

    void reload() {
        RenderSystem.assertOnRenderThread();
        chests.clear();
        models.clear();
        meshes.clear();
        data.invalidateAll();
    }

    @Override
    public void close() {
        previews.clear();
        RenderSystem.assertOnRenderThread();
        chests.clear();
        models.clear();
        meshes.clear();
    }
}
