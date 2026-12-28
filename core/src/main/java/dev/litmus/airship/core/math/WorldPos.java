package dev.litmus.airship.core.math;

public record WorldPos(double x, double y, double z) {
    public WorldPos {
        Finite.check(x, y, z);
    }
}
