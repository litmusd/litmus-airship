package dev.litmus.airship.core.collision;

import static org.junit.jupiter.api.Assertions.*;

import dev.litmus.airship.core.math.*;

import org.junit.jupiter.api.Test;

class SectionTest {
    @Test
    void bits() {
        int[] coords = {-1, -16, -17, 0, 15, 16},
                sections = {-1, -1, -2, 0, 0, 1},
                locals = {15, 0, 15, 0, 15, 0};
        for (int i = 0; i < coords.length; i++) {
            assertEquals(sections[i], SectionOccupancyBitmap.sectionCoord(coords[i]));
            assertEquals(locals[i], SectionOccupancyBitmap.localInSection(coords[i]));
        }
        var b = new SectionOccupancyBitmap();
        for (int k = 0; k < 4096; k++) b.set(k & 15, k >> 8, k >> 4 & 15, true);
        assertEquals(4096, b.occupiedCount());
        assertEquals(new Aabb3d(0, 0, 0, 16, 16, 16), b.occupiedLocalBounds().orElseThrow());
        for (int k = 1; k < 4096; k++) b.set(k & 15, k >> 8, k >> 4 & 15, false);
        b.set(0, 0, 0, true);
        assertEquals(1, b.occupiedCount());
        assertTrue(b.get(0, 0, 0));
        assertEquals(new Aabb3d(0, 0, 0, 1, 1, 1), b.occupiedLocalBounds().orElseThrow());
        b.set(0, 0, 0, false);
        assertTrue(b.isEmpty());
        assertTrue(b.occupiedLocalBounds().isEmpty());
        b.set(15, 9, 3, true);
        b.set(7, 2, 1, true);
        b.set(7, 2, 1, false);
        b.set(13, 8, 2, true);
        assertEquals(new Aabb3d(13, 8, 2, 16, 10, 4), b.occupiedLocalBounds().orElseThrow());
        assertThrows(IllegalArgumentException.class, () -> b.get(-1, 0, 0));
    }

    @Test
    void sweep() {
        var bounds = new Aabb3d(16, -2, 0, 32, 14, 16);
        for (double angle : new double[] {-.8, 1e-8, 2.5, 4 * Math.PI}) {
            var sweep =
                    SectionBroadphase.sweptWorldAabb(
                            bounds, pose(0, angle), pose(1, angle), angle, 36);
            for (int i = 0; i <= 256; i++) {
                var pose = pose(i / 256., angle);
                for (int k = 0; k < 8; k++) {
                    var p =
                            pose.toWorld(
                                    new LocalPos(
                                            (k & 1) == 0 ? 16 : 32,
                                            (k & 2) == 0 ? -2 : 14,
                                            (k & 4) == 0 ? 0 : 16));
                    assertTrue(
                            p.x() > sweep.minX()
                                    && p.x() < sweep.maxX()
                                    && p.y() > sweep.minY()
                                    && p.y() < sweep.maxY()
                                    && p.z() > sweep.minZ()
                                    && p.z() < sweep.maxZ());
                }
            }
        }
    }

    private ShipPose pose(double a, double angle) {
        return new ShipPose(a, 64 + a, -a, 3 + a * angle);
    }
}
