package dev.litmus.airship.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.litmus.airship.fabric.entity.ShipPlayerMovement;
import dev.litmus.airship.fabric.entity.ShipExternalCollision;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class DeckSupportMixin {
    @Inject(method="handleMovePlayer", cancellable=true, at=@At(value="INVOKE",
            target="Lnet/minecraft/server/level/ServerPlayer;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
    private void airship$guard(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        if (ShipExternalCollision.reject(((ServerGamePacketListenerImpl)(Object)this).player,packet)) ci.cancel();
    }

    @ModifyReturnValue(method = "noBlocksAround", at = @At("RETURN"))
    private boolean airship$checkSupport(boolean vanilla, Entity entity) {
        return ShipPlayerMovement.floating(entity, vanilla);
    }
}
