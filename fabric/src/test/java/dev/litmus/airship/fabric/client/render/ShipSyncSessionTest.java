package dev.litmus.airship.fabric.client.render;

import static org.junit.jupiter.api.Assertions.*;

import dev.litmus.airship.fabric.sync.*;
import dev.litmus.airship.fabric.sync.ShipSyncCodec.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;
import java.util.UUID;

class ShipSyncSessionTest {
    final UUID id = UUID.randomUUID();
    final UUID other = UUID.randomUUID();

    private Sample sample(long n) {
        return new Sample(n, n, 0, 0, 0);
    }

    @Test
    void orderingAndGaps() {
        var track = new SyncTrack(id, sample(5));
        assertFalse(track.offer(new Pose(other, sample(6))));
        assertFalse(track.offer(new Pose(id, sample(5))));
        assertTrue(track.offer(new Pose(id, sample(6))));
        assertFalse(track.offer(new Pose(id, sample(6))));
        track.tick();
        assertEquals(5.5, track.frame(.5).wx());
        track.tick();
        assertEquals(6, track.frame(.5).wx());
        assertTrue(track.offer(new Pose(id, sample(7))));
        assertTrue(track.offer(new Pose(id, sample(9))));
        assertFalse(track.offer(new Pose(id, sample(8))));
        track.tick();
        assertEquals(9, track.frame(0).wx());
        assertEquals(1, track.gaps());
    }

    @Test
    void scene() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        byte[] cells = new byte[256];
        cells[0] = 3;
        cells[7 * 16 + 8] = 1;
        cells[8 * 16 + 7] = 2;
        var data = ShipSyncSession.store(new Start(id, sample(0), new DeckSnapshot(cells)));
        assertEquals(4, data.drainDirty().size());
        for (int i = 0; i < 256; i++)
            assertSame(DeckPalette.state(cells[i]), data.read(id, i%16-8, 0, i/16-8).orElseThrow());
        assertSame(Blocks.AIR.defaultBlockState(), data.read(id, 0, 1, 0).orElseThrow());
        assertTrue(data.read(id, 16, 0, 0).isEmpty());
    }

    @Test
    void staleWork() {
        Object world = new Object(), connection = new Object();
        assertTrue(ShipSyncSession.matches(connection, world, connection, world));
        assertFalse(ShipSyncSession.matches(connection, world, connection, new Object()));
        assertFalse(ShipSyncSession.matches(connection, world, new Object(), world));
        assertFalse(ShipSyncSession.matches(connection, null, connection, null));
    }

    @Test
    void lifecycle() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        if (!com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread())
            com.mojang.blaze3d.systems.RenderSystem.initRenderThread();
        var session = new ShipSyncSession();
        var deck = new DeckSnapshot(new byte[256]);
        var start = new Start(id, sample(0), deck);
        session.accept(new Pose(id, sample(1)));
        assertNull(session.activeId());
        session.accept(start);
        session.accept(new Start(id, sample(9), deck));
        session.accept(new Stop(other));
        var huge = new Sample(1, Double.MAX_VALUE, 0, 0, 0);
        session.accept(new Pose(id, huge));
        session.accept(new Start(other, huge, deck));
        assertEquals(id, session.activeId());
        assertEquals(2, session.rejections());
        session.reload();
        session.accept(new Start(other, sample(1), deck));
        assertEquals(other, session.activeId());
        session.accept(new Stop(other));
        session.accept(new Stop(other));
        assertNull(session.activeId());
        Object connection = new Object(), level = new Object();
        Runnable delayed = () -> {
            if (ShipSyncSession.matches(connection, level, connection, new Object())) session.accept(start);
        };
        delayed.run();
        assertNull(session.activeId());
    }
}
