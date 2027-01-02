package dev.litmus.airship.fabric.entity;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.npc.VillagerProfession;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShipVillagersTest {
    @Test void resolveVanillaWorkstationsOnly() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        assertSame(VillagerProfession.LIBRARIAN,ShipVillagers.profession(Blocks.LECTERN.defaultBlockState()));
        assertSame(VillagerProfession.FARMER,ShipVillagers.profession(Blocks.COMPOSTER.defaultBlockState()));
        assertNull(ShipVillagers.profession(Blocks.BELL.defaultBlockState()));
        assertNull(ShipVillagers.profession(Blocks.STONE.defaultBlockState()));
    }
}
