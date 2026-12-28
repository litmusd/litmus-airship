package dev.litmus.airship.core.math;

public record StoragePos(double x, double y, double z) {
    public StoragePos {
        Finite.check(x, y, z);
    }
}
