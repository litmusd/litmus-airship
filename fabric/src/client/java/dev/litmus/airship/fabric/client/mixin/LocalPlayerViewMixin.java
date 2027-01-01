package dev.litmus.airship.fabric.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.litmus.airship.fabric.entity.ShipPlayerMovement;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerViewMixin {
    @ModifyReturnValue(method = "getViewYRot", at = @At("RETURN"))
    private float airship$viewYaw(float vanilla, float partialTick) {
        return ShipPlayerMovement.viewYaw((LocalPlayer)(Object)this, vanilla, partialTick);
    }
}
