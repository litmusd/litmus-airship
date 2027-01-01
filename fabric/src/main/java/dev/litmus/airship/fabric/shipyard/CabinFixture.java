package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.fabric.sync.*;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

final class CabinFixture {
    private CabinFixture() {}

    static BlockState state(int i) {
        int x = i % 16 - 8, y = i / 256, z = i / 16 % 16 - 8;
        return DeckPalette.state(cell(x, y, z));
    }

    private static int cell(int x, int y, int z) {
        if (y == 0) return SyncDeckFixture.color(x, z);
        if (Math.abs(x) <= 2 && z >= 2 && z <= 6) {
            if (y == 3) return DeckSnapshot.STONE;
            if (x == 0 && z == 2) return y == 1 ? 12 : 13;
            if (Math.abs(x) == 2 || z == 2 || z == 6) return DeckSnapshot.STONE;
        }
        if (x == -5 && y <= 2 && z >= 1 && z <= 4) {
            if (y == z) return 14;
            if (y < z) return DeckSnapshot.STONE;
        }
        if (z == -3 && y == 1 && x >= 3 && x <= 6)
            return x == 3 ? 15 : x == 6 ? 17 : 16;
        return ShipImage.AIR;
    }

    static void check(IntFunction<BlockState> read) {
        for (int i = 0; i < ShipImage.SIZE; i++) {
            var expected = i < 256 ? state(i) : DeckPalette.state(ShipImage.AIR);
            if (read.apply(i) != expected)
                throw new IllegalStateException("Cabin requires the original empty deck, mismatch at cell " + i);
        }
    }

    static void install(ServerLevel level, LevelChunk chunk) {
        IntFunction<BlockPos> position = i ->
                chunk.getPos().getBlockAt(i % 16, 128 + i / 256, i / 16 % 16);
        check(i -> chunk.getBlockState(position.apply(i)));
        // Both door halves and the final fence connections are specified by the layout.
        for (int i = 256; i < ShipImage.SIZE; i++) {
            var block = state(i);
            if (!block.isAir() && !level.setBlock(position.apply(i), block,
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE))
                throw new IllegalStateException("Cabin write failed at cell " + i);
        }
    }
}
