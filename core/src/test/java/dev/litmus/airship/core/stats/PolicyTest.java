package dev.litmus.airship.core.stats;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PolicyTest {
    @Test
    void boundaryAndHelmLoss() {
        var policy = new DefaultShipPerformancePolicy();
        var balanced = new ShipPropulsionStats(2, 1, 5, 5, 3);
        var edge = policy.evaluate(balanced, 128, 0, true);
        assertTrue(edge.canLiftOff());
        assertEquals(0, edge.overloadDescentSpeed());
        assertTrue(edge.maxYawRate() > 0);
        var hover = policy.evaluate(new ShipPropulsionStats(1, 0, 4, 5, 3), 64, 1, true);
        assertFalse(hover.canLiftOff());
        assertEquals(0, hover.maxLinearSpeed());
        assertEquals(0, hover.maxYawRate());
    }

    @Test
    void degradation() {
        ShipPerformancePolicy p = new DefaultShipPerformancePolicy();
        var ship = new ShipPropulsionStats(4, 1, 4, 10, 8);
        var cruise = p.evaluate(ship, 64, 128, true);
        var crawl = p.evaluate(ship, 64, 128, false);
        assertTrue(cruise.canLiftOff());
        assertEquals(0, cruise.overloadDescentSpeed());
        assertTrue(crawl.maxLinearSpeed() > 0 && crawl.maxLinearSpeed() < cruise.maxLinearSpeed());
        assertTrue(cruise.maxYawRate() > 0);
        assertTrue(cruise.maxLinearSpeed() + 128 * cruise.maxYawRate() <= .8 + 1e-12);
        for (var e :
                new ShipPerformanceEnvelope[] {
                    p.evaluate(ship, cruise.maxAltitude() + 1, 128, true),
                    p.evaluate(new ShipPropulsionStats(5, 1, 16, 10, 8), 64, 128, true)
                }) {
            assertFalse(e.canLiftOff());
            assertTrue(e.overloadDescentSpeed() > 0 && e.overloadDescentSpeed() <= .8);
        }
        assertFalse(p.evaluate(new ShipPropulsionStats(0, 0, 0, 0, 0), 0, 0, true).canLiftOff());
        assertThrows(IllegalArgumentException.class, () -> p.evaluate(ship, 0, -1, true));
    }
}
