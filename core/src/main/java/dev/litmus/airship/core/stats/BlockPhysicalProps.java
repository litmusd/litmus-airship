package dev.litmus.airship.core.stats;

import dev.litmus.airship.core.math.*;

public record BlockPhysicalProps(double mass, double lift, double thrustPower) {
    public BlockPhysicalProps {
        Finite.check(mass, lift, thrustPower);
        if (mass < 0 || lift < 0 || thrustPower < 0)
            throw new IllegalArgumentException("Negative block contribution");
    }
}
