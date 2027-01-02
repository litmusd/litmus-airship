package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.shipyard.ShipOutput;
import net.minecraft.core.*;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin({DispenserBlock.class,DropperBlock.class})
abstract class ShipDispenseMixin {
    @Redirect(method="dispenseFrom",at=@At(value="INVOKE",
            target="Lnet/minecraft/core/dispenser/DispenseItemBehavior;dispense(Lnet/minecraft/core/BlockSource;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack airship$output(DispenseItemBehavior behavior, BlockSource source, ItemStack stack) {
        return ShipOutput.dispense(behavior,source,stack);
    }
}
