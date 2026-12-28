package dev.litmus.airship.fabric.client;

import dev.litmus.airship.fabric.LitmusAirshipMod;
import dev.litmus.airship.fabric.client.render.ShipRenderProbe;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class LitmusAirshipClientMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        LitmusAirshipMod.LOGGER.info("Initializing {} client entrypoint", LitmusAirshipMod.MOD_ID);
        if (FabricLoader.getInstance().isDevelopmentEnvironment()) new ShipRenderProbe().register();
    }
}
