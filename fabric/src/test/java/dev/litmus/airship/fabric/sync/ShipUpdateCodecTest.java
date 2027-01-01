package dev.litmus.airship.fabric.sync;

import static dev.litmus.airship.fabric.sync.ShipUpdateCodec.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.litmus.airship.fabric.sync.ShipImage.Edit;
import java.util.*;
import org.junit.jupiter.api.Test;

class ShipUpdateCodecTest {
    final UUID id = new UUID(0, 1);

    @Test void goldenAndInvalid() {
        var one = new Delta(id, 0, 1, List.of(new Edit(1023, 5)));
        var bytes = encode(one);
        assertEquals("00".repeat(15) + "01" + "00".repeat(15) + "01000103ff0005",
                HexFormat.of().formatHex(bytes));
        assertEquals(one, decode(Channel.DELTA, bytes));
        var image = encode(new Bootstrap(id, new ShipSyncCodec.Sample(0, 0, 0, 0, 0),
                2, new ShipImage(new byte[1024])));
        assertEquals("00".repeat(15) + "01" + "00".repeat(47) + "02" + "00".repeat(2048),
                HexFormat.of().formatHex(image));
        assertArrayEquals(image, encode(decode(Channel.START, image)));
        for (int n : new int[]{0, 34, 37, 39, 4131})
            assertThrows(IllegalArgumentException.class, () -> decode(Channel.DELTA, Arrays.copyOf(bytes, n)));
        for (int offset : new int[]{16, 31, 32, 33, 34, 36}) {
            byte[] bad = bytes.clone();
            bad[offset] = -1;
            assertThrows(IllegalArgumentException.class, () -> decode(Channel.DELTA, bad));
        }
        for (int i : new int[]{0, 1})
            assertThrows(IllegalArgumentException.class, () -> new Delta(id, 0, 1,
                    List.of(new Edit(1, 0), new Edit(i, 0))));
        assertThrows(IllegalArgumentException.class, () -> new Delta(id, Long.MAX_VALUE, Long.MIN_VALUE, one.edits()));
        var all = java.util.stream.IntStream.range(0, 1024).mapToObj(i -> new Edit(i, 5)).toList();
        var full = new Delta(id, Long.MAX_VALUE - 1, Long.MAX_VALUE, all);
        assertEquals(full, decode(Channel.DELTA, encode(full)));
        for (int offset : new int[]{16, 24, 56}) {
            byte[] bad = image.clone();
            bad[offset] = bad[offset + 1] = -1;
            assertThrows(IllegalArgumentException.class, () -> decode(Channel.START, bad));
        }
        assertThrows(IllegalArgumentException.class, () -> decode(Channel.START, Arrays.copyOf(image, 2113)));
        image[2110] = -1;
        assertThrows(IllegalArgumentException.class, () -> decode(Channel.START, image));
    }
}
