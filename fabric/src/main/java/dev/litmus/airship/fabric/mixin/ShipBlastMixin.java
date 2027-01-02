package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.shipyard.ShipBlast;
import net.minecraft.world.entity.item.PrimedTnt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PrimedTnt.class)
abstract class ShipBlastMixin {
    @Inject(method="explode",at=@At("HEAD"))
    private void airship$blast(CallbackInfo ci) {
        ShipBlast.mirror((PrimedTnt)(Object)this);
    }
}
