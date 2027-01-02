package dev.litmus.airship.fabric.shipyard;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.*;

/** Temporary external inputs to vanilla fluid ticks. Never remove or own a world block. */
public final class ShipFluidTracker {
    private final Map<BlockPos,FluidState> inputs = new HashMap<>();

    void clear() { inputs.clear(); }

    void supply(ServerLevel level, BlockPos pos, FluidState flow) {
        var natural = level.getFluidState(pos);
        if (natural.isSource() || flow.isSource() || flow.isEmpty()) return;
        var result = ShipFluidRules.combine(natural,flow);
        if (result!=natural && !level.setBlockAndUpdate(pos,result.createLegacyBlock())) return;
        if (!level.getFluidState(pos).getType().isSame(flow.getType())) return;
        inputs.merge(pos,flow,ShipFluidRules::combine);
        // Keep one future tick queued even for stable flows. This also drains a saved
        // stream after shutdown or chunk unload without loading old destinations.
        level.scheduleTick(pos,result.getType(),result.getType().getTickDelay(level));
    }

    public static FluidState maintain(FluidState natural, Level level, BlockPos pos, FluidState current) {
        if (!(level instanceof ServerLevel server) || (level.dimension()!=Level.OVERWORLD
                && level.dimension()!=ShipyardLevel.KEY)) return natural;
        var yard = server.getServer().getLevel(ShipyardLevel.KEY);
        if (yard==null) return natural;
        var boundary = ShipyardProbe.of(yard).sync.fluids;
        var tracker = server==yard ? boundary.incoming : boundary.outgoing;
        var supplied = tracker.inputs.get(pos);
        if (supplied==null || !current.getType().isSame(supplied.getType())) return natural;
        level.scheduleTick(pos,current.getType(),current.getType().getTickDelay(level));
        return ShipFluidRules.combine(natural,supplied);
    }
}
