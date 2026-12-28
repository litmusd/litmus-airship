package dev.litmus.airship.core.math;

public record LocalPos(double x, double y, double z) {
    public LocalPos {
        Finite.check(x, y, z);
    }
}
