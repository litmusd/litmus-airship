package dev.litmus.airship.fabric.entity;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Also restrict neighbor lookups made by vanilla shape providers to resident chunks. */
public final class LoadedTerrain implements BlockGetter, WorldBoundary.Cells {
    private final Level world;
    private final CollisionContext context;
    private boolean missing;
    private LevelChunk last;

    public LoadedTerrain(Level world, CollisionContext context) {
        this.world = world;
        this.context = context;
    }

    private LevelChunk loaded(BlockPos p) {
        int x = p.getX() >> 4, z = p.getZ() >> 4;
        if (last == null || last.getPos().x != x || last.getPos().z != z)
            last = world.getChunkSource().getChunkNow(x,z);
        if (last == null) missing = true;
        return last;
    }

    public boolean complete() { return !missing; }

    public BlockState getBlockState(BlockPos p) {
        var chunk = loaded(p);
        return chunk == null ? Blocks.BARRIER.defaultBlockState() : chunk.getBlockState(p);
    }

    public BlockEntity getBlockEntity(BlockPos p) {
        var chunk = loaded(p);
        return chunk == null ? null : chunk.getBlockEntity(p, LevelChunk.EntityCreationType.CHECK);
    }

    public FluidState getFluidState(BlockPos p) { return getBlockState(p).getFluidState(); }
    public int getHeight() { return world.getHeight(); }
    public int getMinBuildHeight() { return world.getMinBuildHeight(); }

    public List<AABB> shapes(int x, int y, int z) {
        var pos = new BlockPos(x,y,z);
        var state = getBlockState(pos);
        if (missing) return null;
        if (state.isAir()) return List.of();
        var result = state.getCollisionShape(this,pos,context).toAabbs();
        return missing ? null : result;
    }
}
