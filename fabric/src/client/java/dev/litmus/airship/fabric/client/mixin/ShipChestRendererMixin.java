package dev.litmus.airship.fabric.client.mixin;

import dev.litmus.airship.fabric.client.render.ShipChest;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChestRenderer.class)
abstract class ShipChestRendererMixin {
    // Vanilla substitutes a south-facing single chest whenever there is no Level.
    @ModifyVariable(method="render", at=@At("STORE"), ordinal=0)
    private BlockState airship$model(BlockState fallback, BlockEntity chest) {
        return chest instanceof ShipChest ? chest.getBlockState() : fallback;
    }
}
