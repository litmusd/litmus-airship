package dev.litmus.airship.core.math;

public record WorldVec(double x, double y, double z) {
    public WorldVec {
        Finite.check(x, y, z);
    }
}
