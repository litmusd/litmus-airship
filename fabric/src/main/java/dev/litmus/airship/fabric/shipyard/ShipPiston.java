package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.entity.LoadedTerrain;
import dev.litmus.airship.fabric.sync.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import java.util.*;

public final class ShipPiston {
    private ShipPiston() {}

    public static boolean allowed(PistonStructureResolver resolver, Level level, BlockPos base, Direction face, boolean extend) {
        if (level.dimension()!=ShipyardLevel.KEY || !(level instanceof ServerLevel yard)) return true;
        if (ShipAutomation.index(base)<0 || ShipAutomation.index(base.relative(face))<0) return false;
        for (var p : resolver.getToDestroy()) if (ShipAutomation.index(p)<0) return false;
        var dir = resolver.getPushDirection();
        var destinations = new ArrayList<BlockPos>();
        if (extend) destinations.add(base.relative(face));
        for (var p : resolver.getToPush()) {
            if (ShipAutomation.index(p)<0 || ShipAutomation.index(p.relative(dir))<0) return false;
            destinations.add(p.relative(dir));
        }
        var run = ShipAutomation.run(yard);
        if (run==null) return true;
        var pose = ShipAutomation.pose(run);
        var world = yard.getServer().overworld();
        var terrain = new LoadedTerrain(world,CollisionContext.empty());
        var push = new HashSet<Entity>();
        var sweep = new ArrayList<AABB>();
        for (var p : destinations) {
            var box = new AABB(p).move(-8,-128,-8);
            sweep.add(box);
            push.addAll(ShipAutomation.entities(level,Entity.class,new AABB(p)));
        }
        if (Hull.check(sweep,run.sample(),run.sample(),terrain::shapes)!=null) return false;
        for (var p : resolver.getToPush()) {
            if (level.getBlockState(p).is(Blocks.HONEY_BLOCK) && dir.getAxis().isHorizontal())
                push.addAll(ShipAutomation.entities(level,Entity.class,new AABB(p).move(0,.1,0)));
        }
        var step = pose.toWorld(new LocalVec(dir.getStepX(),dir.getStepY(),dir.getStepZ()));
        for (var e : push) {
            var b = e.getBoundingBox().move(step.x(),step.y(),step.z());
            if (!world.hasChunksAt(BlockPos.containing(b.minX-1,b.minY,b.minZ-1),BlockPos.containing(b.maxX+1,b.maxY,b.maxZ+1))
                    || !world.noCollision(e,b)) return false;
            for (var dest : sweep) if (ShipAutomation.intersects(dest,pose,b)) return false;
            for (int i=0;i<ShipImage.SIZE;i++) {
                var p = new BlockPos(i%16,128+i/256,i/16%16);
                if (resolver.getToPush().contains(p) || resolver.getToDestroy().contains(p)
                        || !extend && p.equals(base.relative(face))) continue;
                var state = level.getBlockState(p);
                if (state.isAir() || state.is(Blocks.MOVING_PISTON)) continue;
                for (var part : Hull.parts(i,DeckPalette.index(state)))
                    if (ShipAutomation.intersects(part,pose,b)) return false;
            }
        }
        ShipyardProbe.of(yard).sync.pistonSweep.addAll(sweep);
        for (var e : push) e.teleportTo(e.getX()+step.x(),e.getY()+step.y(),e.getZ()+step.z());
        return true;
    }
}
