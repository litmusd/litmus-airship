package dev.litmus.airship.fabric.shipyard;

import java.util.function.Consumer;

/** Server-thread ownership of one ticket. Actual chunk readiness is observed independently. */
final class ShipyardActivation {
    private final Consumer<Boolean> changeTicket;
    private boolean requested;

    ShipyardActivation(Consumer<Boolean> changeTicket) {
        this.changeTicket = changeTicket;
    }

    void request(boolean active) {
        if (active == requested) return;
        changeTicket.accept(active);
        requested = active;
    }

    boolean requested() {
        return requested;
    }

    boolean ready(boolean ticking) {
        return requested && ticking;
    }
}
