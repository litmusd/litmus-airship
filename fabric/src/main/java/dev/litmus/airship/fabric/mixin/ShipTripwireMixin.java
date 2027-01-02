package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.shipyard.ShipAutomation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import java.util.List;

@Mixin(TripWireBlock.class)
abstract class ShipTripwireMixin {
    @Redirect(method="checkPressed",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<Entity> airship$entities(Level level, Entity excluded, AABB area) {
        return ShipAutomation.all(level,excluded,area);
    }
}
