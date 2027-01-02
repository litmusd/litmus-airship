package dev.litmus.airship.fabric.sync;

import static dev.litmus.airship.fabric.sync.ShipUpdateCodec.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.litmus.airship.fabric.sync.ShipImage.Edit;
import java.util.*;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;

class ShipUpdateCodecTest {
    @Test void requiredFamilies() {
        for (var rail : List.of(Blocks.RAIL,Blocks.POWERED_RAIL,Blocks.DETECTOR_RAIL,Blocks.ACTIVATOR_RAIL))
            for (var state : rail.getStateDefinition().getPossibleStates()) assertTrue(DeckPalette.editable(state));
        assertTrue(DeckPalette.editable(Blocks.TNT.defaultBlockState()));
        assertTrue(DeckPalette.capturable(Blocks.FIRE.defaultBlockState()));
        for (var liquid : List.of(Blocks.WATER,Blocks.LAVA))
            for (var state : liquid.getStateDefinition().getPossibleStates()) {
                assertTrue(DeckPalette.capturable(state));
                assertFalse(DeckPalette.editable(state));
            }
        for (var block : List.of(Blocks.CHEST,Blocks.SAND,Blocks.GRAVEL,Blocks.RED_CONCRETE_POWDER,Blocks.STONE,Blocks.GOLD_BLOCK,Blocks.COBBLESTONE,Blocks.BRICKS,
                Blocks.OAK_PLANKS,Blocks.DARK_OAK_LOG,Blocks.WHITE_WOOL,Blocks.GLASS,
                Blocks.RED_STAINED_GLASS,Blocks.STONE_SLAB,Blocks.OAK_STAIRS,Blocks.OAK_FENCE,
                Blocks.TORCH,Blocks.WALL_TORCH,Blocks.LANTERN,Blocks.SOUL_LANTERN,
                Blocks.REDSTONE_BLOCK,Blocks.REDSTONE_WIRE,Blocks.REDSTONE_TORCH,Blocks.REDSTONE_WALL_TORCH,
                Blocks.REPEATER,Blocks.COMPARATOR,Blocks.OBSERVER,Blocks.STONE_BUTTON,Blocks.OAK_BUTTON))
            assertTrue(DeckPalette.editable(block.defaultBlockState()),block.toString());
        for (var block : List.of(Blocks.WATER,Blocks.BARRIER,Blocks.COMMAND_BLOCK,
                Blocks.MOVING_PISTON,Blocks.BEDROCK,Blocks.NETHER_PORTAL))
            assertFalse(DeckPalette.editable(block.defaultBlockState()),block.toString());
        assertTrue(DeckPalette.capturable(Blocks.CHEST.defaultBlockState().setValue(
                net.minecraft.world.level.block.ChestBlock.WATERLOGGED,true)));
        assertTrue(DeckPalette.capturable(Blocks.CHEST.defaultBlockState().setValue(
                net.minecraft.world.level.block.ChestBlock.TYPE,
                net.minecraft.world.level.block.state.properties.ChestType.LEFT)));
        assertTrue(DeckPalette.editable(Blocks.STONE_SLAB.defaultBlockState().setValue(
                net.minecraft.world.level.block.SlabBlock.WATERLOGGED,true)));
    }
    @org.junit.jupiter.api.BeforeAll static void bootstrap() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test void extendedRegistryRoundTrips() {
        var cells = new int[ShipImage.SIZE];
        int count = 0;
        for (var block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            for (var state : block.getStateDefinition().getPossibleStates()) {
                if (!net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("minecraft")) continue;
                int code = DeckPalette.index(state);
                assertSame(state,DeckPalette.state(code));
                cells[count++%cells.length] = code;
            }
        }
        assertTrue(count>10000);
        var start = new Bootstrap(id,new ShipSyncCodec.Sample(1,0,0,0,0),0,new ShipImage(cells));
        var read = (Bootstrap)decode(Channel.START,encode(start));
        for (int i=0;i<cells.length;i++) assertEquals(cells[i],read.image().get(i));
        var delta = new Delta(id,0,1,List.of(new Edit(0,DeckPalette.index(
                net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState()))));
        assertTrue(delta.edits().get(0).state()>255);
        assertEquals(delta,decode(Channel.DELTA,encode(delta)));
    }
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
