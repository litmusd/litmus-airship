package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.shipyard.ShipOutput;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(DispenserBlock.class)
abstract class ShipDispenserTickMixin {
    @Inject(method="tick(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V",
            at=@At("HEAD"),cancellable=true)
    private void airship$edge(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (ShipOutput.outward(state,level,pos)) ci.cancel();
    }
}
