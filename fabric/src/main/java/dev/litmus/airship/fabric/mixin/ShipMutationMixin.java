package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.shipyard.ShipFlow;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
abstract class ShipMutationMixin {
    @Inject(method="setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at=@At("HEAD"),cancellable=true)
    private void airship$mutation(BlockPos pos, BlockState next, int flags, int depth, CallbackInfoReturnable<Boolean> ci) {
        if (ShipFlow.blocked((Level)(Object)this,pos,next)) ci.setReturnValue(false);
    }
}
