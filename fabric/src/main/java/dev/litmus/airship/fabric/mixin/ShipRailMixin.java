package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.shipyard.ShipRails;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractMinecart.class)
abstract class ShipRailMixin {
    @Inject(method="comeOffTrack",at=@At("HEAD"),cancellable=true)
    private void airship$rail(CallbackInfo ci) {
        if (ShipRails.step((AbstractMinecart)(Object)this)) ci.cancel();
    }
}
