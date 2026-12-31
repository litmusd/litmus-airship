package dev.litmus.airship.core.entity;

import dev.litmus.airship.core.collision.*;
import dev.litmus.airship.core.math.*;
import static dev.litmus.airship.core.math.ShipTolerances.*;

/** The 16 by 16 probe floor has one walkable plane at local Y=1. */
public record ShipPhysicsContext(Floor floor, double radius) {
    @FunctionalInterface
    public interface Floor {
        boolean solid(int x, int z);
    }

    public ShipPhysicsContext {
        if (!Double.isFinite(radius) || radius <= 0) throw new IllegalArgumentException("Invalid radius");
        java.util.Objects.requireNonNull(floor);
    }

    public ShipAttachment board(ShipPose pose, WorldPos end, double previousY) {
        double top = pose.wy() + 1;
        if (previousY < top - CONTACT_SLOP || end.y() > top + CONTACT_SLOP
                || end.y() > previousY) return null;
        LocalPos p = pose.toLocal(end);
        if (!supports(p.x(), p.z())) return null;
        // Test a thin slice across the contact plane with the incoming world-aligned feet.
        var feet = new Aabb3d(end.x()-radius, top-CONTACT_SLOP, end.z()-radius,
                end.x()+radius, top+CONTACT_SLOP, end.z()+radius);
        for (int x = low(p.x()); x <= high(p.x()); x++)
            for (int z = low(p.z()); z <= high(p.z()); z++) {
                if (!floor.solid(x, z)) continue;
                var block = new Aabb3d(x, 0, z, x+1, 1, z+1);
                if (Sat5Axis.test(OrientedBox2D.fromLocalAabb(block, pose), feet).colliding())
                    return new ShipAttachment(ShipAttachmentState.SUPPORTED, new LocalPos(p.x(), 1, p.z()));
            }
        return null;
    }

    private int low(double p) {
        return Math.max(-8, (int)Math.floor(p - radius + SHAPE_EPSILON));
    }

    private int high(double p) {
        return Math.min(7, (int)Math.floor(p + radius - SHAPE_EPSILON));
    }

    boolean supports(double x, double z) {
        for (int i = low(x); i <= high(x); i++)
            for (int j = low(z); j <= high(z); j++)
                if (floor.solid(i, j)) return true;
        return false;
    }

    boolean outside(double x, double z) {
        return Math.max(Math.abs(x), Math.abs(z)) > 8 + radius + DETACH_MARGIN;
    }
}
