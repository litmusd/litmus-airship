package dev.litmus.airship.fabric.shipyard;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class ShipEditorTest {
    @Test void stagesAndCancellation() {
        var mining = new ShipEditor.Mining();
        for (int i=1;i<=9;i++) {
            assertFalse(mining.advance(i,1,0,ItemStack.EMPTY,.1f));
            assertEquals(i,mining.stage());
        }
        mining.cancel();
        assertFalse(mining.advance(10,1,0,ItemStack.EMPTY,.05f));
        assertEquals(0,mining.stage());
        assertTrue(mining.advance(11,1,0,ItemStack.EMPTY,1));
        assertEquals(-1,mining.stage());
    }
    @BeforeAll static void init() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test void continuousMiningOnlyOncePerTick() {
        var mining = new ShipEditor.Mining();
        var tool = new ItemStack(Items.IRON_PICKAXE);
        assertFalse(mining.advance(1,3,0,tool,.5f));
        assertFalse(mining.advance(1,3,0,tool,.5f));
        assertTrue(mining.advance(2,3,0,tool,.5f));
        assertFalse(mining.advance(3,3,0,tool,.5f));
        assertFalse(mining.advance(7,3,0,tool,.5f));
        assertFalse(mining.advance(8,4,0,tool,.5f));
        assertFalse(mining.advance(9,4,1,tool,.5f));
        assertFalse(mining.advance(10,4,1,ItemStack.EMPTY,.5f));
        assertTrue(mining.advance(12,4,1,ItemStack.EMPTY,.5f));
    }

    @Test void registeredBuildingBlocks() {
        assertEquals(0,ShipEditor.material(new ItemStack(Items.STONE)));
        assertEquals(5,ShipEditor.material(new ItemStack(Items.GOLD_BLOCK)));
        assertTrue(ShipEditor.material(new ItemStack(Items.COBBLESTONE))>0);
        assertTrue(ShipEditor.material(new ItemStack(Items.TORCH))>0);
        assertEquals(-1,ShipEditor.material(new ItemStack(Items.CHEST)));
        assertEquals(-1,ShipEditor.material(new ItemStack(Items.PISTON)));
        assertEquals(-1,ShipEditor.material(ItemStack.EMPTY));
    }
}
