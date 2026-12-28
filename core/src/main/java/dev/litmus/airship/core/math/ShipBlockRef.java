package dev.litmus.airship.core.math;

import java.util.*;

public record ShipBlockRef(UUID shipId, BlockPos3i localBlock) {
    public ShipBlockRef {
        Objects.requireNonNull(shipId);
        Objects.requireNonNull(localBlock);
    }
}
