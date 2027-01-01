package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.fabric.sync.ShipImage;
import dev.litmus.airship.fabric.sync.ShipSyncCodec.*;
import dev.litmus.airship.fabric.sync.ShipUpdateCodec.Packet;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PoseControlTest {
    final ShipImage deck = new ShipImage(new byte[1024]);
    final SyncRun<String> run = new SyncRun<>(new Sample(0,10,70,20,0));

    @Test void pauseKeepsViewersAndResumeIsContinuous() {
        List<Packet> sent = new ArrayList<>();
        run.watch("test", sent::add);
        run.tick(deck);
        run.run();
        for (int i=0;i<90;i++) run.tick(deck);
        assertThrows(IllegalStateException.class, () -> run.yaw(45));
        run.pause();
        run.tick(deck);
        assertEquals(new Sample(91,14,70,24,Math.PI/2),run.sample());
        assertEquals(run.sample(),((Pose)sent.get(91)).sample());
        var cells = new byte[1024];
        cells[1] = 1;
        run.tick(new ShipImage(cells));
        assertEquals(93,sent.size());
        assertEquals(91,run.sample().tick());
        run.run();
        run.tick(deck);
        assertEquals(Math.toRadians(91),run.sample().yaw(),1e-12);
        assertEquals(24+4*Math.sin(Math.PI/180),run.sample().z(),1e-12);
    }

    @Test void turnAcrossWrapThenStopAndResume() {
        run.yaw(-2);
        assertThrows(IllegalStateException.class,run::run);
        run.tick(deck);
        assertEquals(-Math.PI/180,run.sample().yaw(),1e-12);
        run.tick(deck);
        run.tick(deck);
        var stop = run.sample();
        assertEquals(3,stop.tick());
        assertEquals(-Math.PI/90,stop.yaw(),1e-12);
        run.tick(deck);
        assertSame(stop,run.sample());
        run.yaw(45);
        for(int i=0;i<48;i++) run.tick(deck);
        assertEquals(Math.PI/4,run.sample().yaw(),1e-12);
        assertEquals(10,run.sample().x());
        assertEquals(20,run.sample().z());
        run.run();
        run.tick(deck);
        assertTrue(Math.hypot(run.sample().x()-10,run.sample().z()-20)<.07);
        assertEquals(Math.toRadians(46),run.sample().yaw(),1e-12);
    }
}
