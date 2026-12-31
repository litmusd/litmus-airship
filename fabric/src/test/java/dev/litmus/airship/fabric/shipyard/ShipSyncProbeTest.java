package dev.litmus.airship.fabric.shipyard;

import static org.junit.jupiter.api.Assertions.*;

import dev.litmus.airship.fabric.sync.*;
import dev.litmus.airship.fabric.sync.ShipSyncCodec.*;
import java.util.*;
import dev.litmus.airship.fabric.sync.ShipUpdateCodec.*;
import org.junit.jupiter.api.Test;

class ShipSyncProbeTest {
    final ShipImage image = new ShipImage(new byte[1024]);
    @Test void movementOnlyForVisibleViewers() {
        var run = new SyncRun<String>(new Sample(0, 0, 0, 0, 0));
        run.watch("pilot", packet -> true);
        assertFalse(run.visible("pilot"));
        run.tick(image);
        assertTrue(run.visible("pilot"));
        assertSame(image,run.image());
        run.run();
        run.tick(image);
        assertEquals(1,run.sample().tick());
        run.resync("pilot");
        assertFalse(run.visible("pilot"));
        run.tick(image);
        assertTrue(run.visible("pilot"));
        run.stop();
        assertFalse(run.visible("pilot"));
    }

    @Test void closedTransportDoesNotCountDelivery() {
        var run = new SyncRun<String>(new Sample(0, 0, 0, 0, 0));
        run.watch("gone", packet -> false);
        run.tick(image);
        assertTrue(run.status().contains("snapshots=0"));
        assertTrue(run.status().contains("visible=false"));
    }

    @Test void deferredEntryNeedsVisibleRangeAtSettlement() {
        double[] d = {64};
        var run = new SyncRun<String>(new Sample(0, 0, 0, 0, 0), (v, p) -> d[0] * d[0]);
        run.tick(image);
        List<Packet> sent = new ArrayList<>();
        run.watch("viewer", sent::add);
        run.hold("moving");
        d[0] = 79;
        run.tick(image);
        assertTrue(sent.isEmpty());
    }

    @Test void visibility() {
        double[] distance = {65};
        var run = new SyncRun<String>(new Sample(0, 0, 0, 0, 0),
                (v, pose) -> distance[0] * distance[0]);
        List<Packet> sent = new ArrayList<>();
        run.watch("viewer", sent::add);
        run.tick(image);
        assertTrue(sent.isEmpty());
        distance[0] = 64;
        run.tick(image);
        assertEquals(1, sent.size());
        distance[0] = 79.999;
        run.resync("viewer");
        run.tick(image);
        assertEquals(3, sent.size());
        distance[0] = 80;
        run.tick(image);
        assertInstanceOf(Stop.class, sent.get(3));
        run.run();
        distance[0] = 65;
        byte[] cells = new byte[1024];
        cells[0] = 5;
        run.tick(new ShipImage(cells));
        assertEquals(4, sent.size());
        distance[0] = 64;
        run.tick(new ShipImage(cells));
        assertEquals(1, ((Bootstrap) sent.get(4)).revision());
        assertEquals(5, sent.size());
        run.remove("viewer");
        run.tick(image);
        assertEquals(6, sent.size());
    }

    @Test void settlement() {
        var run = new SyncRun<String>(new Sample(0, 0, 0, 0, 0));
        assertThrows(IllegalStateException.class, () -> run.hold("moving at cell"));
        List<Packet> first = new ArrayList<>(), second = new ArrayList<>();
        run.watch("first", first::add);
        run.tick(image);
        run.run();
        run.watch("second", second::add);
        for (int i = 0; i < 20; i++) run.hold("moving at cell");
        assertTrue(second.isEmpty());
        assertEquals(21, first.size());
        byte[] cells = new byte[1024];
        cells[1] = 10; cells[2] = 11; cells[3] = 5;
        run.tick(new ShipImage(cells));
        assertEquals(3, ((Delta) first.get(21)).edits().size());
        assertEquals(1, ((Bootstrap) second.get(0)).revision());
        for (int i = 0; i < 20; i++) run.hold("moving at cell");
        assertThrows(IllegalStateException.class, () -> run.hold("moving at cell"));
    }

