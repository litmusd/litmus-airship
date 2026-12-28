package dev.litmus.airship.core.collision;

import dev.litmus.airship.core.math.*;

public record ResolutionResult(
        WorldVec totalCorrection,
        int iterationsUsed,
        double maxResidualPenetration,
        ResolutionStatus status) {
    public enum ResolutionStatus {
        CLEAR,
        CONVERGED,
        PINCHED
    }

    public ResolutionResult {
        Finite.check(maxResidualPenetration);
        java.util.Objects.requireNonNull(totalCorrection);
        java.util.Objects.requireNonNull(status);
    }
}
