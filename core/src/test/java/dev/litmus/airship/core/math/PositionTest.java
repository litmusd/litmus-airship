package dev.litmus.airship.core.math;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.UUID;

class PositionTest {
    @Test
    void coordinates() {
        for (double d :
                new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> new LocalPos(d, 0, 0));
            assertThrows(IllegalArgumentException.class, () -> new StoragePos(0, d, 0));
            assertThrows(IllegalArgumentException.class, () -> new WorldPos(0, 0, d));
        }
        var block = new BlockPos3i(-1, 0, 1);
        assertEquals(block, new ShipBlockRef(UUID.randomUUID(), block).localBlock());
    }
}
