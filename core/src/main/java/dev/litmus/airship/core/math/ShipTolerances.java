package dev.litmus.airship.core.math;

public final class ShipTolerances {
    private ShipTolerances() {}

    public static final double SHAPE_EPSILON = 1e-7,
            BROADPHASE_MARGIN = 1e-3,
            CONTACT_SLOP = 1e-5,
            DETACH_MARGIN = .05,
            NETWORK_THRESHOLD = 1e-4;
}
