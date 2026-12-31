package dev.litmus.airship.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.litmus.airship.fabric.entity.ShipPlayerMovement;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class DeckSupportMixin {
    @ModifyReturnValue(method = "noBlocksAround", at = @At("RETURN"))
    private boolean airship$checkSupport(boolean vanilla, Entity entity) {
        return ShipPlayerMovement.floating(entity, vanilla);
    }
}