    @Test void stationaryAndResync() {
        var run = new SyncRun<String>(new Sample(0, 0, 0, 0, 0));
        byte[] cells = new byte[1024];
        run.tick(image);
        cells[9] = 5;
        run.tick(new ShipImage(cells));
        List<Packet> first = new ArrayList<>(), second = new ArrayList<>();
        run.watch("first", first::add);
        run.tick(new ShipImage(cells));
        assertEquals(1, ((Bootstrap) first.get(0)).revision());
        run.watch("second", second::add);
        run.tick(image);
        assertEquals(2, ((Delta) first.get(1)).next());
        assertEquals(2, ((Bootstrap) second.get(0)).revision());
        run.resync("first");
        run.tick(image);
        assertInstanceOf(Stop.class, first.get(2));
        assertEquals(2, ((Bootstrap) first.get(3)).revision());
        assertEquals(1, second.size());
    }

    @Test
    void orbit() {
        var origin = new Sample(0, -10, 72, 30, 0);
        var run = new SyncRun<String>(origin);
        List<Packet> sent = new ArrayList<>();
        run.watch("first", sent::add);
        run.tick(image);
        assertEquals(1, sent.size());
        run.run();
        List<Packet> late = new ArrayList<>();
        var previous = origin;
        for (int i = 1; i <= 360; i++) {
            run.tick(image);
            var s = ((Pose) sent.get(i)).sample();
            double turn = Math.IEEEremainder(s.yaw() - previous.yaw(), 2 * Math.PI);
            assertEquals(Math.PI / 180, turn, 1e-14);
            assertTrue(Math.hypot(s.x() - previous.x(), s.z() - previous.z())
                    + Math.sqrt(128) * Math.abs(turn) < 0.268);
            previous = s;
            assertEquals(i, s.tick());
            assertEquals(72, s.y());
            if (i == 90) {
                assertEquals(-6, s.x(), 1e-12);
                assertEquals(34, s.z(), 1e-12);
                assertEquals(Math.PI / 2, s.yaw());

                run.watch("second", late::add);
                run.watch("second", late::add);
                assertTrue(late.isEmpty());
            }
            if (i == 91) {
                assertEquals(s, ((Bootstrap) late.get(0)).sample());
                run.remove("second");
                assertInstanceOf(Stop.class, late.get(1));
            }
        }
        assertEquals(new Sample(360, -10, 72, 30, 0), ((Pose) sent.get(360)).sample());
        run.stop();
        assertEquals(new Stop(sent.get(0).id()), sent.get(361));
    }

    @Test
    void disconnectIsSilentAndMotionContinues() {
        var run = new SyncRun<String>(new Sample(0, 0, 0, 0, 0));
        List<Packet> sent = new ArrayList<>();
        run.watch("viewer", sent::add);
        run.tick(image);
        run.disconnect("viewer");
        run.run();
        run.tick(image);
        assertEquals(1, sent.size());
        run.watch("viewer", sent::add);
        run.tick(image);
        assertEquals(2, ((Bootstrap) sent.get(1)).sample().tick());
        run.stop();
        run.stop();
        assertEquals(3, sent.size());
    }

    @Test
    void fixture() {
        assertEquals(DeckSnapshot.RED, SyncDeckFixture.color(-8, -8));
        assertEquals(DeckSnapshot.YELLOW, SyncDeckFixture.color(0, 6));
        assertEquals(DeckSnapshot.YELLOW, SyncDeckFixture.color(-3, 3));
        assertEquals(DeckSnapshot.STONE, SyncDeckFixture.color(3, -3));
    }
}
