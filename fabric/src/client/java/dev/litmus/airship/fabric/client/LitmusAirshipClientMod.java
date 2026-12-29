package dev.litmus.airship.fabric.client;

import dev.litmus.airship.fabric.LitmusAirshipMod;
import dev.litmus.airship.fabric.client.render.ShipRenderProbe;
import dev.litmus.airship.fabric.client.render.ShipSyncSession;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class LitmusAirshipClientMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        LitmusAirshipMod.LOGGER.info("Initializing {} client entrypoint", LitmusAirshipMod.MOD_ID);
        if (FabricLoader.getInstance().isDevelopmentEnvironment()) new ShipSyncSession().register();
        if (probeEnabled(
                FabricLoader.getInstance().isDevelopmentEnvironment(),
                System.getProperty("litmus.airship.renderProbe"))) {
            new ShipRenderProbe().register();
            LitmusAirshipMod.LOGGER.info("Enabled client rendering probe (/airprobe)");
        }
    }

    static boolean probeEnabled(boolean development, String optIn) {
        return development || Boolean.parseBoolean(optIn);
    }
}
