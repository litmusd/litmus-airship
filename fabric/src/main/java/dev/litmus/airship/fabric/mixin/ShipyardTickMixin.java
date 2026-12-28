package dev.litmus.airship.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;

import dev.litmus.airship.fabric.shipyard.ShipyardProbe;

import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerChunkCache.class)
abstract class ShipyardTickMixin {
    @Shadow @Final ServerLevel level;

    @ModifyExpressionValue(
            method = "tickChunks",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ChunkMap;anyPlayerCloseEnoughForSpawning(Lnet/minecraft/world/level/ChunkPos;)Z"))
    private boolean litmus$allowProbe(boolean nearby, @Local ChunkPos pos) {
        return ShipyardProbe.allowTick(level, pos, nearby);
    }

    @WrapWithCondition(
            method = "tickChunks",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/NaturalSpawner;spawnForChunk(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/world/level/NaturalSpawner$SpawnState;ZZZ)V"))
    private boolean litmus$allowSpawning(
            ServerLevel world,
            LevelChunk chunk,
            NaturalSpawner.SpawnState state,
            boolean friendly,
            boolean hostile,
            boolean persistent) {
        return ShipyardProbe.allowNaturalSpawning(world);
    }
}
