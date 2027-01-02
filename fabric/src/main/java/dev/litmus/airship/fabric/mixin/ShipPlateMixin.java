package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.shipyard.ShipAutomation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import java.util.List;

@Mixin({PressurePlateBlock.class,WeightedPressurePlateBlock.class})
abstract class ShipPlateMixin {
    @Redirect(method="getSignalStrength", at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private <T extends Entity> List<T> airship$typed(Level level, Class<T> type, AABB box) {
        return ShipAutomation.entities(level,type,box);
    }

    @Redirect(method="getSignalStrength", require=0, at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<Entity> airship$all(Level level, Entity excluded, AABB box) {
        return ShipAutomation.all(level,excluded,box);
    }
}
