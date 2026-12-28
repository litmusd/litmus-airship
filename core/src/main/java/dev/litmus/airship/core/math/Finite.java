package dev.litmus.airship.core.math;

public final class Finite {
    private Finite() {}

    public static void check(double... values) {
        for (double v : values)
            if (!Double.isFinite(v))
                throw new IllegalArgumentException("Expected finite value: " + v);
    }
}
