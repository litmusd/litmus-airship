package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.fabric.LitmusAirshipMod;
import com.mojang.brigadier.arguments.IntegerArgumentType;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Comparator;

/** Development probe stored in the level's data cache. Never marked dirty or restored from disk. */
public final class ShipyardProbe extends SavedData {
    private static final ChunkPos TARGET = new ChunkPos(0, 0);
    private static final TicketType<ChunkPos> TICKET =
            TicketType.create("litmus_probe", Comparator.comparingLong(ChunkPos::toLong));
    private final ShipyardActivation activation;
    private final ServerLevel level;
    final ShipSyncProbe sync = new ShipSyncProbe();
    final ShipOutput output = new ShipOutput();
    private Boolean expectedOutput;
    private int triggered;
    private long proximityBypasses;

    private ShipyardProbe(ServerLevel level) {
        this.level = level;
        activation =
                new ShipyardActivation(
                        active -> {
                            var source = level.getChunkSource();
                            if (active) source.addRegionTicket(TICKET, TARGET, 2, TARGET);
                            else {
                                sync.stop();
                                // Furnace cook progress can change without a block-state or
                                // inventory change.
                                // Save the current partial recipe before dropping the last ticket.
                                LevelChunk chunk = loaded();
                                if (chunk != null) chunk.setUnsaved(true);
                                source.removeRegionTicket(TICKET, TARGET, 2, TARGET);
                            }
                        });
    }

    /** Keep vanilla dispatch and randomTickSpeed. Only the requested target bypasses proximity. */
    public static boolean allowTick(ServerLevel level, ChunkPos pos, boolean nearby) {
        if (nearby || level.dimension() != ShipyardLevel.KEY || !TARGET.equals(pos)) return nearby;
        var probe = of(level);
        if (!probe.activation.requested()) return false;
        probe.proximityBypasses++;
        return true;
    }

    public static boolean allowNaturalSpawning(ServerLevel level) {
        return level.dimension() != ShipyardLevel.KEY;
    }

    static ShipyardProbe of(ServerLevel level) {
        return level.getDataStorage()
                .computeIfAbsent(
                        tag -> new ShipyardProbe(level),
                        () -> new ShipyardProbe(level),
                        "litmus_airship_probe");
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        return tag;
    }

