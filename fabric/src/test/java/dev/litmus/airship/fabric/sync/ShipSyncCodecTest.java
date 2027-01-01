package dev.litmus.airship.fabric.sync;

import static dev.litmus.airship.fabric.sync.ShipSyncCodec.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;

class ShipSyncCodecTest {
    final UUID id = UUID.fromString("00112233-4455-6677-8899-aabbccddeeff");
    final Sample sample = new Sample(90, 1, -2, 0, Math.PI / 2);

    @Test void golden() {
        assertEquals("sync_start_v1", Kind.START.path);
        assertEquals("sync_pose_v1", Kind.POSE.path);
        assertEquals("sync_stop_v1", Kind.STOP.path);
        String uuid = "00112233445566778899aabbccddeeff";
        String pose = uuid + "000000000000005a3ff0000000000000c00000000000000000000000000000003ff921fb54442d18";
        byte[] pixels = HexFormat.of().parseHex("00010203".repeat(64));
        var deck = new DeckSnapshot(pixels);
        pixels[0] = 3;
        check(new Stop(id), uuid);
        check(new Pose(id, sample), pose);
        check(new Start(id, sample, deck), pose + "00010203".repeat(64));
    }

    void check(Message msg, String hex) {
        byte[] data = encode(msg);
        assertEquals(hex, HexFormat.of().formatHex(data));
        assertEquals(msg, decode(msg.kind(), data));
        assertEquals(msg.hashCode(), decode(msg.kind(), data).hashCode());
        assertArrayEquals(data, encode(decode(msg.kind(), data)));
        for (int delta : new int[]{-1, 1})
            assertThrows(IllegalArgumentException.class,
                    () -> decode(msg.kind(), Arrays.copyOf(data, data.length + delta)));
    }

    @Test void signedCoordinates() {
        byte[] cells = new byte[256];
        for (int i = 0; i < 256; i++) {
            cells[i] = 3;
            var deck = new DeckSnapshot(cells);
            assertEquals(3, deck.at(i % 16 - 8, i / 16 - 8));
            cells[i] = 0;
        }
        var deck = new DeckSnapshot(cells);
        assertThrows(IndexOutOfBoundsException.class, () -> deck.at(8, -1));
        assertThrows(IndexOutOfBoundsException.class, () -> deck.at(-9, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> deck.at(0, -9));
        assertThrows(IndexOutOfBoundsException.class, () -> deck.at(0, 8));
        cells[5] = 4;
        assertThrows(IllegalArgumentException.class, () -> new DeckSnapshot(cells));
    }

    @Test void malformed() {
        for (double value : new double[]{Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY}) {
            var bad = java.nio.ByteBuffer.allocate(56).putDouble(48, value);
            assertThrows(IllegalArgumentException.class, () -> decode(Kind.POSE, bad.array()));
        }
        byte[] data = new byte[312];
        for (int value : new int[]{4, 128}) {
            data[56] = (byte) value;
            assertThrows(IllegalArgumentException.class, () -> decode(Kind.START, data));
        }
        for (int i : new int[]{16,24,32,40,48,56,311}) {
            Arrays.fill(data, (byte)0);
            data[i] = -1;
            if (i >= 24 && i <= 48) data[i+1] = -16;
            assertThrows(IllegalArgumentException.class, () -> decode(Kind.START, data));
        }
        assertThrows(IllegalArgumentException.class, () -> new DeckSnapshot(new byte[255]));
        assertThrows(IllegalArgumentException.class, () -> new Sample(0,0,0,Double.NaN,0));
    }

    @Test
    void palette() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var blocks = List.of(Blocks.STONE, Blocks.YELLOW_CONCRETE, Blocks.RED_CONCRETE, Blocks.BLUE_CONCRETE, Blocks.AIR, Blocks.GOLD_BLOCK);
        for (int i = 0; i < blocks.size(); i++) {
            var state = blocks.get(i).defaultBlockState();
            assertSame(state, DeckPalette.state(i));
            assertEquals(i, DeckPalette.index(state));
        }
        var expected = List.of("redstone_block", "redstone_lamp[lit=false]", "redstone_lamp[lit=true]",
                "piston[extended=false,facing=east]", "piston[extended=true,facing=east]",
                "piston_head[facing=east,short=false,type=normal]");
        for (int i = 0; i < expected.size(); i++) {
            var state = DeckPalette.state(i + 6);
            assertEquals(expected.get(i), state.toString().replace("Block{minecraft:", "").replace("}", ""));
            assertEquals(i + 6, DeckPalette.index(state));
        }
        for (var block : List.of(Blocks.SAND, Blocks.CHEST, Blocks.WATER))
            assertSame(block.defaultBlockState(), DeckPalette.state(DeckPalette.index(block.defaultBlockState())));
    }
}
