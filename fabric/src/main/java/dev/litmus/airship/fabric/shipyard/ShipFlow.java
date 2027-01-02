package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.LocalPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.material.FluidState;

public final class ShipFlow {
    private ShipFlow() {}

    public static boolean outside(LevelAccessor level, BlockPos at, FluidState fluid) {
        if (!(level instanceof ServerLevel yard) || yard.dimension()!=ShipyardLevel.KEY
                || ShipAutomation.index(at)>=0) return false;
        var run = ShipAutomation.run(yard);
        if (run!=null && fluid.is(FluidTags.WATER)) {
            var q = ShipAutomation.pose(run).toWorld(new LocalPos(at.getX()-7.5,at.getY()-127.5,at.getZ()-7.5));
            yard.getServer().overworld().sendParticles(ParticleTypes.FALLING_WATER,q.x(),q.y(),q.z(),
                    24,.24,.12,.24,.02);
        }
        return true;
    }
}
