package dev.litmus.airship.fabric.client.render;

import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShipChestTest {
    @Test void eitherViewerRaisesBothHalvesOnly() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var pos = new BlockPos(-1,1,0);
        var single = Blocks.CHEST.defaultBlockState();
        var left = single.setValue(ChestBlock.TYPE,ChestType.LEFT);
        var right = single.setValue(ChestBlock.TYPE,ChestType.RIGHT);
        assertTrue(new ShipChest(pos,left).raised(Set.of(pos.east())));
        assertTrue(new ShipChest(pos.east(),right).raised(Set.of(pos)));
        assertFalse(new ShipChest(pos,single).raised(Set.of(pos.east())));
        assertFalse(new ShipChest(pos,left).raised(Set.of()));
    }
}
