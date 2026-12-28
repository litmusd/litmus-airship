package dev.litmus.airship.core.collision;

import dev.litmus.airship.core.math.*;

public record SatResult(boolean colliding, WorldVec mtv, double penetration) {
    public SatResult {
        Finite.check(penetration);
        java.util.Objects.requireNonNull(mtv);
        if (colliding ? penetration <= 0 : penetration != 0)
            throw new IllegalArgumentException("Invalid penetration");
    }

    private static final SatResult NONE = new SatResult(false, new WorldVec(0, 0, 0), 0);

    public static SatResult separated() {
        return NONE;
    }

    public static SatResult colliding(WorldVec mtv, double penetration) {
        return new SatResult(true, mtv, penetration);
    }
}
