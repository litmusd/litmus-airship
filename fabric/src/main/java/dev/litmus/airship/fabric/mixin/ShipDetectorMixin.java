package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.shipyard.ShipAutomation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DetectorRailBlock;
import net.minecraft.world.phys.AABB;
import java.util.List;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(DetectorRailBlock.class)
abstract class ShipDetectorMixin {
    @Redirect(method="getInteractingMinecartOfType",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> airship$carts(Level level, Class<T> type, AABB area, Predicate<? super T> test) {
        return ShipAutomation.carts(level,type,area,test);
    }
}
