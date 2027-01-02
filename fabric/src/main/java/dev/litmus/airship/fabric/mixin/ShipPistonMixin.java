package dev.litmus.airship.fabric.mixin;

import dev.litmus.airship.fabric.shipyard.ShipPiston;
import net.minecraft.core.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import net.minecraft.world.level.block.piston.PistonStructureResolver;

@Mixin(PistonBaseBlock.class)
abstract class ShipPistonMixin {
    @Redirect(method="moveBlocks",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/block/piston/PistonStructureResolver;resolve()Z"))
    private boolean airship$move(PistonStructureResolver plan, Level level, BlockPos base, Direction face, boolean extend) {
        return plan.resolve() && ShipPiston.allowed(plan,level,base,face,extend);
    }
}
