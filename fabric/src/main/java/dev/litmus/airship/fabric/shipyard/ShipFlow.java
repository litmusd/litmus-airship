package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.LocalPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import dev.litmus.airship.fabric.sync.DeckPalette;
import net.minecraft.world.level.material.FluidState;

public final class ShipFlow {
    private ShipFlow() {}

    public static boolean outside(LevelAccessor level, BlockPos at, FluidState fluid) {
        if (!(level instanceof ServerLevel yard) || yard.dimension()!=ShipyardLevel.KEY
                || ShipAutomation.index(at)>=0) return false;
        var run = ShipAutomation.run(yard);
        if (run!=null && fluid.is(FluidTags.WATER)) {
            var q = ShipAutomation.pose(run).toWorld(new LocalPos(at.getX()-7.5,at.getY()-127.5,at.getZ()-7.5));
            yard.getServer().overworld().sendParticles(ParticleTypes.FALLING_WATER,q.x(),q.y(),q.z(),
                    24,.24,.12,.24,.02);
        }
        return true;
    }

    public static boolean depart(net.minecraft.world.entity.item.FallingBlockEntity falling) {
        if (!(falling.level instanceof ServerLevel yard) || yard.dimension()!=ShipyardLevel.KEY
                || falling.getY()>=128 || falling.getY()<126) return false;
        var run = ShipAutomation.run(yard);
        if (run==null) return false;
        var pose = ShipAutomation.pose(run);
        var point = pose.toWorld(new LocalPos(falling.getX()-8,falling.getY()-128,falling.getZ()-8));
        var world = yard.getServer().overworld();
        var item = new net.minecraft.world.entity.item.ItemEntity(world,point.x(),point.y(),point.z(),
                new net.minecraft.world.item.ItemStack(falling.getBlockState().getBlock()));
        if (falling.dropItem && world.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOENTITYDROPS)
                && !world.addFreshEntity(item)) return true;
        falling.discard();
        return true;
    }

    public static boolean blocked(Level level, BlockPos pos, BlockState next) {
        if (level.dimension()!=ShipyardLevel.KEY || !(level instanceof ServerLevel yard)) return false;
        int index = ShipAutomation.index(pos);
        if (index<0) return next.getBlock() instanceof FallingBlock || next.getBlock() instanceof BaseFireBlock
                || !next.getFluidState().isEmpty() || next.is(Blocks.CACTUS) || next.is(Blocks.SUGAR_CANE)
                || ShipyardProbe.of(yard).sync.currentRun()!=null && !next.isAir();
        if (next.getBlock() instanceof GrowingPlantBlock || next.getBlock() instanceof BushBlock
                || next.getBlock() instanceof LeavesBlock || next.getBlock() instanceof RotatedPillarBlock
                || next.getBlock() instanceof HugeMushroomBlock || next.getBlock() instanceof ChorusPlantBlock
                || next.getBlock() instanceof ChorusFlowerBlock || next.is(Blocks.PUMPKIN) || next.is(Blocks.MELON)) {
            if (!DeckPalette.capturable(next)) return true;
            if (level.getBlockState(pos).isAir() && !Hull.parts(index,DeckPalette.index(next)).isEmpty())
                return obstructed(yard,index,next);
        }
        if (next.getBlock() instanceof FallingBlock || next.is(Blocks.CACTUS) || next.is(Blocks.SUGAR_CANE)
                || next.is(Blocks.DIRT) || next.is(Blocks.BAMBOO))
            return obstructed(yard,index,next);
        boolean mechanism = next.getBlock() instanceof TrapDoorBlock || next.getBlock() instanceof FenceGateBlock;
        if (mechanism && level.getBlockState(pos).is(next.getBlock()))
            return obstructed(yard,index,next);
        if (!(next.is(Blocks.STONE) || next.is(Blocks.OBSIDIAN) || next.is(Blocks.COBBLESTONE)
                || next.is(Blocks.BASALT)) || !(level.getBlockState(pos).getBlock() instanceof LiquidBlock)) return false;
        return obstructed(yard,index,next);
    }

    private static boolean obstructed(ServerLevel yard, int index, BlockState next) {
        var run = ShipAutomation.run(yard);
        if (run==null) return false;
        var world = yard.getServer().overworld();
        var terrain = new dev.litmus.airship.fabric.entity.LoadedTerrain(world,
                net.minecraft.world.phys.shapes.CollisionContext.empty());
        int code = DeckPalette.index(next);
        return !ShipEditor.clear(world,ShipAutomation.pose(run),index,code)
                || Hull.check(Hull.parts(index,code),run.sample(),run.sample(),terrain::shapes)!=null;
    }
}
