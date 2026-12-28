package dev.litmus.airship.core.math;

public record LocalVel(double x, double y, double z) {
    public LocalVel {
        Finite.check(x, y, z);
    }
}
