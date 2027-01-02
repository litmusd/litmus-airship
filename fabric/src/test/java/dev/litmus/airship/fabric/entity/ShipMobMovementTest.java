package dev.litmus.airship.fabric.entity;

import dev.litmus.airship.core.math.*;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class ShipMobMovementTest {
    @BeforeAll static void boot() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test void cowFootprintFollowsQuarterTurnAndStopsAtPen() {
        var deck = new ShipCollisionService((x,y,z) -> (y==0 || x==3 ? Blocks.STONE : Blocks.AIR)
                .defaultBlockState(),.45,1.4,.6);
        var movement = new ShipPlayerMovement();
        var pos = new WorldPos(2,1,.5);
        var start = new ShipPose(0,0,0,0);
        var end = new ShipPose(0,0,0,Math.PI/2);
        assertNotNull(movement.advance(deck,start,pos,1.1));
        assertNotNull(movement.advance(deck,end,pos,1));
        assertEquals(-.5,movement.projected().x(),1e-6);
        assertEquals(2,movement.projected().z(),1e-6);
        movement.advance(deck,end,new WorldPos(-.5,1,3),1);
        assertEquals(2.55,movement.projected().z(),1e-6);
        assertEquals(-90,ShipMobMovement.turn(start,end),1e-5);
        assertEquals(-2,ShipMobMovement.turn(new ShipPose(0,0,0,Math.toRadians(179)),
                new ShipPose(0,0,0,Math.toRadians(-179))),1e-5);
    }
}
