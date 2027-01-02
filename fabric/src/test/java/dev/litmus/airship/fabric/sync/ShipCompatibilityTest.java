package dev.litmus.airship.fabric.sync;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShipCompatibilityTest {
    @Test void auditVanillaItemsAndRuntimeStates() throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        assertTrue(DeckPalette.tool(net.minecraft.world.item.Items.COW_SPAWN_EGG.getDefaultInstance()));
        var lines = new TreeSet<String>();
        for (var item : BuiltInRegistries.ITEM) {
            if (!(item instanceof BlockItem blockItem)) continue;
            var block = blockItem.getBlock();
            String key = BuiltInRegistries.ITEM.getKey(item).toString();
            if (!key.startsWith("minecraft:")) continue;
            boolean editable = DeckPalette.editable(block.defaultBlockState());
            lines.add((editable ? "enabled" : "blocked")+" "+block.getClass().getSimpleName()+" "+key);
            boolean excluded = Set.of("barrier","bedrock","light","command_block","chain_command_block",
                    "repeating_command_block","end_portal_frame","jigsaw","structure_block",
                    "structure_void").contains(key.substring("minecraft:".length()));
            assertEquals(!excluded,editable,key);
            if (editable) for (var state : block.getStateDefinition().getPossibleStates()) {
                assertTrue(DeckPalette.capturable(state),state.toString());
                assertSame(state,DeckPalette.state(DeckPalette.index(state)));
            }
        }
        assertEquals(863,lines.size());
        for (var item : List.of(net.minecraft.world.item.Items.POWDER_SNOW_BUCKET,
                net.minecraft.world.item.Items.IRON_HOE,net.minecraft.world.item.Items.BONE_MEAL))
            assertTrue(DeckPalette.tool(item.getDefaultInstance()));
        Files.createDirectories(Path.of("build/reports"));
        Files.write(Path.of("build/reports/ship-blocks.txt"),lines);
    }
}
