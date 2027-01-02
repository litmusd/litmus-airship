package dev.litmus.airship.fabric.sync;

import io.netty.buffer.Unpooled;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShipTextTest {
    @Test void onlyFourBoundedLinesAndLocalIndex() {
        var text = new ShipText(UUID.randomUUID(),1023,true,List.of("dock","帆船","",""));
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            text.write(buf);
            assertEquals(text,ShipText.read(buf));
            assertNull(ShipText.read(buf));
            buf.clear(); text.write(buf); buf.writeByte(1);
            assertNull(ShipText.read(buf));
            buf.clear(); text.write(buf); buf.setShort(16,1024);
            assertNull(ShipText.read(buf));
            buf.clear(); text.write(buf); buf.writerIndex(21);
            assertNull(ShipText.read(buf));
        } finally { buf.release(); }
    }
}
