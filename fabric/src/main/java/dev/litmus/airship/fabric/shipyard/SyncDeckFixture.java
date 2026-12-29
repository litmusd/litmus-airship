package dev.litmus.airship.fabric.shipyard;

import static dev.litmus.airship.fabric.sync.DeckSnapshot.*;

import dev.litmus.airship.fabric.sync.DeckPalette;
import dev.litmus.airship.fabric.sync.DeckSnapshot;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;

final class SyncDeckFixture {
    private SyncDeckFixture() {}

    static int color(int x, int z) {
        if (x == -8 && z == -8) return RED;
        if (x == 0 && z >= -5 && z <= 6) return YELLOW;
        if (z >= 3 && Math.abs(x) == 6 - z) return YELLOW;
        return STONE;
    }

    private static BlockPos position(LevelChunk chunk, int i) {
        return chunk.getPos().getBlockAt(i % 16, 128, i / 16);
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

    static DeckSnapshot capture(LevelChunk chunk) {
        byte[] cells = new byte[256];
        for (int i = 0; i < cells.length; i++) {
            var pos = position(chunk, i);
            if (chunk.getBlockEntity(pos) != null) throw new IllegalStateException("Unexpected block entity");
            cells[i] = DeckPalette.index(chunk.getBlockState(pos));
        }
        return new DeckSnapshot(cells);
    }
}
