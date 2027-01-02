package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.entity.ShipMobNavigation;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(PathNavigation.class)
abstract class ShipPathMixin {
    @Shadow @Final protected Mob mob;
    @Shadow protected net.minecraft.world.level.pathfinder.Path path;

    @Inject(method="moveTo(DDDD)Z",at=@At("HEAD"),cancellable=true)
    private void airship$move(double x,double y,double z,double speed,CallbackInfoReturnable<Boolean> ci) {
        Boolean accepted = ShipMobNavigation.move(mob,x,y,z,speed);
        if (accepted!=null) { path = null; ci.setReturnValue(accepted); }
    }

    @Inject(method="moveTo(Lnet/minecraft/world/entity/Entity;D)Z",at=@At("HEAD"),cancellable=true)
    private void airship$follow(Entity target,double speed,CallbackInfoReturnable<Boolean> ci) {
        airship$move(target.getX(),target.getY(),target.getZ(),speed,ci);
    }

    @Inject(method="stop",at=@At("HEAD"))
    private void airship$stop(CallbackInfo ci) {
        ShipMobNavigation.stop(mob);
    }

    @Inject(method="isDone",at=@At("HEAD"),cancellable=true)
    private void airship$done(CallbackInfoReturnable<Boolean> ci) {
        if (ShipMobNavigation.active(mob)) ci.setReturnValue(false);
    }

    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void airship$tick(CallbackInfo ci) {
        if (ShipMobNavigation.active(mob)) ci.cancel();
    }
}
