package dev.litmus.airship.fabric.client.mixin;

import dev.litmus.airship.fabric.client.render.ShipSyncSession;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(Minecraft.class)
abstract class ShipInputMixin implements ShipSyncSession.InputOwner {
    @Unique private ShipSyncSession airship$session;

    public void airship$bindInput(ShipSyncSession session) {
        airship$session = session;
    }

    @Inject(method="startAttack", at=@At("HEAD"), cancellable=true)
    private void airship$attack(CallbackInfoReturnable<Boolean> ci) {
        if (airship$session!=null && airship$session.input(false)) ci.setReturnValue(true);
    }

    @Inject(method="continueAttack", at=@At("HEAD"), cancellable=true)
    private void airship$mine(boolean held, CallbackInfo ci) {
        if (held && airship$session!=null && airship$session.input(false)) ci.cancel();
    }

    @Inject(method="startUseItem", at=@At("HEAD"), cancellable=true)
    private void airship$place(CallbackInfo ci) {
        if (airship$session!=null && airship$session.input(true)) ci.cancel();
    }
}
