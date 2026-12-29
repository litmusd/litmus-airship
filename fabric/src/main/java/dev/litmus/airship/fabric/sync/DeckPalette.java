package dev.litmus.airship.fabric.sync;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Shared mapping for the four default states in the development protocol. */
public final class DeckPalette {
    private DeckPalette() {}

    private static final List<BlockState> STATES = List.of(
            Blocks.STONE.defaultBlockState(),
            Blocks.YELLOW_CONCRETE.defaultBlockState(),
            Blocks.RED_CONCRETE.defaultBlockState(),
            Blocks.BLUE_CONCRETE.defaultBlockState());

    public static BlockState state(int index) {
        return STATES.get(index);
    }

    public static byte index(BlockState state) {
        int index = STATES.indexOf(state);
        if (index < 0) throw new IllegalStateException("Deck contains air or an unsupported block");
        return (byte) index;
    }
}
