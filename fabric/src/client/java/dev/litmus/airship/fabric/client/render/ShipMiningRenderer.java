package dev.litmus.airship.fabric.client.render;

import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import dev.litmus.airship.fabric.client.storage.ShipyardClientChunkStore;
import dev.litmus.airship.fabric.sync.*;
import java.util.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.world.level.block.state.BlockState;

final class ShipMiningRenderer {
    private record Crack(int index, int stage, long expires) {}
    private final Map<Integer,Crack> miners = new HashMap<>();
    private long tick;

    void accept(MiningUpdate update) {
        if (update.stage()<0) remove(update.miner());
        else miners.put(update.miner(),new Crack(update.index(),update.stage(),tick+5));
    }

    void clear() { miners.clear(); }
    void remove(int miner) { miners.remove(miner); }
    void tick() {
        tick++;
        miners.values().removeIf(c -> c.expires<=tick);
    }

    Map<Integer,Integer> stages() {
        var stages = new HashMap<Integer,Integer>();
        for (var c : miners.values()) stages.merge(c.index,c.stage,Math::max);
        return stages;
    }

    void draw(WorldRenderContext ctx, UUID id, ShipyardClientChunkStore<BlockState> data) {
        if (miners.isEmpty() || ctx.consumers()==null) return;
        var view = new ShipLocalBlockView(id,data);
        var stack = ctx.matrixStack();
        stages().forEach((index,stage) -> {
            var p = ShipTarget.local(index);
            var state = view.getBlockState(p);
            if (state.isAir()) return;
            stack.pushPose();
            try {
                stack.translate(p.getX(),p.getY(),p.getZ());
                var layer = ctx.consumers().getBuffer(ModelBakery.DESTROY_TYPES.get(stage));
                var decal = new SheetedDecalTextureGenerator(layer,stack.last().pose(),stack.last().normal(),1);
                Minecraft.getInstance().getBlockRenderer().renderBreakingTexture(state,p,view,stack,decal);
            } finally {
                stack.popPose();
            }
        });
    }
}
