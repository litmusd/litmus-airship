package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.entity.ShipPlayerMovement;
import dev.litmus.airship.fabric.entity.ShipExternalCollision;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class EntityMoveMixin implements ShipPlayerMovement.Holder {
    @Unique private ShipPlayerMovement airship$movement;

    @ModifyReturnValue(method = "collide", at = @At("RETURN"))
    private Vec3 airship$clip(Vec3 vanilla) {
        return ShipExternalCollision.constrain((Entity)(Object)this,vanilla);
    }

    public ShipPlayerMovement airship$getMovement() { return airship$movement; }
    public void airship$setMovement(ShipPlayerMovement movement) { airship$movement = movement; }

    @Inject(method = "move", at = @At("RETURN"))
    private void airship$move(MoverType type, Vec3 delta, CallbackInfo ci) {
        ShipPlayerMovement.afterMove((Entity)(Object)this, type, airship$movement);
    }
}
