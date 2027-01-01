package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.fabric.sync.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static dev.litmus.airship.fabric.sync.ShipImage.index;

class CabinTest {
    @BeforeAll static void init() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test void layoutAndPaletteRoundTrip() {
        BlockState[] cells = new BlockState[ShipImage.SIZE];
        for (int i = 0; i < cells.length; i++) cells[i] = CabinFixture.state(i);
        var image = SyncDeckFixture.scan(i -> cells[i]).image();
        assertEquals(12, image.get(index(0,1,2)));
        assertEquals(13, image.get(index(0,2,2)));
        assertEquals(14, image.get(index(-5,2,2)));
        assertEquals(ShipImage.AIR, image.get(index(0,1,0)));
        assertEquals(0, image.get(index(0,3,4)));
        for (int i = 0; i <= 17; i++) assertEquals(i, DeckPalette.index(DeckPalette.state(i)));
        for (int x = 3; x <= 6; x++)
            assertEquals(x == 3 ? 15 : x == 6 ? 17 : 16, image.get(index(x,1,-3)));
        assertThrows(IllegalArgumentException.class, () -> new ShipImage.Edit(0,18));
    }

    @Test void rejectsEditsBeforeWriting() {
        var air = DeckPalette.state(ShipImage.AIR);
        CabinFixture.check(i -> i < 256 ? CabinFixture.state(i) : air);
        assertThrows(IllegalStateException.class, () -> CabinFixture.check(i -> air));
        assertThrows(IllegalStateException.class, () -> CabinFixture.check(i ->
                i < 256 ? CabinFixture.state(i) : i == 1023 ? DeckPalette.state(0) : air));
        assertThrows(IllegalStateException.class, () -> CabinFixture.check(CabinFixture::state));
    }
}
