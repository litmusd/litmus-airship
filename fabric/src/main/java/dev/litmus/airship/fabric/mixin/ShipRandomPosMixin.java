package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.entity.ShipMobNavigation;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LandRandomPos.class)
abstract class ShipRandomPosMixin {
    @Inject(method="getPos(Lnet/minecraft/world/entity/PathfinderMob;II)Lnet/minecraft/world/phys/Vec3;",
            at=@At("HEAD"),cancellable=true)
    private static void airship$position(PathfinderMob mob,int range,int vertical,CallbackInfoReturnable<Vec3> ci) {
        ShipMobNavigation.randomPosition(mob,range,ci::setReturnValue);
    }
}

@Mixin(DefaultRandomPos.class)
abstract class ShipDefaultPosMixin {
    @Inject(method="getPos(Lnet/minecraft/world/entity/PathfinderMob;II)Lnet/minecraft/world/phys/Vec3;",
            at=@At("HEAD"),cancellable=true)
    private static void airship$position(PathfinderMob mob,int range,int vertical,CallbackInfoReturnable<Vec3> ci) {
        ShipMobNavigation.randomPosition(mob,range,ci::setReturnValue);
    }
}
