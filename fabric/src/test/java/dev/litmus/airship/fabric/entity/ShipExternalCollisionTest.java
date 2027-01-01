package dev.litmus.airship.fabric.entity;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.sync.DeckPalette;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class ShipExternalCollisionTest {
    @BeforeAll static void init() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    private final ShipCollisionService deck = new ShipCollisionService((x,y,z) ->
            DeckPalette.state(y==0 && (x!=2 || z!=2) || x==4 && z!=0 && y<=2 ? 0 : 4),.3,1.8,0);
    private final ShipPose pose = new ShipPose(0,70,0,0);

    @Test void highSpeedAscentDescentAndHoles() {
        for (double yaw : new double[]{0,.785,1.57,-2.3}) {
            var p = new ShipPose(10,70,-12,yaw);
            var up = new Vec3(0,6,0);
            assertEquals(1.2,ShipExternalCollision.clip(deck,p,p.toWorld(new LocalPos(0,-3,0)),up).y,1e-7);
            assertEquals(-2,ShipExternalCollision.clip(deck,p,p.toWorld(new LocalPos(0,3,0)),new Vec3(0,-6,0)).y,1e-7);
            assertEquals(up,ShipExternalCollision.clip(deck,p,p.toWorld(new LocalPos(2.5,-3,2.5)),up));
            assertEquals(1.2,ShipExternalCollision.clip(deck,p,p.toWorld(new LocalPos(2.2,-3,2.5)),up).y,1e-7);
        }
    }

    @Test void rotatedWallSlidesAndDoorAllowsPassage() {
        var p = new ShipPose(1,70,2,Math.PI/4);
        var v = p.toWorld(new LocalVec(5,0,.4));
        var delta = new Vec3(v.x(),0,v.z());
        var stopped = ShipExternalCollision.clip(deck,p,p.toWorld(new LocalPos(2,1,2)),delta);
        var local = p.toLocal(new WorldVec(stopped.x,0,stopped.z));
        assertEquals(1.7,local.x(),1e-7);
        assertEquals(.4,local.z(),1e-7);
        var straight = p.toWorld(new LocalVec(5,0,0));
        var through = new Vec3(straight.x(),0,straight.z());
        assertEquals(through,ShipExternalCollision.clip(deck,p,p.toWorld(new LocalPos(2,1,.5)),through));
    }

    @Test void sideApproachAndDiagonalSweep() {
        assertEquals(1.7,ShipExternalCollision.clip(deck,pose,new WorldPos(-10,70.5,0),new Vec3(6,0,0)).x,1e-7);
        assertEquals(0,ShipExternalCollision.clip(deck,pose,new WorldPos(0,68.2,0),new Vec3(0,.5,0)).y,1e-7);
        var across = new Vec3(6,6,0);
        assertNotEquals(across,ShipExternalCollision.clip(deck,pose,new WorldPos(-10,67,0),across));
    }
}
