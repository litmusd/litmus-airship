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
        var lines = new TreeSet<String>();
        for (var item : BuiltInRegistries.ITEM) {
            if (!(item instanceof BlockItem blockItem)) continue;
            var block = blockItem.getBlock();
            String key = BuiltInRegistries.ITEM.getKey(item).toString();
            if (!key.startsWith("minecraft:")) continue;
            boolean editable = DeckPalette.editable(block.defaultBlockState());
            lines.add((editable ? "enabled" : "blocked")+" "+block.getClass().getSimpleName()+" "+key);
            if (Set.of("minecraft:beacon","minecraft:conduit","minecraft:red_banner","minecraft:skeleton_skull","minecraft:oak_sign","minecraft:oak_hanging_sign","minecraft:campfire","minecraft:lectern","minecraft:tripwire_hook","minecraft:blue_bed","minecraft:trapped_chest","minecraft:shulker_box","minecraft:red_shulker_box","minecraft:stonecutter","minecraft:loom","minecraft:grindstone","minecraft:cartography_table",
                    "minecraft:enchanting_table","minecraft:oak_trapdoor","minecraft:oak_fence_gate",
                    "minecraft:glass_pane","minecraft:iron_bars","minecraft:cobblestone_wall",
                    "minecraft:red_carpet","minecraft:diamond_ore","minecraft:wheat_seeds").contains(key))
                assertTrue(editable,key);
            if (Set.of("minecraft:command_block","minecraft:structure_block","minecraft:spawner",
                    "minecraft:bedrock","minecraft:end_portal_frame").contains(key)) assertFalse(editable,key);
            if (editable) for (var state : block.getStateDefinition().getPossibleStates()) {
                assertTrue(DeckPalette.capturable(state),state.toString());
                assertSame(state,DeckPalette.state(DeckPalette.index(state)));
            }
        }
        assertTrue(lines.size()>500);
        Files.createDirectories(Path.of("build/reports"));
        Files.write(Path.of("build/reports/ship-blocks.txt"),lines);
    }
}
