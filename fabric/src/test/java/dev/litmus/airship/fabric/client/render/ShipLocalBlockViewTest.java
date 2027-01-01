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

    @Test
    void fixtureEditsAndReloadStayLocal() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var deck = new DeckFixture();
        assertEquals(5, deck.data.drainDirty().size());
        var seam = new BlockPos(-1, 1, 6);
        assertTrue(deck.view.getBlockState(seam).getValue(FenceBlock.EAST));
        deck.edit();
        assertEquals(2, deck.data.drainDirty().size());
        deck.edit();
        assertTrue(deck.data.drainDirty().isEmpty());
        assertFalse(deck.view.getBlockState(seam).getValue(FenceBlock.EAST));
        deck.unload();
        deck.unload();
        deck.edit();
        assertEquals(4, deck.data.drainDirty().size());
        deck.restore();
        assertTrue(deck.view.getBlockState(seam.east().north()).is(Blocks.OAK_FENCE));
        assertEquals(4, deck.data.drainDirty().size());
        deck.restore();
        assertTrue(deck.data.drainDirty().isEmpty());
    }

    @Test
    void localEmissionCrossesSeamsAndClearsAfterRemoval() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var ship = UUID.randomUUID();
        var data = new ShipyardClientChunkStore<>(Blocks.AIR.defaultBlockState());
        var view = new ShipLocalBlockView(ship, data);
        var pos = new BlockPos(-1, 1, 0);
        data.load(Section.at(ship, -1, 1, 0));
        data.load(Section.at(ship, 0, 1, 0));
        data.edit(ship, -1, 1, 0, Blocks.TORCH.defaultBlockState());
        data.edit(ship, 0, 1, 0, Blocks.GLASS.defaultBlockState());
        view.relight();
        assertEquals(14, view.getBrightness(LightLayer.BLOCK, pos));
        assertEquals(12, view.getRawBrightness(pos.east(2), 15));
        assertEquals(15, view.getRawBrightness(pos.east(2), 0));
        data.drainDirty();
        view.relight();
        assertTrue(data.drainDirty().isEmpty());
        data.edit(ship, 0, 1, 0, Blocks.STONE.defaultBlockState());
        view.relight();
        assertEquals(0, view.getBrightness(LightLayer.BLOCK, pos.east()));
        assertEquals(0, view.getBrightness(LightLayer.SKY, pos.east().below()));
        assertEquals(10, view.getBrightness(LightLayer.BLOCK, pos.east(2)));
        data.edit(ship, -1, 1, 0, Blocks.LANTERN.defaultBlockState());
        view.relight();
        assertEquals(15, view.getBrightness(LightLayer.BLOCK, pos));
        data.edit(ship, -1, 1, 0, Blocks.AIR.defaultBlockState());
        view.relight();
        assertEquals(0, view.getBrightness(LightLayer.BLOCK, pos.east(2)));
    }
}
