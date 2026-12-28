package dev.litmus.airship.fabric;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LitmusAirshipMod implements ModInitializer {
    public static final String MOD_ID = "litmus_airship";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Initializing {} common entrypoint", MOD_ID);
    }
}
