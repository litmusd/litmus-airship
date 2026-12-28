package dev.litmus.airship.core.math;

public record WorldVel(double x, double y, double z) {
    public WorldVel {
        Finite.check(x, y, z);
    }
}
