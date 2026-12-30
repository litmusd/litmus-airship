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
        register(
                FabricLoader.getInstance().isDevelopmentEnvironment(),
                System.getProperty("litmus.airship.renderProbe"),
                () -> new ShipSyncSession().register(),
                () -> {
                    new ShipRenderProbe().register();
                    LitmusAirshipMod.LOGGER.info("Enabled client rendering probe (/airprobe)");
                });
    }

    static void register(boolean development, String optIn, Runnable sync, Runnable renderProbe) {
        sync.run();
        if (probeEnabled(development, optIn)) renderProbe.run();
    }

    static boolean probeEnabled(boolean development, String optIn) {
        return development || Boolean.parseBoolean(optIn);
    }
}
