package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.shipyard.ShipMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ChestMenu.class, CraftingMenu.class, AbstractFurnaceMenu.class,
        BeaconMenu.class, LecternMenu.class, ShulkerBoxMenu.class, LoomMenu.class, GrindstoneMenu.class, CartographyTableMenu.class, StonecutterMenu.class, EnchantmentMenu.class,
        BrewingStandMenu.class, DispenserMenu.class, HopperMenu.class, ItemCombinerMenu.class})
abstract class ShipMenuMixin implements ShipMenu.Holder {
    @Unique private ShipMenu airship$menu;

    public void airship$bind(ShipMenu menu) { airship$menu = menu; }

    @Inject(method="stillValid", at=@At("HEAD"), cancellable=true)
    private void airship$check(Player player, CallbackInfoReturnable<Boolean> ci) {
        if (airship$menu!=null) ci.setReturnValue(airship$menu.valid(player));
    }
}
