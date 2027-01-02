package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.LocalPos;
import dev.litmus.airship.fabric.sync.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.material.Fluids;

final class ShipTools {
    private ShipTools() {}

    static boolean use(ShipInteractionContext ctx, ItemStack stack) {
        if (!DeckPalette.tool(stack)) return false;
        var player = ctx.player();
        var level = ctx.chunk().getLevel();
        var pos = ctx.hit().getBlockPos();
        var state = level.getBlockState(pos);
        if (stack.getItem() instanceof MinecartItem) return ShipRails.place(ctx,stack);
        boolean ignition = stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE);
        if (stack.getItem() instanceof HoeItem || stack.getItem() instanceof AxeItem
                || stack.getItem() instanceof ShovelItem || stack.is(Items.SHEARS)
                || stack.is(Items.BONE_MEAL) && state.getBlock() instanceof BonemealableBlock
                || ignition && (CampfireBlock.canLight(state) || CandleBlock.canLight(state)
                        || CandleCakeBlock.canLight(state))) {
            var use = new net.minecraft.world.item.context.UseOnContext(level,player,
                    InteractionHand.MAIN_HAND,stack,ctx.hit()) {};
            return stack.getItem().useOn(use).consumesAction();
        }
        if (stack.is(Items.BONE_MEAL)) return false;
        if (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE)) {
            if (state.is(Blocks.TNT)) return false;
            int i = ctx.target().adjacent();
            if (i<0) throw new IllegalArgumentException("Outside ship volume");
            var target = SyncDeckFixture.position(ctx.chunk(),i);
            var local = ShipTarget.local(i);
            var p = ctx.pose().toWorld(new LocalPos(local.getX()+.5,local.getY()+.5,local.getZ()+.5));
            var fire = BaseFireBlock.getState(level,target);
            if (!player.level.mayInteract(player,net.minecraft.core.BlockPos.containing(p.x(),p.y(),p.z()))
                    || !level.isEmptyBlock(target) || !fire.canSurvive(level,target)
                    || !level.setBlockAndUpdate(target,fire)) throw new IllegalArgumentException("Cannot ignite here");
            if (!player.isCreative()) {
                if (stack.is(Items.FIRE_CHARGE)) stack.shrink(1);
                else stack.hurtAndBreak(1,player,owner -> owner.broadcastBreakEvent(InteractionHand.MAIN_HAND));
            }
            return true;
        }
        ItemStack result;
        if (stack.is(Items.BUCKET)) {
            if (!(state.getBlock() instanceof BucketPickup pickup) || (!state.getFluidState().isSource() && !state.is(Blocks.POWDER_SNOW)))
                throw new IllegalArgumentException("Aim at a ship fluid source");
            result = pickup.pickupBlock(level,pos,state);
            if (result.isEmpty()) throw new IllegalArgumentException("Cannot collect this fluid");
        } else {
            boolean powder = stack.is(Items.POWDER_SNOW_BUCKET);
            var fluid = stack.is(Items.WATER_BUCKET) ? Fluids.WATER : Fluids.LAVA;
            if (!powder && state.getBlock() instanceof LiquidBlockContainer container
                    && container.canPlaceLiquid(level,pos,state,fluid)) {
                if (!container.placeLiquid(level,pos,state,fluid.defaultFluidState()))
                    throw new IllegalArgumentException("Cannot fill this block");
            } else {
                int i = ctx.target().adjacent();
                if (i<0) throw new IllegalArgumentException("Outside ship volume");
                var q = ShipTarget.local(i);
                var p = ctx.pose().toWorld(new LocalPos(q.getX()+.5,q.getY()+.5,q.getZ()+.5));
                var at = net.minecraft.core.BlockPos.containing(p.x(),p.y(),p.z());
                pos = SyncDeckFixture.position(ctx.chunk(),i);
                var dest = level.getBlockState(pos);
                if (!player.level.mayInteract(player,at) || !(dest.isAir()
                        || dest.getBlock() instanceof LiquidBlock && !dest.getFluidState().isSource())
                        || !level.setBlockAndUpdate(pos,powder ? Blocks.POWDER_SNOW.defaultBlockState()
                                : fluid.defaultFluidState().createLegacyBlock()))
                    throw new IllegalArgumentException("Cannot pour here");
            }
            result = new ItemStack(Items.BUCKET);
        }
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemUtils.createFilledResult(stack,player,result));
        return true;
    }
}
