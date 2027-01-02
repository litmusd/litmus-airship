package dev.litmus.airship.fabric.sync;

import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SpawnerViewTest {
    @Test void boundedPreviewWithoutEntityTags() {
        var view = new SpawnerView(UUID.randomUUID(),1023,"minecraft:cow",true);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            view.write(buf);
            assertEquals(view,SpawnerView.read(buf));
            assertNull(SpawnerView.read(buf));
            buf.clear(); view.write(buf); buf.writeByte(1);
            assertNull(SpawnerView.read(buf));
            buf.clear(); view.write(buf); buf.setShort(16,1024);
            assertNull(SpawnerView.read(buf));
            buf.clear(); view.write(buf); buf.setByte(18,2);
            assertNull(SpawnerView.read(buf));
        } finally { buf.release(); }
    }
}
