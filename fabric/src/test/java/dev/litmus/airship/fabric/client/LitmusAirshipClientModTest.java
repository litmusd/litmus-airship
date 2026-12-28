package dev.litmus.airship.fabric.client;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LitmusAirshipClientModTest {
    @Test
    void packagedClientsRequireExplicitOptIn() {
        assertFalse(LitmusAirshipClientMod.probeEnabled(false, null));
        assertFalse(LitmusAirshipClientMod.probeEnabled(false, "false"));
        assertFalse(LitmusAirshipClientMod.probeEnabled(false, "1"));
        assertTrue(LitmusAirshipClientMod.probeEnabled(false, "true"));
    }

    @Test
    void developmentClientsKeepAutomaticRegistration() {
        assertTrue(LitmusAirshipClientMod.probeEnabled(true, null));
        assertTrue(LitmusAirshipClientMod.probeEnabled(true, "false"));
    }
}
