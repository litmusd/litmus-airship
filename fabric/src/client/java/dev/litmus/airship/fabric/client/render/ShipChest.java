package dev.litmus.airship.fabric.client.render;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

/** Detached visual state only. Never attach this chest to the overworld. */
public final class ShipChest extends ChestBlockEntity {
    ShipChest(BlockPos pos, BlockState state) { super(pos,state); }

    boolean raised(Set<BlockPos> viewers) {
        var pos = getBlockPos();
        var state = getBlockState();
        return viewers.contains(pos) || state.getValue(ChestBlock.TYPE)!=ChestType.SINGLE
                && viewers.contains(pos.relative(ChestBlock.getConnectedDirection(state)));
    }
}
