package dev.litmus.airship.fabric.client;

import dev.litmus.airship.fabric.LitmusAirshipMod;
import net.fabricmc.api.ClientModInitializer;

public final class LitmusAirshipClientMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        LitmusAirshipMod.LOGGER.info("Initializing {} client entrypoint", LitmusAirshipMod.MOD_ID);
    }
}
