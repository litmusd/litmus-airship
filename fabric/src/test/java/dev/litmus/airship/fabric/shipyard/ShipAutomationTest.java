package dev.litmus.airship.fabric.shipyard;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShipAutomationTest {
    @Test void slotIncludesOnlyItsOwnFourLayers() {
        assertEquals(0,ShipAutomation.index(new BlockPos(0,128,0)));
        assertEquals(1023,ShipAutomation.index(new BlockPos(15,131,15)));
        for (var d : net.minecraft.core.Direction.values()) {
            var corner = d.getAxisDirection()==net.minecraft.core.Direction.AxisDirection.POSITIVE
                    ? new BlockPos(15,131,15) : new BlockPos(0,128,0);
            assertEquals(-1,ShipAutomation.index(corner.relative(d)));
        }
    }
}
