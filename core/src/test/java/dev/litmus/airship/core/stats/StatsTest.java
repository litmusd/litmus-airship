package dev.litmus.airship.core.stats;

import static org.junit.jupiter.api.Assertions.*;

import dev.litmus.airship.core.stats.IncrementalShipStats.Entry;

import org.junit.jupiter.api.Test;

import java.util.List;

class StatsTest {
    @Test
    void edits() {
        var wool = new Entry(new BlockPhysicalProps(.1, 0, 0), false);
        var core = new Entry(new BlockPhysicalProps(1, 10, 0), false);
        var engine = new Entry(new BlockPhysicalProps(2, 0, 4), false);
        var stone = new Entry(new BlockPhysicalProps(12, 0, 0), false);
        var helm = new Entry(new BlockPhysicalProps(1, 0, 0), true);
        var blocks = List.of(helm, wool, core, engine, stone);
        var stats = new IncrementalShipStats();
        var full = new IncrementalShipStats();
        for (int i = 0; i < blocks.size(); i++) {
            var b = blocks.get(i);
            stats.onBlockAdded(b.props(), b.isHelm());
            full.recount(blocks.subList(0, i + 1));
            assertEquals(full.snapshot(), stats.snapshot());
        }
        assertEquals(new ShipPropulsionStats(5, 1, 16.1, 10, 4), stats.snapshot());
        for (int i = 4; i >= 0; i--) {
            var b = blocks.get(i);
            stats.onBlockRemoved(b.props(), b.isHelm());
            full.recount(blocks.subList(0, i));
            assertEquals(full.snapshot().totalMass(), stats.snapshot().totalMass(), 1e-12);
            assertEquals(full.snapshot().totalLift(), stats.snapshot().totalLift());
            assertEquals(full.snapshot().totalThrustPower(), stats.snapshot().totalThrustPower());
        }
        assertEquals(full.snapshot(), stats.snapshot());
        assertThrows(IllegalStateException.class, () -> stats.onBlockRemoved(wool.props(), false));
        assertThrows(IllegalArgumentException.class, () -> new BlockPhysicalProps(-1, 0, 0));
    }
}
