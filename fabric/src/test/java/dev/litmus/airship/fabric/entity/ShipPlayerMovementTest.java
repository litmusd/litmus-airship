package dev.litmus.airship.fabric.entity;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.core.entity.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static dev.litmus.airship.core.entity.ShipAttachmentState.*;

class ShipPlayerMovementTest {
    @Test void rotateWalkJumpAndLeave() {
        var movement = new ShipPlayerMovement();
        var deck = new ShipPhysicsContext((x,z) -> true, .3);
        var q = new LocalPos(4,1,0);
        var pose = new ShipPose(0,70,0,0);
        var position = pose.toWorld(q);
        movement.advance(deck,pose,position,72);
        for (int i=1;i<=360;i++) {
            pose = new ShipPose(i*.05,70,0,Math.toRadians(i));
            var a = movement.advance(deck,pose,position,71);
            assertEquals(q,a.feet());
            position = pose.toWorld(q);
        }
        assertEquals(SHIP_AIRBORNE,movement.advance(deck,pose,new WorldPos(22.1,71.42,0),71).state());
        assertEquals(SUPPORTED,movement.advance(deck,pose,new WorldPos(22.1,70.95,0),71.42).state());
        assertNull(movement.advance(deck,pose,new WorldPos(30,71,0),71));
        assertFalse(movement.supported());
    }

    @Test void releaseUsesOrbitDerivativeEvenWhenSamplesRepeatOrSkip() {
        var pose = new ShipPose(0,0,0,Math.PI);
        var next = new ShipPose(0,0,0,-Math.PI + Math.toRadians(3));
        for (var previous : new ShipPose[]{pose, next}) {
            var motion = ShipPlayerMovement.motion(previous,next,true);
            assertEquals(Math.PI/180, motion.angularVelocity(),1e-12);
            assertEquals(4 * Math.PI/180 * next.cosYaw(), motion.linearVelocity().x(),1e-12);
            assertEquals(4 * Math.PI/180 * next.sinYaw(), motion.linearVelocity().z(),1e-12);
        }
        assertEquals(0,ShipPlayerMovement.motion(next,next,false).angularVelocity());
    }
}
