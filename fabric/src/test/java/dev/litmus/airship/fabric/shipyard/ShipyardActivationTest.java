package dev.litmus.airship.fabric.shipyard;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

class ShipyardActivationTest {
    @Test
    void cancelPendingAndReacquireOnSameLevel() {
        var changes = new ArrayList<Boolean>();
        var state = new ShipyardActivation(changes::add);
        state.request(true);
        state.request(false);
        assertFalse(state.ready(true));
        state.request(true);
        assertTrue(state.ready(true));
        assertFalse(new ShipyardActivation(changes::add).requested());
        assertEquals(List.of(true, false, true), changes);
    }

    @Test
    void requestAndReadinessAreSeparate() {
        var changes = new ArrayList<Boolean>();
        var state = new ShipyardActivation(changes::add);
        assertFalse(state.ready(true));
        state.request(true);
        state.request(true);
        assertFalse(state.ready(false));
        assertTrue(state.ready(true));
        state.request(false);
        state.request(false);
        assertFalse(state.ready(true));
        assertEquals(List.of(true, false), changes);
    }

    @Test
    void failedTicketDoesNotClaimOwnership() {
        var state =
                new ShipyardActivation(
                        active -> {
                            throw new IllegalStateException();
                        });
        assertThrows(IllegalStateException.class, () -> state.request(true));
        assertFalse(state.requested());
    }
}
