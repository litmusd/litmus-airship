package dev.litmus.airship.fabric.client.render;

import static org.junit.jupiter.api.Assertions.*;

import dev.litmus.airship.fabric.client.storage.ShipyardClientChunkStore;
import dev.litmus.airship.fabric.client.storage.ShipyardClientChunkStore.Section;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;

import org.junit.jupiter.api.Test;

import java.util.UUID;

class ShipLocalBlockViewTest {
    @Test
    void fenceAndLightAcrossSeam() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var ship = UUID.randomUUID();
        var data = new ShipyardClientChunkStore<>(Blocks.AIR.defaultBlockState());
        var view = new ShipLocalBlockView(ship, data);
        var pos = new BlockPos(-1, 1, 0);
        data.load(Section.at(ship, -1, 1, 0));
        data.edit(ship, -1, 1, 0, Blocks.OAK_FENCE.defaultBlockState());
        assertTrue(view.getBlockState(pos.east()).isAir());
        assertFalse(view.getBlockState(pos).getValue(FenceBlock.EAST));
        var neighbor = Section.at(ship, 0, 1, 0);
        data.load(neighbor);
        data.edit(ship, 0, 1, 0, Blocks.OAK_FENCE.defaultBlockState());
        assertTrue(view.getBlockState(pos).getValue(FenceBlock.EAST));
        assertTrue(view.getBlockState(pos.east()).getValue(FenceBlock.WEST));
        data.unload(neighbor);
        assertFalse(view.getBlockState(pos).getValue(FenceBlock.EAST));
        assertTrue(view.getFluidState(pos).isEmpty());
        view.light(4);
        assertEquals(4, view.getBrightness(LightLayer.BLOCK, pos));
        assertEquals(0, view.getBrightness(LightLayer.SKY, pos));
        assertThrows(IllegalArgumentException.class, () -> view.light(16));
    }
}
