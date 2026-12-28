package dev.litmus.airship.core.collision;

import static dev.litmus.airship.core.collision.ResolutionResult.ResolutionStatus.*;
import static dev.litmus.airship.core.math.ShipTolerances.CONTACT_SLOP;

import dev.litmus.airship.core.math.*;

import java.util.List;

public final class MultiBoxResolver {
    private MultiBoxResolver() {}

    public static ResolutionResult resolve(OrientedBox2D entity, List<Aabb3d> obstacles) {
        return resolve(entity, obstacles, 4);
    }

    public static ResolutionResult resolve(
            OrientedBox2D entity, List<Aabb3d> obstacles, int maxIterations) {
        if (maxIterations < 1 || maxIterations > 8)
            throw new IllegalArgumentException("Expected 1..8 passes");
        WorldVec total = new WorldVec(0, 0, 0);
        for (int pass = 1; pass <= maxIterations; pass++) {
            boolean moved = false;
            double deepest = 0;
            for (Aabb3d b : obstacles) {
                SatResult hit = Sat5Axis.test(entity, b);
                deepest = Math.max(deepest, hit.penetration());
                if (hit.penetration() <= CONTACT_SLOP) continue;
                WorldVec v = hit.mtv();
                entity = entity.translate(v);
                total = new WorldVec(total.x() + v.x(), total.y() + v.y(), total.z() + v.z());
                moved = true;
            }
            if (!moved)
                return new ResolutionResult(
                        total, pass, deepest, pass == 1 && deepest == 0 ? CLEAR : CONVERGED);
        }
        // The final correction can reopen contact with an earlier obstacle.
        double residual = 0;
        for (Aabb3d b : obstacles)
            residual = Math.max(residual, Sat5Axis.test(entity, b).penetration());
        return new ResolutionResult(
                total, maxIterations, residual, residual > CONTACT_SLOP ? PINCHED : CONVERGED);
    }
}
