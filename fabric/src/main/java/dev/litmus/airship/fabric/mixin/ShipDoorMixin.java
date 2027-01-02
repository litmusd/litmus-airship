package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.shipyard.ShipAutomation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DoorBlock.class)
abstract class ShipDoorMixin {
    @Inject(method="neighborChanged", at=@At("HEAD"), cancellable=true)
    private void airship$power(BlockState state, Level level, BlockPos pos, Block source,
                               BlockPos from, boolean moving, CallbackInfo ci) {
        if (ShipAutomation.blockedDoor(level,pos,state)) ci.cancel();
    }
}
