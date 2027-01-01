package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.entity.*;
import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.entity.ShipCollisionService;
import dev.litmus.airship.fabric.sync.ShipImage;
import net.minecraft.SharedConstants;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static dev.litmus.airship.core.entity.ShipAttachmentState.*;

class CabinCollisionTest {
    private final ShipCollisionService cabin = new ShipCollisionService(
            (x,y,z) -> CabinFixture.state(ShipImage.index(x,y,z)), .3, 1.8, .6);
    private static final double EPS = 1e-7;

    @BeforeAll static void init() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private ShipAttachment standing(double x, double z) {
        return new ShipAttachment(SUPPORTED, new LocalPos(x,1,z));
    }

    private ShipAttachment walk(ShipAttachment a, double dz, double degrees) {
        var pose = new ShipPose(23, 64, -8, Math.toRadians(degrees));
        var world = pose.toWorld(new LocalVec(0,-.08,dz));
        return cabin.move(a,pose.toLocal(world)).attachment();
    }

    @Test void doorWallAndRoof() {
        for (double yaw : new double[]{0,45}) {
            var a = standing(.5,1);
            for (int i=0; i<32; i++) a = walk(a,.2,yaw);
            assertEquals(5.7,a.feet().z(),EPS);
            assertEquals(SUPPORTED,a.state());
            var jump = cabin.move(a,new LocalVec(0,.42,0));
            assertEquals(1.2,jump.attachment().feet().y(),EPS);
            assertTrue(jump.ceiling());
            assertEquals(SHIP_AIRBORNE,jump.attachment().state());
            assertEquals(1.7,walk(standing(1.5,1),1.5,yaw).feet().z(),EPS);
        }
    }

    @Test void stairsAndDescentDuringRotation() {
        var a = standing(-4.5,.5);
        for (int i=0; i<16; i++) {
            a = walk(a,.2,37+i);
            assertEquals(SUPPORTED,a.state());
        }
        assertEquals(3,a.feet().y(),EPS);
        assertTrue(cabin.supports(a.feet()));
        for (int i=0; i<16; i++) {
            a = walk(a,-.2,53+i);
            for (int t=0; t<5 && a.state()!=SUPPORTED; t++) a = walk(a,0,53+i);
        }
        assertEquals(1,a.feet().y(),EPS);
        assertEquals(.5,a.feet().z(),EPS);
    }

    @Test void tallFenceBlocksJumpAndGroundedStep() {
        var jumping = new ShipAttachment(SHIP_AIRBORNE,new LocalPos(4.5,2.25,-3.5));
        for (var a : new ShipAttachment[]{standing(4.5,-3.5),jumping}) {
            var hit = cabin.move(a,new LocalVec(.1,0,1.5));
            assertTrue(hit.blockZ());
            assertEquals(4.6,hit.attachment().feet().x(),EPS);
            assertEquals(-2.925,hit.attachment().feet().z(),EPS);
        }
    }

    @Test void missingSupportAndEdgeRelease() {
        var empty = new ShipCollisionService((x,y,z) -> net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                .3,1.8,.6);
        assertEquals(WORLD,empty.move(standing(0,0),new LocalVec(0,-.08,0)).attachment().state());
        assertEquals(WORLD,walk(standing(0,7.9),.5,45).state());
    }

    @Test void landOnRoofAndStairsWithoutBoardingThroughWalls() {
        var pose = new ShipPose(7,60,9,Math.PI/4);
        for (var p : new LocalPos[]{new LocalPos(.5,4,4),new LocalPos(-4.5,1.5,1.1)}) {
            var hit = cabin.board(pose,pose.toWorld(p),65);
            assertNotNull(hit);
            assertEquals(p.y(),hit.feet().y(),EPS);
        }
        assertNull(cabin.board(pose,pose.toWorld(new LocalPos(1.5,1,2.5)),61.2));
        assertNull(cabin.board(pose,pose.toWorld(new LocalPos(0,.9,0)),60.5));
    }

    @Test void serverRecognizesAlreadyClimbedStep() {
        var a = standing(-4.5,.65);
        var step = cabin.move(a,new LocalVec(0,.5,.2)).attachment();
        assertEquals(1.5,step.feet().y(),EPS);
        assertEquals(SUPPORTED,step.state());
    }

    @Test void lowRoofPreventsStep() {
        var low = new ShipCollisionService((x,y,z) -> y == 3
                ? net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()
                : CabinFixture.state(ShipImage.index(x,y,z)), .3,1.8,.6);
        var hit = low.move(standing(-4.5,.65),new LocalVec(0,-.08,.2));
        assertTrue(hit.blockZ());
        assertEquals(1,hit.attachment().feet().y(),EPS);
        assertEquals(.7,hit.attachment().feet().z(),EPS);
    }

    @Test void editedFloorUsesActualTopFaces() {
        var pose = new ShipPose(0,0,0,.6);
        var end = pose.toWorld(new LocalPos(.5,0,.5));
        for (var half : new SlabType[]{SlabType.BOTTOM,SlabType.TOP}) {
            var slab = Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,half);
            var deck = new ShipCollisionService((x,y,z)->y==0 ? slab : Blocks.AIR.defaultBlockState(),.3,1.8,.6);
            var hit = deck.board(pose,end,2);
            assertEquals(half==SlabType.BOTTOM ? .5 : 1,hit.feet().y(),EPS);
            assertEquals(SUPPORTED,deck.move(hit,new LocalVec(0,-.08,0)).attachment().state());
        }
        var light = new ShipCollisionService((x,y,z)->Blocks.TORCH.defaultBlockState(),.3,1.8,.6);
        assertNull(light.board(pose,end,5));
        var fence = new ShipCollisionService((x,y,z)->y==3 ? Blocks.OAK_FENCE.defaultBlockState()
                : Blocks.AIR.defaultBlockState(),.3,1.8,.6);
        assertEquals(4.5,fence.board(pose,pose.toWorld(new LocalPos(.5,4.5,.5)),5).feet().y(),EPS);
    }
}
