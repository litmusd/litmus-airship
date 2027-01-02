package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.entity.ShipVillagers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.ResetProfession;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ResetProfession.class)
abstract class ShipVillagerMixin {
    @Inject(method="method_47038",at=@At("HEAD"),cancellable=true)
    private static void airship$keepJob(ServerLevel level,Villager villager,long tick,CallbackInfoReturnable<Boolean> ci) {
        if (ShipVillagers.working(villager)) ci.setReturnValue(false);
    }
}
