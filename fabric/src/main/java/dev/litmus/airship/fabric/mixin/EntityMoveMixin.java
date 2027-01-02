package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.entity.ShipPlayerMovement;
import dev.litmus.airship.fabric.entity.ShipExternalCollision;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class EntityMoveMixin implements ShipPlayerMovement.Holder {
    @Unique private ShipPlayerMovement airship$movement;
    @Shadow protected Object2DoubleMap<TagKey<Fluid>> fluidHeight;

    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(
            method={"updateFluidHeightAndDoFluidPushing","updateFluidOnEyes"},at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;"))
    private net.minecraft.world.level.material.FluidState airship$exterior(net.minecraft.world.level.material.FluidState state) {
        return ShipPlayerMovement.exterior((Entity)(Object)this,state);
    }

    @ModifyReturnValue(method="updateFluidHeightAndDoFluidPushing",at=@At("RETURN"))
    private boolean airship$fluid(boolean vanilla, TagKey<Fluid> tag, double speed) {
        return ShipPlayerMovement.fluid((Entity)(Object)this,vanilla,tag,fluidHeight);
    }

    @ModifyReturnValue(method="isEyeInFluid",at=@At("RETURN"))
    private boolean airship$eye(boolean vanilla, TagKey<Fluid> tag) {
        return ShipPlayerMovement.fluid((Entity)(Object)this,vanilla,tag,null);
    }

    @ModifyReturnValue(method = "collide", at = @At("RETURN"))
    private Vec3 airship$clip(Vec3 vanilla) {
        return ShipExternalCollision.constrain((Entity)(Object)this,vanilla);
    }

    public ShipPlayerMovement airship$getMovement() { return airship$movement; }
    public void airship$setMovement(ShipPlayerMovement movement) { airship$movement = movement; }

    @Inject(method = "move", at = @At("RETURN"))
    private void airship$move(MoverType type, Vec3 delta, CallbackInfo ci) {
        ShipPlayerMovement.afterMove((Entity)(Object)this, type, airship$movement);
    }
}
