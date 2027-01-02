package dev.litmus.airship.fabric.entity;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.sync.DeckPalette;
import dev.litmus.airship.fabric.sync.ProbeMotion;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static dev.litmus.airship.core.entity.ShipAttachmentState.*;

class ShipPlayerMovementTest {
    @Test void onlySealedCabinsExcludeOverlappingWorldLiquid() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        ShipCollisionService.BlocksAt cabin = (x,y,z) ->
                x==0 && z==0 && (y==1 || y==2) ? air : stone;
        var point = new LocalPos(.5,1,.5);
        assertTrue(ShipPlayerMovement.sealed(cabin,point));
        assertFalse(ShipPlayerMovement.sealed(cabin,new LocalPos(.5,4,.5)));
        assertFalse(ShipPlayerMovement.sealed((x,y,z) -> x==0 && z==0 && y==0
                ? air : cabin.get(x,y,z),point));
        assertFalse(ShipPlayerMovement.sealed((x,y,z) -> air,point));
    }

    @Test void waterDepthUsesStackedFluidAndClipsToTheSlot() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        ShipCollisionService.BlocksAt blocks = (x,y,z) -> (y<3 ? net.minecraft.world.level.block.Blocks.WATER
                : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState();
        assertEquals(1+8.0/9,ShipPlayerMovement.depth(blocks,new LocalPos(0,1,0),2,net.minecraft.world.level.material.Fluids.WATER),1e-6);
        assertEquals(0,ShipPlayerMovement.depth(blocks,new LocalPos(8,1,0),2,net.minecraft.world.level.material.Fluids.WATER));
    }
    @Test void crouchChecksTheProposedFootprintAcrossTurnsAndOpenings() {
        var deck = new ShipCollisionService((x,y,z) ->
                DeckPalette.state(y==0 && (x!=2 || z!=2) ? 0 : 4),.3,1.5,.6);
        for (int angle : new int[]{0,45,90,175}) {
            var pose = new ShipPose(5,70,-12,Math.toRadians(angle));
            var feet = new LocalPos(8.23,1,1);
            var along = pose.toWorld(new LocalVec(0,0,.08));
            var across = pose.toWorld(new LocalVec(.08,0,0));
            assertTrue(ShipPlayerMovement.sneakSupport(deck,pose,feet,along.x(),along.z()));
            assertFalse(ShipPlayerMovement.sneakSupport(deck,pose,feet,across.x(),across.z()));
            assertFalse(ShipPlayerMovement.sneakSupport(deck,pose,new LocalPos(2.23,1,2.5),
                    across.x(),across.z()));
            assertTrue(ShipPlayerMovement.sneakSupport(deck,pose,new LocalPos(0,1,0),
                    across.x(),across.z()));
        }
    }
    @org.junit.jupiter.api.BeforeAll static void init() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }
    @Test void rotateWalkJumpAndLeave() {
        var movement = new ShipPlayerMovement();
        var deck = new ShipCollisionService((x,y,z) -> DeckPalette.state(y == 0 ? 0 : 4), .3, 1.8, .6);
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
            var motion = ShipPlayerMovement.motion(previous,next,ProbeMotion.ORBIT);
            assertEquals(Math.PI/180, motion.angularVelocity(),1e-12);
            assertEquals(4 * Math.PI/180 * next.cosYaw(), motion.linearVelocity().x(),1e-12);
            assertEquals(4 * Math.PI/180 * next.sinYaw(), motion.linearVelocity().z(),1e-12);
        }
        assertEquals(0,ShipPlayerMovement.motion(next,next,ProbeMotion.STILL).angularVelocity());
        assertEquals(.125,ShipPlayerMovement.motion(next,next,ProbeMotion.EAST).linearVelocity().x());
        assertEquals(-.125,ShipPlayerMovement.motion(next,next,ProbeMotion.WEST).linearVelocity().x());
        var spin = ShipPlayerMovement.motion(pose,next,ProbeMotion.LEFT);
        assertEquals(-Math.PI/180,spin.angularVelocity());
        assertEquals(0,Math.hypot(spin.linearVelocity().x(),spin.linearVelocity().z()));
    }

    @Test void translatingAndRotatingWallClipsOnlyTheLocalNormal() {
        var deck = new ShipCollisionService((x,y,z) -> DeckPalette.state(y == 0 || z == 2 ? 0 : 4),
                .3,1.8,.6);
        var movement = new ShipPlayerMovement();
        var pose = new ShipPose(0,70,0,0);
        var end = pose.toWorld(new LocalPos(0,1,1.5));
        movement.advance(deck,pose,end,72);
        for (int tick=1; tick<=90; tick++) {
            pose = new ShipPose(tick*.03,70,0,Math.toRadians(tick));
            var delta = pose.toWorld(new LocalVec(.04,-.08,.2));
            var target = new WorldPos(end.x()+delta.x(),end.y()+delta.y(),end.z()+delta.z());
            var a = movement.advance(deck,pose,target,end.y());
            assertEquals(SUPPORTED,a.state());
            assertEquals(1.7,a.feet().z(),1e-7);
            assertEquals(.04*tick,a.feet().x(),1e-7);
            end = pose.toWorld(a.feet());
        }
    }

    @Test void turnOnlyWhileAttachedAndKeepMouseInputImmediate() {
        var movement = new ShipPlayerMovement();
        var deck = new ShipCollisionService((x,y,z) -> DeckPalette.state(y == 0 ? 0 : 4), .3,1.8,.6);
        var pose = new ShipPose(0,0,0,0);
        assertEquals(0, movement.beginTurn(90,false));
        movement.advance(deck,pose,new WorldPos(7,1,0),2);
        assertEquals(30, movement.frameYaw(30,.5f));
        float yaw = 30 + movement.beginTurn(10,false);
        yaw += 3; // mouse movement between frames
        assertEquals(33, movement.frameYaw(yaw,0));
        assertEquals(38, movement.frameYaw(yaw,.5f));
        assertEquals(43, movement.frameYaw(yaw,1));
        movement.advance(deck,pose,new WorldPos(7,1.42,0),1);
        yaw += movement.beginTurn(-8,true);
        assertEquals(35, movement.frameYaw(yaw,0));
        assertEquals(35, movement.frameYaw(yaw,1));
        movement.advance(deck,pose,new WorldPos(8.6,1.5,0),1.42);
        assertEquals(0, movement.beginTurn(12,false));
        assertEquals(35, movement.frameYaw(yaw,.5f));
    }
}
