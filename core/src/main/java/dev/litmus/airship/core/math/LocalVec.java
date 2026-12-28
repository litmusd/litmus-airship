package dev.litmus.airship.core.math;

public record LocalVec(double x, double y, double z) {
    public LocalVec {
        Finite.check(x, y, z);
    }
}
