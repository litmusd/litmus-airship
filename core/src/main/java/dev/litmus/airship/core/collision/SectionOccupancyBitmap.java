package dev.litmus.airship.core.collision;

import dev.litmus.airship.core.math.*;

import java.util.Optional;

/** Mark every block except permanently non-colliding blocks. Bounds are section-relative. */
public final class SectionOccupancyBitmap {
    private final long[] words = new long[64];
    private int count;
    private Aabb3d bounds;
    private boolean dirty;

    public static int sectionCoord(int block) {
        return Math.floorDiv(block, 16);
    }

    public static int localInSection(int block) {
        return Math.floorMod(block, 16);
    }

    public int occupiedCount() {
        return count;
    }

    public boolean isEmpty() {
        return count == 0;
    }

    private static int index(int x, int y, int z) {
        if ((x | y | z) < 0 || (x | y | z) > 15)
            throw new IllegalArgumentException("Outside section");
        return y << 8 | z << 4 | x;
    }

    public boolean get(int x, int y, int z) {
        int bit = index(x, y, z);
        return (words[bit >>> 6] & (1L << (bit & 63))) != 0;
    }

    public void set(int x, int y, int z, boolean occupied) {
        int bit = index(x, y, z), word = bit >>> 6;
        long mask = 1L << (bit & 63);
        if (((words[word] & mask) != 0) == occupied) return;
        words[word] ^= mask;
        if (occupied) {
            count++;
            if (!dirty) include(x, y, z);
        } else if (--count == 0) {
            bounds = null;
            dirty = false;
        } else if (!dirty) {
            dirty =
                    x == bounds.minX()
                            || x + 1 == bounds.maxX()
                            || y == bounds.minY()
                            || y + 1 == bounds.maxY()
                            || z == bounds.minZ()
                            || z + 1 == bounds.maxZ();
        }
    }

    private void include(int x, int y, int z) {
        Aabb3d block = new Aabb3d(x, y, z, x + 1, y + 1, z + 1);
        bounds = bounds == null ? block : bounds.union(block);
    }

    public Optional<Aabb3d> occupiedLocalBounds() {
        if (dirty) {
            bounds = null;
            for (int w = 0; w < words.length; w++) {
                for (long bits = words[w]; bits != 0; bits &= bits - 1) {
                    int bit = (w << 6) + Long.numberOfTrailingZeros(bits);
                    include(bit & 15, bit >>> 8, (bit >>> 4) & 15);
                }
            }
            dirty = false;
        }
        return Optional.ofNullable(bounds);
    }
}
