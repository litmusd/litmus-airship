package dev.litmus.airship.core.math;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BoundsTest {
    @Test
    void geometry() {
        var a = new Aabb3d(-1, -2, -3, 1, 2, 3);
        assertEquals(0, a.centerX());
        assertEquals(3, a.halfZ());
        var b = a.translate(3, 0, 0);
        assertFalse(a.intersects(b));
        assertTrue(a.expand(2).intersects(b));
        assertEquals(new Aabb3d(-1, -2, -3, 4, 2, 3), a.union(b));
        assertThrows(IllegalArgumentException.class, () -> new Aabb3d(0, 1, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new LocalVec(0, 0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new WorldVec(0, Double.NaN, 0));
        assertThrows(IllegalArgumentException.class, () -> new LocalVel(Double.NaN, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new WorldVel(0, 0, Double.NaN));
    }
}
