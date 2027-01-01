package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.sync.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class ShipTargetTest {
    @BeforeAll static void init() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test void rotatedRayChoosesNearestFaceAndRespectsReach() {
        var pose = new ShipPose(10,60,-10,Math.PI/2);
        int index = ShipImage.index(2,1,0);
        var eye = new Vec3(9.5,61.5,-9.5);
        var look = new Vec3(0,0,1);
        ShipTarget.Cells blocks = i -> DeckPalette.state(i==index || i==index+1 ? 0 : 4);
        assertNull(ShipTarget.pick(pose,eye,look,1,blocks));
        var hit = ShipTarget.pick(pose,eye,look,4.5,blocks);
        assertEquals(index,hit.index());
        assertEquals(Direction.WEST,hit.face());
        assertEquals(index-1,hit.adjacent());
        assertEquals(1.5,hit.distance(),1e-6);
    }

    @Test void malformedPacketsAreRejected() {
        var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            var request = new EditRequest(java.util.UUID.randomUUID(),2,512,Direction.UP,true);
            request.write(buf);
            assertEquals(request,EditRequest.read(buf));
            assertNull(EditRequest.read(buf));
            buf.clear();
            request.write(buf);
            buf.setByte(26,6);
            assertNull(EditRequest.read(buf));
        } finally { buf.release(); }
    }

    @Test void volumeEdgesDoNotWrap() {
        for (var face : Direction.values()) {
            int edge = face.getAxisDirection()==Direction.AxisDirection.POSITIVE ? 1023 : 0;
            assertEquals(-1,new ShipTarget(edge,face,1).adjacent());
        }
    }
}
