package dev.litmus.airship.fabric.client.render;

import dev.litmus.airship.fabric.client.storage.ShipyardClientChunkStore;
import dev.litmus.airship.fabric.client.storage.ShipyardClientChunkStore.Section;

import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

final class DeckFixture {
    final UUID id = UUID.randomUUID();
    final ShipyardClientChunkStore<BlockState> data =
            new ShipyardClientChunkStore<>(Blocks.AIR.defaultBlockState());
    final ShipLocalBlockView view = new ShipLocalBlockView(id, data);

    private final Section neighbor = Section.at(id, 0, 1, 6);
    private Map<Integer, BlockState> saved;

    void edit() {
        if (saved != null) return;
        data.edit(id, 0, 1, 6, Blocks.AIR.defaultBlockState());
        data.edit(id, 0, 1, 5, Blocks.OAK_FENCE.defaultBlockState());
    }

    void unload() {
        if (saved == null) {
            saved = data.snapshot(neighbor).orElseThrow();
            data.unload(neighbor);
        }
    }

    void restore() {
        if (saved != null) {
            data.replace(neighbor, saved);
            saved = null;
        }
    }

    DeckFixture() {
        for (int x = -8; x < 8; x++)
            for (int z = -8; z < 8; z++) {
                boolean arrow =
                        (x == 0 && z >= -4 && z <= 5) || (z >= 2 && z <= 5 && Math.abs(x) == 5 - z);
                place(
                        x,
                        0,
                        z,
                        arrow
                                ? Blocks.RED_CONCRETE
                                : x == -8 && z == -8 ? Blocks.GOLD_BLOCK : Blocks.OAK_PLANKS);
            }
        for (int x = -1; x <= 0; x++) {
            place(x, 1, 6, Blocks.OAK_FENCE);
            place(x, 1, -6, Blocks.OAK_LEAVES);
            place(-6, 1, x, Blocks.CYAN_STAINED_GLASS);
        }
        place(32, 0, 0, Blocks.GOLD_BLOCK);
    }

    private void place(int x, int y, int z, Block block) {
        data.load(Section.at(id, x, y, z));
        data.edit(id, x, y, z, block.defaultBlockState());
    }
}
