package dev.litmus.airship.fabric.entity;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.sync.DeckPalette;
import java.util.List;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static dev.litmus.airship.core.entity.ShipAttachmentState.*;

class ShipItemMovementTest {
    @BeforeAll static void init() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    final ShipPose pose = new ShipPose(0,70,0,0);
    final ShipCollisionService deck = new ShipCollisionService(
            (x,y,z)->DeckPalette.state(y==0 || x==3 && y==1 ? 0 : 4),.125,.25,0);
    final WorldBoundary.Cells air = (x,y,z)->List.of();

    @Test void carriedThroughTurnThenFallsWhenSupportRemoved() {
        var m = new ShipPlayerMovement();
        var end = new WorldPos(2,70.98,0);
        var a = m.advance(deck,pose,end,71.1,air);
        assertEquals(SUPPORTED,a.state());
        for(int n=1;n<=90;n++) {
            var next = new ShipPose(n*.05,70,0,Math.toRadians(n));
            a = m.advance(deck,next,m.projected(),71,air);
            assertEquals(new LocalPos(2,1,0),a.feet());
        }
        var hole = new ShipCollisionService((x,y,z)->DeckPalette.state(4),.125,.25,0);
        var p = m.projected();
        var turn = new ShipPose(4.5,70,0,Math.PI/2);
        assertEquals(SHIP_AIRBORNE,m.advance(hole,turn,p,71,air).state());
        assertEquals(WORLD,m.advance(hole,turn,new WorldPos(p.x(),70.88,p.z()),71,air).state());
    }

    @Test void thrownItemHitsWallBeforeLanding() {
        var m = new ShipPlayerMovement();
        m.launch(deck,pose,new WorldPos(2.8,71.5,.5));
        var a = m.advance(deck,pose,new WorldPos(3.1,71.46,.5),71.5,air);
        assertEquals(2.875,a.feet().x());
        assertTrue(m.collision().blockX());
        assertEquals(SHIP_AIRBORNE,a.state());
    }

    @Test void edgeReleaseAndRealTerrain() {
        var m = new ShipPlayerMovement();
        m.launch(deck,pose,new WorldPos(-7.99,71,.5));
        assertEquals(WORLD,m.advance(deck,pose,new WorldPos(-8.3,71,.5),71,air).state());
        var wall = new net.minecraft.world.phys.AABB(0,0,0,1,1,1);
        assertNull(m.advance(deck,pose,new WorldPos(.5,71,.5),71.1,
                (x,y,z)->y==70?List.of(wall):List.of()));
    }
}
