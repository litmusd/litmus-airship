package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.ShipPose;
import dev.litmus.airship.fabric.sync.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** The development ship occupies chunk (0,0), layers 128 through 131. */
public final class ShipAutomation {
    private ShipAutomation() {}

    static int index(BlockPos p) {
        int x = p.getX(), y = p.getY()-128, z = p.getZ();
        return x<0 || x>=16 || y<0 || y>=4 || z<0 || z>=16 ? -1 : (y*16+z)*16+x;
    }

    static SyncRun<ServerPlayer> run(ServerLevel level) {
        var yard = ShipyardProbe.of(level);
        return yard.ready() ? yard.sync.currentRun() : null;
    }

    static ShipPose pose(SyncRun<ServerPlayer> run) {
        var s = run.sample();
        return new ShipPose(s.x(),s.y(),s.z(),s.yaw());
    }

    // A scheduled pulse may arrive long after a player last touched the circuit.
    public static boolean blockedDoor(Level level, BlockPos pos, BlockState state) {
        if (level.dimension()!=ShipyardLevel.KEY || !(level instanceof ServerLevel yard) || index(pos)<0)
            return false;
        var run = run(yard);
        if (run==null) return false;
        var lower = state.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER ? pos : pos.below();
        boolean powered = level.hasNeighborSignal(lower) || level.hasNeighborSignal(lower.above());
        if (powered==state.getValue(DoorBlock.POWERED) || powered==state.getValue(DoorBlock.OPEN)) return false;
        var world = yard.getServer().overworld();
        var terrain = new dev.litmus.airship.fabric.entity.LoadedTerrain(world,
                net.minecraft.world.phys.shapes.CollisionContext.empty());
        for (var part : new BlockPos[]{lower,lower.above()}) {
            int i = index(part);
            if (i<0 || !level.getBlockState(part).is(state.getBlock())) return true;
            int code = DeckPalette.index(level.getBlockState(part).setValue(DoorBlock.OPEN,powered));
            if (!ShipEditor.clear(world,pose(run),i,code)
                    || Hull.check(Hull.parts(i,code),run.sample(),run.sample(),terrain::shapes)!=null) return true;
        }
        return false;
    }
}
