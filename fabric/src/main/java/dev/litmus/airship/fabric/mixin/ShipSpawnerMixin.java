package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.shipyard.*;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(BaseSpawner.class)
abstract class ShipSpawnerMixin {
    @Redirect(method="serverTick",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;noCollision(Lnet/minecraft/world/phys/AABB;)Z"))
    private boolean airship$fits(ServerLevel level,AABB box) {
        return ShipSpawner.fits(level,box);
    }

    @Redirect(method="isNearPlayer",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;hasNearbyAlivePlayer(DDDD)Z"))
    private boolean airship$near(Level level,double x,double y,double z,double range) {
        return ShipSpawner.near(level,x,y,z,range);
    }

    @Redirect(method="serverTick",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private <T extends Entity> List<T> airship$count(ServerLevel yard,Class<T> type,AABB area) {
        return ShipAutomation.effect(yard,type,area);
    }

    @Redirect(method="serverTick",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;tryAddFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean airship$spawn(ServerLevel yard,Entity entity) {
        return ShipSpawner.add(yard,entity);
    }
}
