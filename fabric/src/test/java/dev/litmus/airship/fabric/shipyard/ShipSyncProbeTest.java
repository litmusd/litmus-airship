package dev.litmus.airship.fabric.shipyard;

import static org.junit.jupiter.api.Assertions.*;

import dev.litmus.airship.fabric.sync.*;
import dev.litmus.airship.fabric.sync.ShipSyncCodec.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ShipSyncProbeTest {
    @Test
    void orbit() {
        var origin = new Sample(0, -10, 72, 30, 0);
        var run = new SyncRun<String>(origin, new DeckSnapshot(new byte[256]));
        List<Message> sent = new ArrayList<>();
        run.watch("first", sent::add);
        run.tick();
        assertEquals(1, sent.size());
        run.run();
        var previous = origin;
        for (int i = 1; i <= 360; i++) {
            run.tick();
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
                List<Message> late = new ArrayList<>();
                run.watch("second", late::add);
                run.watch("second", late::add);
                assertEquals(1, late.size());
                assertEquals(s, ((Start) late.get(0)).sample());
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
        var run = new SyncRun<String>(new Sample(0, 0, 0, 0, 0), new DeckSnapshot(new byte[256]));
        List<Message> sent = new ArrayList<>();
        run.watch("viewer", sent::add);
        run.disconnect("viewer");
        run.run();
        run.tick();
        assertEquals(1, sent.size());
        run.watch("viewer", sent::add);
        assertEquals(1, ((Start) sent.get(1)).sample().tick());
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
