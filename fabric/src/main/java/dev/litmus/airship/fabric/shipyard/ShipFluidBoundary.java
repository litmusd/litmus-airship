package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.*;
import static dev.litmus.airship.fabric.shipyard.ShipFluidRules.*;
import dev.litmus.airship.fabric.entity.LoadedTerrain;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.shapes.CollisionContext;

/** One active fixture. Resolve only the faces separating its cells from the outside world. */
final class ShipFluidBoundary {
    private record Outlet(FluidState donor, FluidState flow) {}
    private final Map<Face,Outlet> outlets = new HashMap<>();
    final ShipFluidTracker incoming = new ShipFluidTracker();
    final ShipFluidTracker outgoing = new ShipFluidTracker();
    private final Map<BlockPos,Wake> wake = new HashMap<>();
    private long ticks;

    void clear() {
        outlets.clear();
        wake.clear();
        incoming.clear();
        outgoing.clear();
        ticks = 0;
    }

    // Remember vanilla's chosen spread path even when a stationary source stops ticking.
    void record(ServerLevel yard, BlockPos dest, Direction dir, FluidState flow) {
        var origin = dest.relative(dir.getOpposite()).immutable();
        if (ShipAutomation.index(origin)<0) return;
        var donor = yard.getFluidState(origin);
        if (!donor.getType().isSame(flow.getType())) return;
        var next = flow.isSource() ? cross(donor,dir) : flow;
        if (!next.isEmpty()) outlets.put(new Face(origin,dir),new Outlet(donor,next));
    }

    private static boolean writable(ServerLevel world, BlockPos p) {
        if (!world.isInWorldBounds(p) || !world.getWorldBorder().isWithinBounds(p)) return false;
        // Require resident neighbors for block updates. Never ask for a chunk ticket.
        for (int x=(p.getX()-2)>>4;x<=(p.getX()+2)>>4;x++)
            for (int z=(p.getZ()-2)>>4;z<=(p.getZ()+2)>>4;z++)
                if (world.getChunkSource().getChunkNow(x,z)==null) return false;
        return true;
    }

    private static void feed(ServerLevel level, BlockPos p, FluidState flow, Direction dir, ShipFluidTracker tracker) {
        if (flow.isEmpty()) return;
        var state = level.getBlockState(p);
        if (!state.isAir() && !(state.getBlock() instanceof LiquidBlock)) return;
        var target = state.getFluidState();
        var solid = reaction(target,flow,dir);
        if (solid!=null) {
            if (level.setBlockAndUpdate(p,solid.defaultBlockState())) level.levelEvent(1501,p,0);
        } else if (target.isEmpty() || target.getType().isSame(flow.getType())) {
            tracker.supply(level,p,flow);
        }
    }

    void tick(LevelChunk chunk, ShipPose pose) {
        if (ticks++%5!=0) return;
        var yard = (ServerLevel)chunk.getLevel();
        var world = yard.getServer().overworld();
        var terrain = new LoadedTerrain(world,CollisionContext.empty());
        incoming.clear();
        outgoing.clear();
        wake.values().removeIf(w -> w.until()<=ticks);
        var submerged = new ArrayDeque<BlockPos>();
        var visited = new HashSet<BlockPos>();
        for (var face : FACES) {
            var inside = face.inside();
            var donor = chunk.getFluidState(inside);
            if (ticks==1 && !donor.isEmpty())
                yard.scheduleTick(inside,donor.getType(),donor.getType().getTickDelay(yard));
            var outside = project(pose,face.outside());
            var remote = terrain.getBlockState(outside);
            var fluid = remote.getFluidState();
            var outlet = outlets.get(face);
            if (outlet!=null && outlet.donor()!=donor) {
                outlets.remove(face);
                outlet = null;
            }
            if (outlet==null && fluid.isEmpty()) continue;
            if (!writable(world,outside)) continue;
            if (outlet!=null) {
                feed(world,outside,outlet.flow(),face.outward(),outgoing);
                if (terrain.getFluidState(outside).isEmpty()) continue;
                if (fluid.isEmpty() || fluid.getAmount()<=outlet.flow().getAmount())
                    wake.put(outside,new Wake(outlet.flow(),ticks+8*donor.getType().getTickDelay(world)));
            }
            if (!(remote.getBlock() instanceof LiquidBlock)) continue;
            var recent = wake.get(outside);
            if (recent!=null && recent.blocks(fluid,ticks)) continue;
            var dir = face.outward().getOpposite();
            if (fluid.isSource() && flood(chunk,terrain,pose,inside,fluid,visited,submerged)) continue;
            feed(yard,inside,cross(fluid,dir),dir,incoming);
        }
        // A submerged breach has pressure up to the connected external waterline.
        // Walk only open cells also occupied by the same external source liquid.
        while (!submerged.isEmpty()) {
            var p = submerged.remove();
            var fluid = terrain.getFluidState(project(pose,p));
            for (var dir : Direction.values())
                flood(chunk,terrain,pose,p.relative(dir),fluid,visited,submerged);
        }
    }

    private boolean flood(LevelChunk chunk, LoadedTerrain terrain, ShipPose pose, BlockPos p, FluidState fluid,
                          Set<BlockPos> visited, Queue<BlockPos> queue) {
        if (ShipAutomation.index(p)<0 || visited.contains(p)) return false;
        var local = chunk.getBlockState(p);
        if (!local.isAir() && !(local.getBlock() instanceof LiquidBlock)) return false;
        var remote = terrain.getBlockState(project(pose,p));
        if (!(remote.getBlock() instanceof LiquidBlock) || !remote.getFluidState().isSource()
                || !remote.getFluidState().getType().isSame(fluid.getType())) return false;
        if (!local.getFluidState().isEmpty() && !local.getFluidState().getType().isSame(fluid.getType())) return false;
        visited.add(p);
        queue.add(p);
        feed((ServerLevel)chunk.getLevel(),p,cross(fluid,Direction.DOWN),Direction.DOWN,incoming);
        return true;
    }
}
