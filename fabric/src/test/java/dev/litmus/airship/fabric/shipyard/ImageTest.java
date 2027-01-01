package dev.litmus.airship.fabric.shipyard;

import static org.junit.jupiter.api.Assertions.*;
import dev.litmus.airship.fabric.sync.ShipImage;
import org.junit.jupiter.api.Test;

class ImageTest {
    @Test void scan() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var cells = new net.minecraft.world.level.block.state.BlockState[1024];
        java.util.Arrays.fill(cells, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        cells[14] = dev.litmus.airship.fabric.sync.DeckPalette.state(9);
        cells[15] = dev.litmus.airship.fabric.sync.DeckPalette.state(5);
        assertThrows(IllegalStateException.class, () -> SyncDeckFixture.scan(i -> cells[i]));
        cells[13] = dev.litmus.airship.fabric.sync.DeckPalette.state(10);
        cells[14] = dev.litmus.airship.fabric.sync.DeckPalette.state(11);
        assertThrows(IllegalStateException.class, () -> SyncDeckFixture.scan(i -> cells[i]));
        cells[14] = net.minecraft.world.level.block.Blocks.MOVING_PISTON.defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,
                        net.minecraft.core.Direction.EAST);
        assertNotNull(SyncDeckFixture.scan(i -> cells[i]).moving());
        cells[1023] = net.minecraft.world.level.block.Blocks.SAND.defaultBlockState();
        assertTrue(assertThrows(IllegalStateException.class, () -> SyncDeckFixture.scan(i -> cells[i]))
                .getMessage().contains("(7,3,7)"));
    }

    @Test void stationaryCapture() {
        byte[] cells = new byte[1024];
        var image = new ShipImage(cells);
        for (int i = 0; i < cells.length; i++)
            assertEquals(i, ShipImage.index(i % 16 - 8, i / 256, i / 16 % 16 - 8));
        assertThrows(IllegalArgumentException.class, () -> ShipImage.index(8, 0, 0));
        var geometry = new SyncRun.Geometry(image);
        cells[5] = 2;
        cells[5] = 0;
        assertTrue(geometry.publish(new ShipImage(cells)).isEmpty());
        assertEquals(0, geometry.revision());
        cells[1023] = 3;
        cells[0] = 1;
        assertEquals(java.util.List.of(new ShipImage.Edit(0, 1), new ShipImage.Edit(1023, 3)),
                geometry.publish(new ShipImage(cells)));
        assertEquals(1, geometry.revision());
        cells[42] = -1;
        assertThrows(IllegalArgumentException.class, () -> new ShipImage(cells));
        assertEquals(0, geometry.image().get(42));
        java.util.Arrays.fill(cells, (byte) 5);
        assertEquals(1024, geometry.publish(new ShipImage(cells)).size());
        assertTrue(geometry.publish(new ShipImage(cells)).isEmpty());
        assertEquals(2, geometry.revision());
        cells[0] = 127;
        assertThrows(IllegalArgumentException.class, () -> new ShipImage(cells));
    }
}
