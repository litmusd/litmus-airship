package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.shipyard.ShipFlow;
import net.minecraft.core.*;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({FlowingFluid.class,LavaFluid.class})
abstract class ShipFlowMixin {
    @Inject(method="spreadTo",at=@At("HEAD"),cancellable=true)
    private void airship$flow(LevelAccessor level, BlockPos at, BlockState target, Direction dir,
                              FluidState fluid, CallbackInfo ci) {
        if (ShipFlow.outside(level,at,dir,fluid)) ci.cancel();
    }
}
