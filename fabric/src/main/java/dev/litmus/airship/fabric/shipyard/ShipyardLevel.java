package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.fabric.LitmusAirshipMod;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

public final class ShipyardLevel {
    static final ResourceKey<Level> KEY =
            ResourceKey.create(
                    Registries.DIMENSION,
                    new ResourceLocation(LitmusAirshipMod.MOD_ID, "shipyard"));

    private ShipyardLevel() {}

    static ServerLevel resolve(MinecraftServer server) {
        ServerLevel level = server.getLevel(KEY);
        if (level == null || level == server.overworld() || level.dimension() != KEY) {
            throw new IllegalStateException(
                    "Shipyard unavailable, refusing to target another level");
        }
        return level;
    }

    public static void check(MinecraftServer server) {
        try {
            var level = resolve(server);
            // Initial intensity can reflect shared world data even without a sky light cycle.
            // Only change the level-local interpolation fields, never the shared weather timers.
            level.setRainLevel(0);
            level.setThunderLevel(0);
            LitmusAirshipMod.LOGGER.info("Shipyard resolved {}", level.dimension().location());
        } catch (IllegalStateException unavailable) {
            LitmusAirshipMod.LOGGER.error(unavailable.getMessage());
        }
    }

    public static void inspectLoaded(ServerLevel level, LevelChunk chunk) {
        observe(level, chunk, "load");
    }

    public static void inspectUnloaded(ServerLevel level, LevelChunk chunk) {
        observe(level, chunk, "unload");
    }

    private static void observe(ServerLevel level, LevelChunk chunk, String event) {
        if (level.dimension() == KEY && chunk.getPos().toLong() == 0) {
            LitmusAirshipMod.LOGGER.info(
                    "Shipyard {} tick={} {} {}",
                    event,
                    level.getServer().getTickCount(),
                    inspect(chunk),
                    ShipyardFixture.snapshot(level, chunk));
        }
    }

    static String inspect(LevelChunk chunk) {
        int occupied = 0;
        for (var section : chunk.getSections()) {
            if (!section.hasOnlyAir()) occupied++;
        }
        return "sections="
                + chunk.getSections().length
                + " nonEmpty="
                + occupied
                + " structures="
                + chunk.getAllStarts().size();
    }
}
