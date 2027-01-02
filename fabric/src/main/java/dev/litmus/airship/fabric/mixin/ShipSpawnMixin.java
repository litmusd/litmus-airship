package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.shipyard.ShipOutput;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
abstract class ShipSpawnMixin {
    @Inject(method="addFreshEntity",at=@At("HEAD"),cancellable=true)
    private void airship$capture(Entity entity, CallbackInfoReturnable<Boolean> ci) {
        ShipOutput.capture((ServerLevel)(Object)this,entity,ci);
    }
}
