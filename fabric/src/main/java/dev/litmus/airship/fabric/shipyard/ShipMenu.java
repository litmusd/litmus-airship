package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.sync.ShipSyncCodec.Sample;
import dev.litmus.airship.fabric.sync.ShipTarget;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import dev.litmus.airship.fabric.sync.DeckPalette;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Attached only to a menu opened by a verified ship hit. Never shared between players. */
public final class ShipMenu {
    public interface Holder {
        void airship$bind(ShipMenu menu);
    }

    private final ServerPlayer owner;
    private final SyncRun<ServerPlayer> run;
    private final int index;
    private final Block block;
    private final BlockEntity entity;
    private final BlockState opened;
    private final int mate;
    private final BlockEntity other;

    ShipMenu(ServerPlayer owner, SyncRun<ServerPlayer> run, int index, Block block, BlockEntity entity) {
        this.owner = owner;
        this.run = run;
        this.index = index;
        this.block = block;
        this.entity = entity;
        opened = DeckPalette.state(run.image().get(index));
        mate = ShipBuildPlan.partner(index,opened);
        other = mate<0 || entity==null || entity.getLevel()==null ? null :
                entity.getLevel().getBlockEntity(entity.getBlockPos().relative(ChestBlock.getConnectedDirection(opened)));
    }

    static boolean withinReach(Sample sample, int index, WorldPos player) {
        var p = ShipTarget.local(index);
        var pose = new ShipPose(sample.x(),sample.y(),sample.z(),sample.yaw());
        var center = pose.toWorld(new LocalPos(p.getX()+.5,p.getY()+.5,p.getZ()+.5));
        double dx = center.x()-player.x(), dy = center.y()-player.y(), dz = center.z()-player.z();
        return dx*dx+dy*dy+dz*dz<=64;
    }

    public boolean valid(Player player) {
        if (player!=owner || !owner.isAlive() || owner.hasDisconnected() || owner.isSpectator()
                || owner.level!=owner.getServer().overworld() || !run.visible(owner)
                || !withinReach(run.sample(),index,new WorldPos(owner.getX(),owner.getY(),owner.getZ()))) return false;
        var level = owner.getServer().getLevel(ShipyardLevel.KEY);
        if (level==null) return false;
        var yard = ShipyardProbe.of(level);
        if (!yard.ready()) return false;
        var chunk = yard.readyChunk();
        var pos = SyncDeckFixture.position(chunk,index);
        var state = chunk.getBlockState(pos);
        if (block instanceof AnvilBlock) return state.getBlock() instanceof AnvilBlock;
        if (opened.getBlock() instanceof ChestBlock && state!=opened) return false;
        if (mate>=0 && (other==null || other.isRemoved()
                || chunk.getBlockEntity(SyncDeckFixture.position(chunk,mate))!=other)) return false;
        return state.is(block) && (!block.defaultBlockState().hasBlockEntity()
                || entity!=null && !entity.isRemoved() && chunk.getBlockEntity(pos)==entity);
    }
}
