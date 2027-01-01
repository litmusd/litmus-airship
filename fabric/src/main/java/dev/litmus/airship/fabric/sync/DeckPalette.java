package dev.litmus.airship.fabric.sync;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.Direction;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import java.util.List;

/** Shared mapping for fixture states in the development protocol. */
public final class DeckPalette {
    private DeckPalette() {}

    private static final BlockState DOOR = Blocks.OAK_DOOR.defaultBlockState()
            .setValue(HORIZONTAL_FACING, Direction.NORTH).setValue(OPEN, true);
    private static final BlockState FENCE = Blocks.OAK_FENCE.defaultBlockState();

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
            Blocks.PISTON_HEAD.defaultBlockState().setValue(FACING, Direction.EAST),
            DOOR.setValue(DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER),
            DOOR.setValue(DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER),
            Blocks.STONE_STAIRS.defaultBlockState().setValue(HORIZONTAL_FACING, Direction.SOUTH),
            FENCE.setValue(EAST, true),
            FENCE.setValue(EAST, true).setValue(WEST, true),
            FENCE.setValue(WEST, true));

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
