package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.ShipPose;
import net.minecraft.core.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class ShipFluidRulesTest {
    @BeforeAll static void bootstrap() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test void exposedFacesAndProjection() {
        assertEquals(768,ShipFluidRules.FACES.size());
        for (var face : ShipFluidRules.FACES) {
            assertTrue(ShipAutomation.index(face.inside())>=0);
            assertEquals(-1,ShipAutomation.index(face.outside()));
        }
        var pose = new ShipPose(0,-52,0,Math.PI/2);
        assertEquals(new BlockPos(-1,-51,8),ShipFluidRules.project(pose,new BlockPos(16,129,8)));
        assertEquals(new BlockPos(-1,-53,0),ShipFluidRules.project(pose,new BlockPos(8,127,8)));
    }

    @Test void crossingNeverCopiesSourcesOrBoostsSideFlow() {
        for (var type : new FlowingFluid[]{Fluids.WATER,Fluids.LAVA}) {
            var source = type.getSource(false);
            var down = ShipFluidRules.cross(source,Direction.DOWN);
            assertFalse(down.isSource());
            assertTrue(down.getValue(FlowingFluid.FALLING));
            var side = ShipFluidRules.cross(source,Direction.EAST);
            assertEquals(type==Fluids.WATER ? 7 : 6,side.getAmount());
            assertFalse(side.isSource());
            assertTrue(ShipFluidRules.cross(type.getFlowing(1,false),Direction.EAST).isEmpty());
            assertTrue(ShipFluidRules.cross(source,Direction.UP).isEmpty());
        }
    }

    @Test void suppliedFlowPreservesStrongerFlowsAndVanillaSources() {
        var weak = Fluids.WATER.getFlowing(3,false);
        var strong = Fluids.WATER.getFlowing(7,false);
        var source = Fluids.WATER.getSource(false);
        assertSame(strong,ShipFluidRules.combine(weak,strong));
        assertSame(strong,ShipFluidRules.combine(strong,weak));
        assertSame(source,ShipFluidRules.combine(source,strong));
        assertSame(strong,ShipFluidRules.combine(Fluids.EMPTY.defaultFluidState(),strong));
    }

    @Test void oldOutletsCannotFeedBackAfterRotation() {
        var flow = Fluids.WATER.getFlowing(7,false);
        var wake = new ShipFluidRules.Wake(flow,15);
        assertTrue(wake.blocks(flow,10));
        assertFalse(wake.blocks(Fluids.WATER.getSource(false),10));
        assertFalse(wake.blocks(Fluids.LAVA.getFlowing(6,false),10));
        assertFalse(wake.blocks(flow,15));
    }

    @Test void opposingLiquidsReactWithoutReplacingWaterSourcesFromTheSide() {
        var water = Fluids.WATER.getSource(false);
        var lava = Fluids.LAVA.getSource(false);
        assertSame(Blocks.OBSIDIAN,ShipFluidRules.reaction(lava,water,Direction.EAST));
        assertSame(Blocks.COBBLESTONE,ShipFluidRules.reaction(Fluids.LAVA.getFlowing(5,false),water,Direction.EAST));
        assertSame(Blocks.STONE,ShipFluidRules.reaction(water,lava,Direction.DOWN));
        assertNull(ShipFluidRules.reaction(water,lava,Direction.EAST));
    }
}
