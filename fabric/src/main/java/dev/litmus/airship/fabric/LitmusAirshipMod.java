package dev.litmus.airship.fabric;

import dev.litmus.airship.fabric.shipyard.ShipyardLevel;
import dev.litmus.airship.fabric.shipyard.ShipyardProbe;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LitmusAirshipMod implements ModInitializer {
    public static final String MOD_ID = "litmus_airship";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Initializing {} common entrypoint", MOD_ID);
        if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
            ShipyardProbe.register();
            ServerLifecycleEvents.SERVER_STARTED.register(ShipyardLevel::check);
            ServerChunkEvents.CHUNK_LOAD.register(ShipyardLevel::inspectLoaded);
            ServerChunkEvents.CHUNK_UNLOAD.register(ShipyardLevel::inspectUnloaded);
        }
    }
}
