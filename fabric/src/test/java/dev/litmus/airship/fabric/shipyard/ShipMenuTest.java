package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.sync.ShipImage;
import dev.litmus.airship.fabric.sync.ShipSyncCodec.Sample;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;
import static dev.litmus.airship.fabric.sync.DeckPalette.*;
import static org.junit.jupiter.api.Assertions.*;

class ShipMenuTest {
    @Test void menuReachTracksCurrentShipCenter() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        int cell = ShipImage.index(6,1,-6);
        var sample = new Sample(12,130,72,-88,Math.PI/2);
        assertTrue(ShipMenu.withinReach(sample,cell,new WorldPos(135.5,73.5,-73.5)));
        assertFalse(ShipMenu.withinReach(sample,cell,new WorldPos(135.5,73.5,-73.49)));
        assertFalse(ShipMenu.withinReach(sample,cell,new WorldPos(136.5,73.5,-93.5)));
        assertTrue(usable(Blocks.CRAFTING_TABLE.defaultBlockState()));
        assertTrue(editable(Blocks.CRAFTING_TABLE.defaultBlockState()));
    }
}
