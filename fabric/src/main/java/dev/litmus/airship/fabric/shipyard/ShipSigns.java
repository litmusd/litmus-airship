package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.sync.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import java.util.*;

final class ShipSigns {
    private record Pending(ShipText text,SignBlockEntity sign,long until) {}
    private final Map<ServerPlayer,Pending> pending = new WeakHashMap<>();
    private final Map<Integer,SignBlockEntity> known = new HashMap<>();

    void clear() { pending.clear(); known.clear(); }

    static void register() {
        ServerPlayNetworking.registerGlobalReceiver(ShipText.CHANNEL,(server,player,handler,buf,sender) -> {
            var reply = ShipText.read(buf);
            if (reply==null || reply.edit()) return;
            server.execute(() -> {
                var level = server.getLevel(ShipyardLevel.KEY);
                if (level==null) return;
                var sync = ShipyardProbe.of(level).sync;
                sync.signs.submit(player,sync,reply);
            });
        });
    }

    private static void send(ServerPlayer player,ShipText text) {
        if (!ServerPlayNetworking.canSend(player,ShipText.CHANNEL)) return;
        var buf = PacketByteBufs.create();
        text.write(buf);
        ServerPlayNetworking.send(player,ShipText.CHANNEL,buf);
    }

    private static ShipText read(ServerPlayer player,UUID ship,int index,SignBlockEntity sign,boolean edit) {
        var lines = new ArrayList<String>();
        for (int i=0;i<4;i++) lines.add(sign.getMessage(i,player.isTextFilteringEnabled()).getString(96));
        return new ShipText(ship,index,edit,lines);
    }

    void edit(ServerPlayer player,UUID ship,int index,SignBlockEntity sign) {
        if (!ServerPlayNetworking.canSend(player,ShipText.CHANNEL))
            throw new IllegalArgumentException("Update the ship client for sign editing");
        var text = read(player,ship,index,sign,true);
        pending.put(player,new Pending(text,sign,player.level.getGameTime()+1200));
        send(player,text);
    }

    private static boolean valid(ServerPlayer player,ShipSyncProbe sync,Pending edit) {
        var run = sync.currentRun();
        if (player.hasDisconnected() || run==null || !run.matches(edit.text.ship()) || !run.visible(player)
                || !player.mayBuild() || !player.isAlive() || player.isSpectator()
                || player.level!=player.getServer().overworld() || player.level.getGameTime()>edit.until
                || edit.sign.isRemoved() || edit.sign.getLevel()==null
                || edit.sign.getLevel().getBlockEntity(edit.sign.getBlockPos())!=edit.sign) return false;
        var q = ShipTarget.local(edit.text.index());
        var pos = ShipAutomation.pose(run).toWorld(new LocalPos(q.getX()+.5,q.getY()+.5,q.getZ()+.5));
        return player.distanceToSqr(pos.x(),pos.y(),pos.z())<=36
                && player.level.mayInteract(player,BlockPos.containing(pos.x(),pos.y(),pos.z()));
    }

    private void submit(ServerPlayer player,ShipSyncProbe sync,ShipText text) {
        var edit = pending.remove(player);
        if (edit==null || !edit.text.ship().equals(text.ship()) || edit.text.index()!=text.index()
                || !valid(player,sync,edit)) return;
        var lines = text.lines().stream().map(net.minecraft.SharedConstants::filterText).toList();
        player.getTextFilter().processMessageBundle(lines).thenAcceptAsync(filtered -> {
            if (filtered.size()!=4 || !valid(player,sync,edit)
                    || !edit.text.equals(read(player,text.ship(),text.index(),edit.sign,true))) return;
            for (int i=0;i<4;i++) {
                var line = filtered.get(i);
                var safe = Component.literal(line.filteredOrEmpty());
                edit.sign.setMessage(i,player.isTextFilteringEnabled()?safe:Component.literal(line.raw()),safe);
            }
            edit.sign.setChanged();
            known.remove(text.index());
        },player.getServer());
    }

    void update(ShipyardProbe yard,SyncRun<ServerPlayer> run,Set<ServerPlayer> viewers,Set<ServerPlayer> fresh) {
        var chunk = yard.readyChunk();
        known.values().removeIf(SignBlockEntity::isRemoved);
        for (var entity : chunk.getBlockEntities().values()) {
            if (!(entity instanceof SignBlockEntity sign)) continue;
            int i = ShipAutomation.index(sign.getBlockPos());
            if (i<0) continue;
            boolean changed = known.put(i,sign)!=sign;
            for (var viewer : viewers) if (run.visible(viewer) && (changed || fresh.contains(viewer)))
                send(viewer,read(viewer,run.id(),i,sign,false));
        }
    }
}