    public static void register() {
        ShipSyncProbe.registerEdits();
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, env) -> {
                    var probe = Commands.literal("probe");
                    for (String action :
                            new String[] {"activate", "create", "trigger", "status", "release"}) {
                        probe.then(
                                Commands.literal(action)
                                        .executes(ctx -> execute(ctx.getSource(), action)));
                    }
                    var commands = Commands.literal("sync");
                    commands.then(Commands.literal("shift").then(Commands.argument("blocks",
                            IntegerArgumentType.integer(-16,16)).executes(ctx -> ShipSyncProbe.execute(
                                    ctx.getSource(), "shift", IntegerArgumentType.getInteger(ctx,"blocks")))));
                    commands.then(Commands.literal("yaw").then(Commands.argument("degrees",
                            IntegerArgumentType.integer(-360,360)).executes(ctx -> ShipSyncProbe.execute(
                                    ctx.getSource(), "yaw", IntegerArgumentType.getInteger(ctx,"degrees")))));
                    for (String action : new String[]{"create", "cabin", "dock", "start", "run", "pause", "resume", "watch", "resync", "stop", "status"})
                        commands.then(Commands.literal(action)
                                .executes(ctx -> ShipSyncProbe.execute(ctx.getSource(), action)));
                    dispatcher.register(
                            Commands.literal("litmus_airship")
                                    .requires(src -> src.hasPermission(3))
                                    .then(probe).then(commands));
                });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            var level = server.getLevel(ShipyardLevel.KEY);
            if (level != null) of(level).sync.disconnect(handler.player);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((old, next, alive) -> removeViewer(old));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register(
                (player, from, to) -> removeViewer(player));
        ServerTickEvents.END_WORLD_TICK.register(
                level -> {
                    if (level.dimension() == ShipyardLevel.KEY) of(level).observe();
                });
        ServerLifecycleEvents.SERVER_STOPPING.register(
                server -> {
                    var level = server.getLevel(ShipyardLevel.KEY);
                    if (level != null) of(level).activation.request(false);
                });
    }

    private static int execute(CommandSourceStack source, String action) {
        try {
            var probe = of(ShipyardLevel.resolve(source.getServer()));
            probe.run(action);
            source.sendSuccess(Component.literal(probe.status()), false);
            return 1;
        } catch (IllegalStateException error) {
            source.sendFailure(Component.literal(error.getMessage()));
            return 0;
        }
    }

    private static void removeViewer(ServerPlayer player) {
        var level = player.getServer().getLevel(ShipyardLevel.KEY);
        if (level != null) of(level).sync.remove(player);
    }

    boolean ready() {
        return activation.requested() && loaded() != null && ticking();
    }

    LevelChunk readyChunk() {
        if (!ready()) throw new IllegalStateException("Activate the probe and wait for ticking readiness");
        return loaded();
    }

    private LevelChunk loaded() {
        return level.getChunkSource().getChunkNow(TARGET.x, TARGET.z);
    }

    private boolean ticking() {
        return level.getChunkSource().isPositionTicking(TARGET.toLong())
                && level.isPositionEntityTicking(TARGET.getMiddleBlockPosition(129));
    }

    private void run(String action) {
        switch (action) {
            case "activate" -> activation.request(true);
            case "release" -> {
                activation.request(false);
                expectedOutput = null;
            }
            case "status" -> {}
            case "create", "trigger" -> {
                LevelChunk chunk = loaded();
                if (chunk == null || !activation.ready(ticking()))
                    throw new IllegalStateException("Probe not ready");
                if (action.equals("create")) ShipyardFixture.create(level, chunk);
                else {
                    ShipyardFixture.trigger(level, chunk);
                    triggered = level.getServer().getTickCount();
                    expectedOutput = !ShipyardFixture.output(chunk);
                }
            }
            default -> throw new IllegalArgumentException(action);
        }
    }

    private void observe() {
        if (!activation.requested()) return;
        // Region tickets do not count as players or persistent forced chunks.
        level.resetEmptyTime();
        sync.tick(this);
        if (expectedOutput == null) return;
        var chunk = loaded();
        int tick = level.getServer().getTickCount();
        if (chunk != null && ShipyardFixture.output(chunk) == expectedOutput) {
            LitmusAirshipMod.LOGGER.info(
                    "Shipyard input={} output={} powered={}", triggered, tick, expectedOutput);
            expectedOutput = null;
        } else if (tick - triggered > 40) {
            LitmusAirshipMod.LOGGER.warn("Shipyard repeater timeout after input {}", triggered);
            expectedOutput = null;
        }
    }

    private String status() {
        var chunk = loaded();
        int full = 0, blockTicking = 0;
        var source = level.getChunkSource();
        for (int x = -3; x <= 3; x++)
            for (int z = -3; z <= 3; z++) {
                if (source.getChunkNow(x, z) == null) continue;
                full++;
                if (source.isPositionTicking(ChunkPos.asLong(x, z))) blockTicking++;
            }
        return "tick="
                + level.getServer().getTickCount()
                + " requested="
                + activation.requested()
                + " loaded="
                + (chunk != null)
                + " ticking="
                + (chunk != null && ticking())
                + " bypasses="
                + proximityBypasses
                + " full7x7="
                + full
                + " ticking7x7="
                + blockTicking
                + " players="
                + level.players().size()
                + " rain="
                + level.isRaining()
                + " overworldRain="
                + level.getServer().overworld().isRaining()
                + " "
                + (chunk == null ? "" : ShipyardFixture.snapshot(level, chunk));
    }
}
