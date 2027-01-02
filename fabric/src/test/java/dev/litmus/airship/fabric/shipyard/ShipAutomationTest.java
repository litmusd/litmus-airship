package dev.litmus.airship.fabric.shipyard;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShipAutomationTest {
    @Test void onlyAuditedSpecialOutputsMaySpawn() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        assertTrue(ShipOutput.projectile(net.minecraft.world.item.Items.ARROW));
        assertTrue(ShipOutput.projectile(net.minecraft.world.item.Items.SPLASH_POTION));
        assertFalse(ShipOutput.projectile(net.minecraft.world.item.Items.TNT));
        assertFalse(ShipOutput.projectile(net.minecraft.world.item.Items.LAVA_BUCKET));
    }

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
