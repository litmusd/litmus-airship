package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.shipyard.ShipAutomation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import java.util.List;

@Mixin(ConduitBlockEntity.class)
abstract class ShipEffectMixin {
    @Redirect(method="applyEffects",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private static <T extends Entity> List<T> airship$effect(Level level, Class<T> type, AABB area) {
        return ShipAutomation.effect(level,type,area);
    }

    @Redirect(method="applyEffects",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/player/Player;blockPosition()Lnet/minecraft/core/BlockPos;"))
    private static net.minecraft.core.BlockPos airship$position(net.minecraft.world.entity.player.Player player,
            @com.llamalad7.mixinextras.sugar.Local(argsOnly=true) Level level) {
        return ShipAutomation.effectPosition(player,level);
    }
}
