package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.shipyard.ShipBlast;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Explosion.class)
abstract class ShipBlastMixin {
    @Shadow @Final private Entity source;
    @Shadow @Final private double x, y, z;
    @Shadow @Final private float radius;
    @Shadow @Final private Explosion.BlockInteraction blockInteraction;

    @Inject(method="explode",at=@At("HEAD"))
    private void airship$blast(CallbackInfo ci) {
        ShipBlast.mirror(source,x,y,z,radius,blockInteraction);
    }
}
