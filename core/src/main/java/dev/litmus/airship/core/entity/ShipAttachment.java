package dev.litmus.airship.core.entity;

import dev.litmus.airship.core.kinematics.*;
import dev.litmus.airship.core.math.*;
import static dev.litmus.airship.core.entity.ShipAttachmentState.*;
import static dev.litmus.airship.core.math.ShipTolerances.*;

/** WORLD is the final sample used to transfer velocity before discarding the attachment. */
public record ShipAttachment(ShipAttachmentState state, LocalPos feet) {
    public ShipAttachment move(ShipPhysicsContext deck, LocalVec delta) {
        if (state == WORLD) throw new IllegalStateException("Already detached");
        double x = feet.x() + delta.x(), z = feet.z() + delta.z();
        double y = feet.y() + delta.y();
        if (delta.y() <= 0 && feet.y() >= 1 - CONTACT_SLOP && y <= 1 + CONTACT_SLOP
                && deck.supports(x, z))
            return new ShipAttachment(SUPPORTED, new LocalPos(x, 1, z));
        boolean outside = deck.outside(x, z) || y < 1 - DETACH_MARGIN;
        return new ShipAttachment(outside ? WORLD : SHIP_AIRBORNE, new LocalPos(x, y, z));
    }

    public WorldVel release(ShipMotionTick tick, LocalVel velocity) {
        if (state != WORLD) throw new IllegalStateException("Still attached");
        return VelocityTransfer.releaseVelocity(tick, feet, velocity);
    }
}
