package dev.litmus.airship.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.litmus.airship.fabric.shipyard.ShipFluidTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FlowingFluid.class)
abstract class ShipFluidTickMixin {
    @ModifyExpressionValue(method="tick",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/material/FlowingFluid;getNewLiquid(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/material/FluidState;"))
    private FluidState airship$supply(FluidState natural, Level level, BlockPos pos, FluidState current) {
        return ShipFluidTracker.maintain(natural,level,pos,current);
    }
}
