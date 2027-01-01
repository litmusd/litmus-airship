package dev.litmus.airship.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.litmus.airship.fabric.entity.ShipPlayerMovement;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class ShipSneakMixin {
    @WrapOperation(method="maybeBackOffFromEdge", at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;noCollision(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Z"),
            require=3)
    private boolean airship$empty(Level level, Entity player, AABB box, Operation<Boolean> vanilla) {
        return vanilla.call(level,player,box) && !ShipPlayerMovement.sneakSupport(player,box);
    }
}
