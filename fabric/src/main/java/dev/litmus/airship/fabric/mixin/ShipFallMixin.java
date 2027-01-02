package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.shipyard.ShipFlow;
import net.minecraft.world.entity.item.FallingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FallingBlockEntity.class)
abstract class ShipFallMixin {
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void airship$fall(CallbackInfo ci) {
        if (ShipFlow.depart((FallingBlockEntity)(Object)this)) ci.cancel();
    }
}
