package dev.litmus.airship.fabric.client.render;

import static org.junit.jupiter.api.Assertions.*;

import dev.litmus.airship.fabric.sync.*;
import dev.litmus.airship.fabric.sync.ShipSyncCodec.*;
import dev.litmus.airship.fabric.sync.ShipUpdateCodec.Bootstrap;
import dev.litmus.airship.fabric.sync.ShipUpdateCodec.Delta;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;
import java.util.UUID;

class ShipSyncSessionTest {
    final UUID id = UUID.randomUUID();
    final UUID other = UUID.randomUUID();

    @Test void nearerWorldHitKeepsVanillaInput() {
        var eye = net.minecraft.world.phys.Vec3.ZERO;
        var wall = new net.minecraft.world.phys.BlockHitResult(eye.add(0,0,2),
                net.minecraft.core.Direction.NORTH,net.minecraft.core.BlockPos.ZERO,false);
        var near = new ShipTarget(1,net.minecraft.core.Direction.UP,1);
        assertSame(near,ShipSyncSession.nearest(eye,wall,near));
        assertNull(ShipSyncSession.nearest(eye,wall,new ShipTarget(1,near.face(),2)));
        assertNull(ShipSyncSession.nearest(eye,wall,new ShipTarget(1,near.face(),3)));
        assertNull(ShipSyncSession.nearest(eye,wall,null));
    }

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
        net.minecraft.server.Bootstrap.bootStrap();
        byte[] cells = new byte[1024];
        java.util.Arrays.fill(cells, 256, 1024, (byte) 4);
        cells[0] = 3;
        cells[7 * 16 + 8] = 1;
        cells[8 * 16 + 7] = 2;
        var data = ShipSyncSession.store(new Bootstrap(id, sample(0), 0, new ShipImage(cells)));
        assertEquals(4, data.drainDirty().size());
        for (int i = 0; i < 256; i++)
            assertSame(DeckPalette.state(cells[i]), data.read(id, i%16-8, 0, i/16-8).orElseThrow());
        assertSame(Blocks.AIR.defaultBlockState(), data.read(id, 0, 1, 0).orElseThrow());
        assertTrue(data.read(id, 16, 0, 0).isEmpty());
        data.edit(id, -1, 0, 4, DeckPalette.state(5));
        assertEquals(2, data.drainDirty().size());
        data.edit(id, -1, 0, -1, DeckPalette.state(5));
        assertEquals(4, data.drainDirty().size());
        for (int x = -8; x < 0; x++)
            for (int z = -8; z < 0; z++) data.edit(id, x, 0, z, DeckPalette.state(4));
        assertSame(DeckPalette.state(4), data.read(id, -1, 0, -1).orElseThrow());
        data.edit(id, -1, 0, -1, DeckPalette.state(5));
        assertSame(DeckPalette.state(5), data.read(id, -1, 0, -1).orElseThrow());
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
        net.minecraft.server.Bootstrap.bootStrap();
        if (!com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread())
            com.mojang.blaze3d.systems.RenderSystem.initRenderThread();
        var session = new ShipSyncSession();
        var deck = new ShipImage(new byte[1024]);
        var start = new Bootstrap(id, sample(0), 0, deck);
        session.accept(new Pose(id, sample(1)));
        assertNull(session.activeId());
        session.accept(start);
        session.accept(new Bootstrap(id, sample(9), 0, deck));
        session.accept(new Stop(other));
        var huge = new Sample(1, Double.MAX_VALUE, 0, 0, 0);
        session.accept(new Pose(id, huge));
        session.accept(new Bootstrap(other, huge, 0, deck));
        assertEquals(id, session.activeId());
        assertEquals(1, session.rejections());
        var edits = List.of(new ShipImage.Edit(512, 5));
        session.accept(new Delta(other, 0, 1, edits));
        assertEquals(0, session.revision());
        session.accept(new Delta(id, 0, 1, edits));
        session.accept(new Delta(id, 0, 1, edits));
        session.accept(start);
        assertEquals(1, session.revision());
        session.accept(new Delta(id, 2, 3, edits));
        assertNull(session.activeId());
        session.accept(new Delta(id, 1, 2, edits));
        assertNull(session.activeId());
        session.accept(start);
        session.reload();
        session.accept(new Bootstrap(other, sample(1), 0, deck));
        assertEquals(id, session.activeId());
        session.accept(new Bootstrap(id, huge, 0, deck));
        assertNull(session.activeId());
        session.accept(new Bootstrap(other, sample(1), 0, deck));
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

    @Test void headingTracksTheRenderedArcAndSnapsOnlyOnGaps() {
        var track = new SyncTrack(id, new Sample(0,0,0,0,Math.toRadians(179)));
        assertEquals(0, track.turnDegrees());
        track.offer(new Pose(id,new Sample(1,0,0,0,Math.toRadians(-179))));
        track.tick();
        assertEquals(2, track.turnDegrees(), 1e-5);
        assertFalse(track.snapped());
        assertEquals(180, Math.abs(Math.toDegrees(track.frame(.5).yaw())), 1e-5);
        track.tick();
        assertEquals(0, track.turnDegrees());
        track.offer(new Pose(id,new Sample(2,0,0,0,Math.toRadians(179))));
        track.offer(new Pose(id,new Sample(3,0,0,0,Math.toRadians(175))));
        track.tick();
        assertEquals(-6, track.turnDegrees(), 1e-5);
        assertTrue(track.snapped());
        assertEquals(175, Math.toDegrees(track.frame(0).yaw()), 1e-5);
        track.tick();
        assertFalse(track.snapped());
        assertEquals(0, track.turnDegrees());
    }

    @Test void fullOrbitKeepsRelativeHeading() {
        var track = new SyncTrack(id, sample(0));
        float heading = 20;
        for (int i=1; i<=360; i++) {
            track.offer(new Pose(id,new Sample(i,0,0,0,Math.toRadians(i))));
            track.tick();
            heading += track.turnDegrees();
            assertEquals(20+i,heading,1e-4);
        }
    }

    @Test void motionFollowsLastPairBeforeCoalescing() {
        var track = new SyncTrack(id,sample(0));
        track.offer(new Pose(id,sample(1)));
        track.tick();
        assertEquals(ProbeMotion.ORBIT,track.motion());
        track.tick();
        assertEquals(ProbeMotion.ORBIT,track.motion());
        track.offer(new Pose(id,new Sample(2,1,0,0,-.01)));
        track.tick();
        assertEquals(ProbeMotion.LEFT,track.motion());
        track.offer(new Pose(id,new Sample(3,1,0,0,-.02)));
        track.offer(new Pose(id,new Sample(4,1,0,0,-.02)));
        track.tick();
        assertEquals(ProbeMotion.STILL,track.motion());
        assertTrue(track.snapped());
    }
}
