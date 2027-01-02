package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.entity.ShipMobNavigation;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(Mob.class)
abstract class ShipMobMixin {
    @Inject(method="serverAiStep",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/control/MoveControl;tick()V"))
    private void airship$steer(CallbackInfo ci) {
        ShipMobNavigation.steer((Mob)(Object)this);
    }

    @Inject(method="doHurtTarget",at=@At("HEAD"),cancellable=true)
    private void airship$wall(Entity target,CallbackInfoReturnable<Boolean> ci) {
        if (ShipMobNavigation.blocked((Mob)(Object)this,target)) ci.setReturnValue(false);
    }
}
