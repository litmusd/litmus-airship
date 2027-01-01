package dev.litmus.airship.fabric.shipyard;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

record DockFixture(List<BlockPos> floor, List<BlockPos> wall, List<BlockPos> site) {
    static DockFixture plan(double x, double y, double z) {
        if (y != Math.floor(y)) throw new IllegalStateException("Stand on a full block for a level dock");
        // Choose the nearest grid edge outside the deck. Prefer east on a tie.
        int side = Math.ceil(x)-x <= x-Math.floor(x) ? 1 : -1;
        int first = side == 1 ? (int)Math.ceil(x)+8 : (int)Math.floor(x)-9;
        List<BlockPos> floor = new ArrayList<>(), wall = new ArrayList<>(), site = new ArrayList<>();
        for (int i=0; i<5; i++) for (int j=-3; j<=3; j++) {
            var p = new BlockPos(first+i*side,(int)y,(int)Math.floor(z)+j);
            floor.add(p);
            site.add(p);
            site.add(p.above());
            site.add(p.above(2));
            if (i == 0 && j >= 2) {
                wall.add(p.above());
                wall.add(p.above(2));
            }
        }
        return new DockFixture(List.copyOf(floor),List.copyOf(wall),List.copyOf(site));
    }

    void check(Predicate<BlockPos> available) {
        for (var p : site) if (!available.test(p))
            throw new IllegalStateException("Dock needs loaded clear space at " + p.toShortString());
    }

    String install(ServerLevel world) {
        check(p -> {
            if (!world.isInWorldBounds(p) || !world.getWorldBorder().isWithinBounds(p)) return false;
            var chunk = world.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4);
            return chunk != null && chunk.getBlockState(p).isAir();
        });
        var bounds = new AABB(site.get(0)).minmax(new AABB(site.get(site.size()-1)));
        if (!world.getEntities((Entity)null,bounds).isEmpty())
            throw new IllegalStateException("Move entities away from the dock site");
        for (var p : floor) place(world,p,Blocks.SMOOTH_STONE);
        for (var p : wall) place(world,p,Blocks.GOLD_BLOCK);
        return "Dock installed, inner corner " + floor.get(0).toShortString();
    }

    private static void place(ServerLevel world, BlockPos p, Block block) {
        if (!world.setBlock(p,block.defaultBlockState(),Block.UPDATE_CLIENTS))
            throw new IllegalStateException("Dock write failed at " + p.toShortString());
    }
}
