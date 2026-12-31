package dev.litmus.airship.core.entity;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.core.kinematics.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static dev.litmus.airship.core.entity.ShipAttachmentState.*;

class ShipAttachmentTest {
    private static final ShipPhysicsContext DECK = new ShipPhysicsContext((x,z) -> true, .3);
    private static final LocalVec STILL = new LocalVec(0,0,0);

    @Test void contactAndJump() {
        for (double yaw : new double[]{0, Math.PI/4}) {
            var pose = new ShipPose(5,70,-10,yaw);
            var q = new LocalPos(-2.5,1,-.5);
            var at = pose.toWorld(q);
            var hole = new ShipPhysicsContext((x,z) -> x != -3 || z != -1, .3);
            assertNull(hole.board(pose, at, 71));
            assertNull(DECK.board(pose, at, 70));
            assertNull(DECK.board(pose, pose.toWorld(new LocalPos(0,1.5,0)), 72));
            var a = DECK.board(pose, at, 72);
            assertEquals(SUPPORTED,a.state());
            var jump = a.move(DECK, new LocalVec(.2,.42,0));
            assertEquals(SHIP_AIRBORNE,jump.state());
            assertEquals(-2.3,jump.feet().x(),1e-12);
            var land = jump.move(DECK,new LocalVec(0,-.6,0));
            assertEquals(SUPPORTED,land.state());
            assertEquals(1,land.feet().y());
            assertEquals(SHIP_AIRBORNE,a.move(hole,STILL).state());
            assertEquals(WORLD,a.move(hole,new LocalVec(0,-.08,0)).state());
        }
    }

    @Test void orbitAndRelease() {
        var q = new LocalPos(7.9,1,-2);
        var a = new ShipAttachment(SUPPORTED,q);
        for (int i=0;i<=360;i++) {
            var pose = new ShipPose(i,70,-8,Math.toRadians(i));
            a = a.move(DECK,STILL);
            assertEquals(pose.toWorld(q),pose.toWorld(a.feet()));
            assertEquals(q,a.feet());
        }
        var edge = a.move(DECK,new LocalVec(.41,0,0));
        assertEquals(SHIP_AIRBORNE,edge.state());
        var out = edge.move(DECK,new LocalVec(.1,0,0));
        assertEquals(WORLD,out.state());
        var p = new ShipPose(0,0,0,0);
        var tick = new ShipMotionTick(p,p,.1,new WorldVel(.5,0,0),.1);
        var v = out.release(tick,new LocalVel(.2,0,0));
        assertEquals(.9,v.x(),1e-12);
        assertEquals(.841,v.z(),1e-12);
    }

    @Test void satRejectsCornerWithNoWorldFootprintContact() {
        var pose = new ShipPose(0, 0, 0, Math.PI / 4);
        // A local square overlaps the corner, but the incoming rotated footprint misses it.
        assertNull(DECK.board(pose, pose.toWorld(new LocalPos(8.28, 1, 8.28)), 1.1));
        assertNotNull(DECK.board(pose, pose.toWorld(new LocalPos(8.1, 1, 8.1)), 1.1));
    }

    @Test void cannotReattachFromBelowOrMoveAfterRelease() {
        var hole = new ShipPhysicsContext((x,z) -> false, .3);
        var feet = new LocalPos(.5, 1, .5);
        var falling = new ShipAttachment(SUPPORTED, feet).move(hole, new LocalVec(0, -.03, 0));
        assertEquals(SHIP_AIRBORNE, falling.state());
        var released = falling.move(DECK, new LocalVec(0, -.05, 0));
        assertEquals(WORLD, released.state());
        assertThrows(IllegalStateException.class, () -> released.move(DECK, STILL));
    }
}
