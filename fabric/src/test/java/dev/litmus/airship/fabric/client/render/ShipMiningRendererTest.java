package dev.litmus.airship.fabric.client.render;

import dev.litmus.airship.fabric.sync.MiningUpdate;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShipMiningRendererTest {
    private final UUID id = UUID.randomUUID();

    @Test void targetChangesCancellationAndTimeoutArePerMiner() {
        var overlay = new ShipMiningRenderer();
        overlay.accept(new MiningUpdate(id,1,10,4,2));
        overlay.accept(new MiningUpdate(id,1,11,4,7));
        assertEquals(Map.of(4,7),overlay.stages());
        overlay.accept(new MiningUpdate(id,1,11,5,0));
        assertEquals(Map.of(4,2,5,0),overlay.stages());
        overlay.accept(new MiningUpdate(id,1,10,4,-1));
        assertEquals(Map.of(5,0),overlay.stages());
        for (int i=0;i<5;i++) overlay.tick();
        assertTrue(overlay.stages().isEmpty());
    }

    @Test void wireBounds() {
        var buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            var progress = new MiningUpdate(id,5,12,1023,9);
            progress.write(buf);
            assertEquals(progress,MiningUpdate.read(buf));
            assertNull(MiningUpdate.read(buf));
            buf.clear();
            progress.write(buf);
            buf.setByte(30,10);
            assertNull(MiningUpdate.read(buf));
        } finally {
            buf.release();
        }
    }
}
