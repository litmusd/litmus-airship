package dev.litmus.airship.fabric.sync;

import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LidUpdateTest {
    @Test void onlyLocalLidStateTravels() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var lid = new LidUpdate(UUID.randomUUID(),1023,true);
            lid.write(buf);
            assertEquals(19,buf.readableBytes());
            assertEquals(lid,LidUpdate.read(buf));
            assertNull(LidUpdate.read(buf));
            buf.clear(); lid.write(buf);
            buf.setByte(18,2);
            assertNull(LidUpdate.read(buf));
            buf.clear(); lid.write(buf);
            buf.setShort(16,1024);
            assertNull(LidUpdate.read(buf));
        } finally {
            buf.release();
        }
    }
}
