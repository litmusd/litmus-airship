package dev.litmus.airship.fabric.client.render;

import dev.litmus.airship.fabric.client.storage.ShipyardClientChunkStore;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;

import java.util.UUID;

/** Mesh-only view. Unknown neighbors are visual air until the section arrives. */
final class ShipLocalBlockView implements BlockAndTintGetter {
    private final UUID ship;
    private final ShipyardClientChunkStore<BlockState> data;
    private int light = 15;
    private ShipLight lighting;

    void relight() {
        var next = new ShipLight(this);
        if (!next.matches(lighting)) data.invalidateAll();
        lighting = next;
    }

    ShipLocalBlockView(UUID ship, ShipyardClientChunkStore<BlockState> data) {
        this.ship = ship;
        this.data = data;
    }

    void light(int next) {
        if (next < 0 || next > 15) throw new IllegalArgumentException("Expected light 0..15");
        if (light != next) {
            light = next;
            data.invalidateAll();
        }
    }

    private BlockState raw(BlockPos p) {
        return data.read(ship, p.getX(), p.getY(), p.getZ()).orElse(Blocks.AIR.defaultBlockState());
    }

    @Override
    public BlockState getBlockState(BlockPos p) {
        var state = raw(p);
        if (state.getBlock() instanceof FenceBlock fence) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                var neighbor = p.relative(d);
                var other = raw(neighbor);
                boolean connects =
                        other.is(state.getBlock())
                                || fence.connectsTo(
                                        other,
                                        other.isFaceSturdy(this, neighbor, d.getOpposite()),
                                        d.getOpposite());
                state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), connects);
            }
        }
        return state;
    }

    @Override
    public FluidState getFluidState(BlockPos p) {
        return raw(p).getFluidState();
    }

    @Override
    public BlockEntity getBlockEntity(BlockPos p) {
        return null;
    }

    @Override
    public int getHeight() {
        return 384;
    }

    @Override
    public int getMinBuildHeight() {
        return -64;
    }

    @Override
    public int getBrightness(LightLayer layer, BlockPos p) {
        if (lighting != null) return lighting.sample(layer, p);
        return layer == LightLayer.SKY ? 0 : light;
    }

    @Override
    public int getRawBrightness(BlockPos p, int darkness) {
        return Math.max(getBrightness(LightLayer.BLOCK, p), getBrightness(LightLayer.SKY, p) - darkness);
    }

    @Override
    public int getBlockTint(BlockPos p, ColorResolver resolver) {
        return resolver==net.minecraft.client.renderer.BiomeColors.WATER_COLOR_RESOLVER ? 0x3f76e4 : 0x87bf58;
    }

    @Override
    public float getShade(Direction side, boolean shade) {
        if (!shade) return 1;
        return switch (side) {
            case DOWN -> .5f;
            case UP -> 1f;
            case NORTH, SOUTH -> .8f;
            default -> .6f;
        };
    }

    @Override
    public LevelLightEngine getLightEngine() {
        throw new UnsupportedOperationException("Synthetic view supplies brightness directly");
    }
}
