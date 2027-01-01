package dev.litmus.airship.fabric.shipyard;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DockFixtureTest {
    @Test void gapAndLayoutAcrossGridEdges() {
        for (double x : new double[]{-16.8,-.5,0,.01,.99,120.5}) {
            var dock = DockFixture.plan(x,72,-.2);
            var floor = dock.floor();
            assertEquals(35,floor.size());
            assertEquals(4,dock.wall().size());
            double gap = floor.stream().mapToDouble(p ->
                    Math.abs(p.getX()+.5-x)-8.5).min().orElseThrow();
            assertTrue(gap >= 0 && gap <= .5);
            assertTrue(floor.stream().allMatch(p -> p.getY()==72));
            assertTrue(dock.wall().stream().allMatch(p -> p.getZ()>0));
            assertEquals(105,dock.site().size());
        }
    }

    @Test void preflightIncludesHeadroomBeforeWrites() {
        assertThrows(IllegalStateException.class,() -> DockFixture.plan(.5,72.5,0));
        var dock = DockFixture.plan(0,72,0);
        assertDoesNotThrow(() -> dock.check(p -> true));
        assertThrows(IllegalStateException.class,() ->
                dock.check(p -> !p.equals(new BlockPos(12,74,0))));
        assertThrows(IllegalStateException.class,() -> dock.check(p -> false));
    }
}
