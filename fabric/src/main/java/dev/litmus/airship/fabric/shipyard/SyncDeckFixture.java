package dev.litmus.airship.fabric.shipyard;

import static dev.litmus.airship.fabric.sync.DeckSnapshot.*;
import java.util.function.IntFunction;
import net.minecraft.world.level.block.state.BlockState;

import dev.litmus.airship.fabric.sync.DeckPalette;
import dev.litmus.airship.fabric.sync.ShipImage;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;

final class SyncDeckFixture {
    private SyncDeckFixture() {}

    static int color(int x, int z) {
        if (x == -8 && z == -8) return RED;
        if (x == 0 && z >= -5 && z <= 6) return YELLOW;
        if (z >= 3 && Math.abs(x) == 6 - z) return YELLOW;
        return STONE;
    }

    static BlockPos position(LevelChunk chunk, int i) {
        return chunk.getPos().getBlockAt(i % 16, 128 + i / 256, i / 16 % 16);
    }

    static void create(ServerLevel level, LevelChunk chunk) {
        for (var section : chunk.getSections())
            if (!section.hasOnlyAir()) throw new IllegalStateException("Refusing to overwrite nonempty chunk");
        for (int i = 0; i < 256; i++) {
            var state = DeckPalette.state(color(i % 16 - 8, i / 16 - 8));
            if (!level.setBlock(position(chunk, i), state, Block.UPDATE_CLIENTS))
                throw new IllegalStateException("Deck write failed at cell " + i);
        }
    }

    record Capture(ShipImage image, String moving) {}

    static Capture scan(LevelChunk chunk) {
        return scan(i -> chunk.getBlockState(position(chunk, i)));
    }

    static Capture scan(IntFunction<BlockState> read) {
        int[] cells = new int[ShipImage.SIZE];
        String moving = null;
        var transientState = Blocks.MOVING_PISTON.defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.EAST);
        for (int i = 0; i < cells.length; i++) {
            var state = read.apply(i);
            if (state == transientState) {
                moving = "Moving local (" + (i % 16 - 8) + "," + i / 256
                        + "," + (i / 16 % 16 - 8) + ") " + state;
                continue;
            }
            if (!DeckPalette.capturable(state)) {
                throw new IllegalStateException("Unsupported local (" + (i % 16 - 8) + "," + i / 256
                        + "," + (i / 16 % 16 - 8) + ") " + state);
            }
            if (state.is(Blocks.CHEST)) {
                try {
                    int mate = ShipBuildPlan.partner(i,state);
                    if (mate>=0 && ShipBuildPlan.partner(mate,read.apply(mate))!=i)
                        throw new IllegalStateException("Unpaired chest at cell "+i);
                } catch (IllegalArgumentException outside) {
                    throw new IllegalStateException("Invalid chest at cell "+i,outside);
                }
            }
            cells[i] = DeckPalette.index(state);
        }
        // Only the measured east-facing mechanism is supported. Reserve the head
        // and destination and refuse an uninterrupted push line to the edge.
        if (moving == null) {
            for (int i = 0; i < cells.length; i++) {
                if (cells[i] != ShipImage.PISTON && cells[i] != ShipImage.EXTENDED_PISTON) continue;
                int end = (i / 16 + 1) * 16;
                int gap = i + 1;
                while (gap < end && cells[gap] != ShipImage.AIR) gap++;
                if (i + 2 >= end || gap == end)
                    throw new IllegalStateException("No push room at local (" + (i % 16 - 8) + ","
                            + i / 256 + "," + (i / 16 % 16 - 8) + ") " + DeckPalette.state(cells[i]));
            }
        }
        return moving == null ? new Capture(new ShipImage(cells), null) : new Capture(null, moving);
    }

}
