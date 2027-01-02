package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.material.*;

/** One active fixture. Resolve only the faces separating its cells from the outside world. */
final class ShipFluidRules {
    private ShipFluidRules() {}
    record Wake(FluidState flow, long until) {
        boolean blocks(FluidState remote, long tick) {
            return tick<until && !remote.isSource() && flow.getType().isSame(remote.getType());
        }
    }

    record Face(BlockPos inside, Direction outward) {
        BlockPos outside() { return inside.relative(outward); }
    }
    static final List<Face> FACES = faces();
    private static List<Face> faces() {
        var result = new ArrayList<Face>();
        for (var p : BlockPos.betweenClosed(0,128,0,15,131,15))
            for (var dir : Direction.values())
                if (ShipAutomation.index(p.relative(dir))<0) result.add(new Face(p.immutable(),dir));
        return List.copyOf(result);
    }

    static BlockPos project(ShipPose pose, BlockPos p) {
        var q = pose.toWorld(new LocalPos(p.getX()-7.5,p.getY()-127.5,p.getZ()-7.5));
        return BlockPos.containing(q.x(),q.y(),q.z());
    }

    static FluidState cross(FluidState from, Direction dir) {
        if (from.isEmpty() || dir==Direction.UP) return Fluids.EMPTY.defaultFluidState();
        var type = from.getType();
        if (!type.isSame(Fluids.WATER) && !type.isSame(Fluids.LAVA)) return Fluids.EMPTY.defaultFluidState();
        var liquid = (FlowingFluid)type;
        if (dir==Direction.DOWN) return liquid.getFlowing(8,true);
        int amount = from.getAmount()-(type.isSame(Fluids.WATER) ? 1 : 2);
        return amount>0 ? liquid.getFlowing(amount,false) : Fluids.EMPTY.defaultFluidState();
    }

    static Block reaction(FluidState target, FluidState from, Direction dir) {
        if (target.getType().isSame(Fluids.LAVA) && from.getType().isSame(Fluids.WATER))
            return target.isSource() ? Blocks.OBSIDIAN : Blocks.COBBLESTONE;
        if (dir==Direction.DOWN && target.getType().isSame(Fluids.WATER) && from.getType().isSame(Fluids.LAVA))
            return Blocks.STONE;
        return null;
    }

    static FluidState combine(FluidState natural, FluidState supplied) {
        if (natural.isEmpty()) return supplied;
        if (natural.isSource() || !natural.getType().isSame(supplied.getType())) return natural;
        return natural.getAmount()>=supplied.getAmount() ? natural : supplied;
    }
}
