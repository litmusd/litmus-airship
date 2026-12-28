package dev.litmus.airship.fabric.shipyard;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.chunk.LevelChunk;

final class ShipyardFixture {
    private static final BlockPos CHEST = new BlockPos(3, 129, 3);
    private static final BlockPos FURNACE = new BlockPos(5, 129, 3);
    private static final BlockPos LEVER = new BlockPos(8, 129, 3);
    private static final BlockPos REPEATER = LEVER.east();
    private static final BlockPos WATER = new BlockPos(8, 128, 9);
    private static final BlockPos SAMPLE = WATER.east().above();

    private ShipyardFixture() {}

    static void create(ServerLevel level, LevelChunk chunk) {
        for (var section : chunk.getSections()) {
            if (!section.hasOnlyAir())
                throw new IllegalStateException("Refusing to overwrite nonempty chunk");
        }
        for (BlockPos p : BlockPos.betweenClosed(2, 128, 2, 13, 128, 13)) {
            level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(CHEST, Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(FURNACE, Blocks.FURNACE.defaultBlockState());
        var chest = (ChestBlockEntity) level.getBlockEntity(CHEST);
        var furnace = (FurnaceBlockEntity) level.getBlockEntity(FURNACE);
        chest.setItem(0, new ItemStack(Items.AMETHYST_SHARD, 7));
        furnace.setItem(0, new ItemStack(Items.IRON_ORE, 64));
        furnace.setItem(1, new ItemStack(Items.COAL, 8));
        chest.setChanged();
        furnace.setChanged();
        level.setBlockAndUpdate(
                LEVER,
                Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
        level.setBlockAndUpdate(
                REPEATER,
                Blocks.REPEATER
                        .defaultBlockState()
                        .setValue(RepeaterBlock.FACING, Direction.WEST)
                        .setValue(RepeaterBlock.DELAY, 4));
        level.setBlockAndUpdate(WATER.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(WATER, Blocks.WATER.defaultBlockState());
        for (BlockPos p : BlockPos.betweenClosed(4, 128, 5, 12, 128, 13)) {
            if (p.equals(WATER)) continue;
            level.setBlockAndUpdate(p.above(3), Blocks.GLOWSTONE.defaultBlockState());
            level.setBlockAndUpdate(
                    p, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
        }
        // Light propagation is asynchronous. All supports are in place, so avoid neighbor
        // shape checks between seedlings before the light engine has processed the roof.
        for (BlockPos p : BlockPos.betweenClosed(4, 128, 5, 12, 128, 13)) {
            if (!p.equals(WATER))
                level.setBlock(
                        p.above(),
                        Blocks.WHEAT.defaultBlockState(),
                        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    static boolean output(LevelChunk chunk) {
        return chunk.getBlockState(REPEATER).getOptionalValue(RepeaterBlock.POWERED).orElse(false);
    }

    static void trigger(ServerLevel level, LevelChunk chunk) {
        var input = chunk.getBlockState(LEVER);
        if (!input.is(Blocks.LEVER) || !chunk.getBlockState(REPEATER).is(Blocks.REPEATER))
            throw new IllegalStateException("Missing fixture circuit");
        if (output(chunk) != input.getValue(LeverBlock.POWERED))
            throw new IllegalStateException("Circuit still switching");
        ((LeverBlock) Blocks.LEVER).pull(input, level, LEVER);
    }

    static String snapshot(ServerLevel level, LevelChunk chunk) {
        if (!(chunk.getBlockEntities().get(CHEST) instanceof ChestBlockEntity chest)
                || !(chunk.getBlockEntities().get(FURNACE) instanceof FurnaceBlockEntity furnace))
            return "no fixture";
        int ages = 0, crops = 0;
        for (BlockPos p : BlockPos.betweenClosed(4, 129, 5, 12, 129, 13)) {
            var state = chunk.getBlockState(p);
            if (state.is(Blocks.WHEAT)) {
                ages += state.getValue(CropBlock.AGE);
                crops++;
            }
        }
        return "marker="
                + chest.getItem(0)
                + " input="
                + furnace.getItem(0)
                + " fuel="
                + furnace.getItem(1)
                + " cook="
                + furnace.saveWithoutMetadata().getShort("CookTime")
                + " output="
                + (furnace.getItem(2).isEmpty() ? "empty" : furnace.getItem(2))
                + " crops="
                + crops
                + " ageSum="
                + ages
                + " light="
                + level.getMaxLocalRawBrightness(SAMPLE)
                + " moisture="
                + chunk.getBlockState(SAMPLE.below())
                        .getOptionalValue(FarmBlock.MOISTURE)
                        .orElse(-1)
                + " lever="
                + chunk.getBlockState(LEVER).getOptionalValue(LeverBlock.POWERED)
                + " repeater="
                + chunk.getBlockState(REPEATER).getOptionalValue(RepeaterBlock.POWERED);
    }
}
