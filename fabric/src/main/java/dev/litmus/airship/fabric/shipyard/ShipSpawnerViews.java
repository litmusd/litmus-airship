package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.fabric.sync.SpawnerView;
import java.util.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;

final class ShipSpawnerViews {
    private final Map<Integer,SpawnerView> last = new HashMap<>();

    void clear() { last.clear(); }

    void update(ShipyardProbe yard, SyncRun<ServerPlayer> run, Set<ServerPlayer> viewers, Set<ServerPlayer> fresh) {
        var chunk = yard.readyChunk();
        if (fresh.isEmpty() && chunk.getLevel().getGameTime()%10!=0) return;
        var next = new HashMap<Integer,SpawnerView>();
        for (var entity : chunk.getBlockEntities().values()) {
            if (!(entity instanceof SpawnerBlockEntity cage)) continue;
            var p = cage.getBlockPos();
            int i = ShipAutomation.index(p);
            if (i<0) continue;
            var tag = cage.saveWithoutMetadata();
            var type = tag.getCompound("SpawnData").getCompound("entity").getString("id");
            if (type.length()>96) continue;
            boolean active = ShipSpawner.near(chunk.getLevel(),p.getX()+.5,p.getY()+.5,p.getZ()+.5,
                    tag.getShort("RequiredPlayerRange"));
            next.put(i,new SpawnerView(run.id(),i,type,active));
        }
        var indices = new HashSet<>(last.keySet());
        indices.addAll(next.keySet());
        for (int i : indices) {
            var update = next.getOrDefault(i,new SpawnerView(run.id(),i,"",false));
            boolean changed = !update.equals(last.get(i));
            for (var viewer : viewers) if ((changed || fresh.contains(viewer)) && run.visible(viewer)
                    && ServerPlayNetworking.canSend(viewer,SpawnerView.CHANNEL)) {
                var buf = PacketByteBufs.create();
                update.write(buf);
                ServerPlayNetworking.send(viewer,SpawnerView.CHANNEL,buf);
            }
        }
        last.clear();
        last.putAll(next);
    }
}
