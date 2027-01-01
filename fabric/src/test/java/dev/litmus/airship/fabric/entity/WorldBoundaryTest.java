package dev.litmus.airship.fabric.entity;

import dev.litmus.airship.core.math.*;
import java.util.*;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorldBoundaryTest {
    private final ShipPose pose = new ShipPose(0,0,0,0);
    private final AABB dock = new AABB(8,0,-3,14,1,3);
    private final WorldBoundary terrain = new WorldBoundary(List.of(dock), .3,1.8);

    @Test void dockHasPriorityOnlyWithFootContact() {
        assertTrue(terrain.supports(new WorldPos(8,1,0)));
        assertFalse(terrain.supports(new WorldPos(7.7,1,0)));
        assertFalse(terrain.supports(new WorldPos(8,1.01,0)));
        assertFalse(terrain.supports(new WorldPos(7,1,0)));
    }

    @Test void wallClipsCarryAndKeepsTangent() {
        var wall = new WorldBoundary(List.of(new AABB(1,1,-1,1.05,4,1)),.3,1.8);
        var start = new WorldPos(.6,1,0);
        var clipped = wall.clip(start,new WorldPos(2,1,.2),pose);
        assertEquals(.7,clipped.x(),1e-9);
        assertEquals(.2,clipped.z(),1e-9);
        assertEquals(start,wall.clip(start,start,pose));
    }

    @Test void rotatedCornerChecksBothBodyFrames() {
        var wall = new WorldBoundary(List.of(new AABB(1,1,-1,2,4,1)),.3,1.8);
        var at = new WorldPos(.65,1,0);
        assertEquals(at,wall.clip(at,at,pose));
        var rotated = wall.clip(at,at,new ShipPose(0,0,0,Math.PI/4));
        assertEquals(1-.3*Math.sqrt(2),rotated.x(),1e-8);
    }

    @Test void unknownIsNeverEmpty() {
        assertNull(WorldBoundary.collect(new WorldPos(0,1,0),new WorldPos(.2,1,0),.3,1.8,
                (x,y,z) -> null));
    }

    @org.junit.jupiter.api.BeforeAll static void init() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    private final ShipCollisionService deck = new ShipCollisionService((x,y,z) ->
            dev.litmus.airship.fabric.sync.DeckPalette.state(y == 0 ? 0 : 4),.3,1.8,.6);
    private final WorldBoundary.Cells cells = (x,y,z) -> x >= 8 && y == 0
            ? List.of(new AABB(0,0,0,1,1,1)) : List.of();

    @Test void crossBothWaysAndIgnorePassingDeck() {
        var m = new ShipPlayerMovement();
        assertNotNull(m.advance(deck,pose,new WorldPos(7.5,1,0),1.2,cells));
        assertTrue(m.supported());
        assertNull(m.advance(deck,pose,new WorldPos(7.8,1,0),1,cells));
        assertFalse(m.supported());
        assertNull(m.advance(deck,new ShipPose(1,0,0,.3),new WorldPos(8,1,0),1,cells));
        assertNotNull(m.advance(deck,pose,new WorldPos(7.65,.92,0),1,cells));
        assertTrue(m.supported());
        assertNull(m.advance(deck,pose,new WorldPos(7.6,1,0),1,(x,y,z) -> null));
        assertFalse(m.supported());
    }

    @Test void movingShipCannotCarryPlayerThroughWall() {
        var m = new ShipPlayerMovement();
        WorldBoundary.Cells wall = (x,y,z) -> x == 1 && y == 1
                ? List.of(new AABB(0,0,0,1,1,1)) : List.of();
        var at = new WorldPos(.6,1,.5);
        m.advance(deck,pose,at,1.2,wall);
        var shifted = new ShipPose(.25,0,0,0);
        var hit = m.advance(deck,shifted,at,1,wall);
        assertEquals(.7,shifted.toWorld(hit.feet()).x(),1e-9);
        assertTrue(m.supported());
    }

    @Test void boardMovingDeckAndDropThroughAnOpening() {
        var m = new ShipPlayerMovement();
        var moving = new ShipPose(.1,0,.05,Math.PI/4);
        assertNull(m.advance(deck,moving,new WorldPos(.1,1.2,.05),2,cells));
        assertNotNull(m.advance(deck,moving,new WorldPos(.1,.95,.05),1.2,cells));
        var gap = new ShipCollisionService((x,y,z) ->
                dev.litmus.airship.fabric.sync.DeckPalette.state(4),.3,1.8,.6);
        var out = m.advance(gap,moving,new WorldPos(.1,.92,.05),1,cells);
        assertEquals(dev.litmus.airship.core.entity.ShipAttachmentState.WORLD,out.state());
        assertNull(m.advance(deck,moving,new WorldPos(.1,.7,.05),.92,cells));
    }

    @Test void slidingOverDockReleasesWithoutFurtherCarry() {
        var m = new ShipPlayerMovement();
        var at = new WorldPos(7.6,1,0);
        m.advance(deck,pose,at,1.1,cells);
        var shifted = new ShipPose(.2,0,0,0);
        var exit = m.advance(deck,shifted,at,1,cells);
        assertEquals(dev.litmus.airship.core.entity.ShipAttachmentState.WORLD,exit.state());
        assertFalse(m.supported());
        assertNull(m.advance(deck,shifted,shifted.toWorld(exit.feet()),1,cells));
    }
}
