package dev.litmus.airship.fabric.sync;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.Direction;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Shared mapping for fixture states in the development protocol. */
public final class DeckPalette {
    private DeckPalette() {}

    private static final List<BlockState> STATES = List.of(
            Blocks.STONE.defaultBlockState(),
            Blocks.YELLOW_CONCRETE.defaultBlockState(),
            Blocks.RED_CONCRETE.defaultBlockState(),
            Blocks.BLUE_CONCRETE.defaultBlockState(),
            Blocks.AIR.defaultBlockState(),
            Blocks.GOLD_BLOCK.defaultBlockState(),
            Blocks.REDSTONE_BLOCK.defaultBlockState(),
            Blocks.REDSTONE_LAMP.defaultBlockState().setValue(LIT, false),
            Blocks.REDSTONE_LAMP.defaultBlockState().setValue(LIT, true),
            Blocks.PISTON.defaultBlockState().setValue(FACING, Direction.EAST).setValue(EXTENDED, false),
            Blocks.PISTON.defaultBlockState().setValue(FACING, Direction.EAST).setValue(EXTENDED, true),
            Blocks.PISTON_HEAD.defaultBlockState().setValue(FACING, Direction.EAST));

    public static boolean supportsPlayer(BlockState state) {
        return state.isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,
                net.minecraft.core.BlockPos.ZERO);
    }

    public static BlockState state(int index) {
        return STATES.get(index);
    }

    public static byte index(BlockState state) {
        int index = STATES.indexOf(state);
        if (index < 0) throw new IllegalStateException("Deck contains an unsupported block");
        return (byte) index;
    }
}
