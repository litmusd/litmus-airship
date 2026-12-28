package dev.litmus.airship.core.math;

import static java.lang.Math.*;

public record Aabb3d(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
    public Aabb3d {
        Finite.check(minX, minY, minZ, maxX, maxY, maxZ);
        if (minX > maxX || minY > maxY || minZ > maxZ)
            throw new IllegalArgumentException("Inverted bounds");
    }

    public double centerX() {
        return minX * .5 + maxX * .5;
    }

    public double halfX() {
        return maxX * .5 - minX * .5;
    }

    public double centerY() {
        return minY * .5 + maxY * .5;
    }

    public double halfY() {
        return maxY * .5 - minY * .5;
    }

    public double centerZ() {
        return minZ * .5 + maxZ * .5;
    }

    public double halfZ() {
        return maxZ * .5 - minZ * .5;
    }

    public Aabb3d expand(double margin) {
        return expand(margin, margin, margin);
    }

    public Aabb3d expand(double x, double y, double z) {
        if (x < 0 || y < 0 || z < 0) throw new IllegalArgumentException("Negative expansion");
        return new Aabb3d(minX - x, minY - y, minZ - z, maxX + x, maxY + y, maxZ + z);
    }

    public Aabb3d translate(double x, double y, double z) {
        return new Aabb3d(minX + x, minY + y, minZ + z, maxX + x, maxY + y, maxZ + z);
    }

    public Aabb3d union(Aabb3d b) {
        return new Aabb3d(
                min(minX, b.minX),
                min(minY, b.minY),
                min(minZ, b.minZ),
                max(maxX, b.maxX),
                max(maxY, b.maxY),
                max(maxZ, b.maxZ));
    }

    /** Inclusive for conservative candidate queries. */
    public boolean intersects(Aabb3d b) {
        return minX <= b.maxX
                && maxX >= b.minX
                && minY <= b.maxY
                && maxY >= b.minY
                && minZ <= b.maxZ
                && maxZ >= b.minZ;
    }
}
