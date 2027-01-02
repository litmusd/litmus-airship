package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.WorldPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.*;

public final class ShipBlast {
    private ShipBlast() {}

    static void anchor(ShipInteractionContext ctx) {
        var yard = ctx.chunk().getLevel();
        var at = ctx.hit().getBlockPos();
        var point = ctx.pose().toWorld(new dev.litmus.airship.core.math.LocalPos(
                at.getX()-7.5,at.getY()-127.5,at.getZ()-7.5));
        if (!yard.removeBlock(at,false)) throw new IllegalArgumentException("Anchor unavailable");
        var world = ctx.player().level;
        world.explode(null,point.x(),point.y(),point.z(),5,false,Level.ExplosionInteraction.BLOCK);
        resolve(new Explosion(yard,null,at.getX()+.5,at.getY()+.5,at.getZ()+.5,5,true,
                yard.getGameRules().getBoolean(GameRules.RULE_BLOCK_EXPLOSION_DROP_DECAY)
                        ? Explosion.BlockInteraction.DESTROY_WITH_DECAY : Explosion.BlockInteraction.DESTROY));
    }

    // Vanilla owns the overworld blast. Only resolve structural damage a second time.
    public static void mirror(net.minecraft.world.entity.Entity tnt, double x, double y, double z,
                              float radius, Explosion.BlockInteraction interaction) {
        if (!(tnt instanceof PrimedTnt || tnt instanceof net.minecraft.world.entity.vehicle.MinecartTNT)
                || interaction==Explosion.BlockInteraction.KEEP) return;
        if (!(tnt.level instanceof ServerLevel world) || world.dimension()!=Level.OVERWORLD) return;
        var yard = world.getServer().getLevel(ShipyardLevel.KEY);
        if (yard==null) return;
        var run = ShipAutomation.run(yard);
        if (run==null) return;
        var p = ShipAutomation.pose(run).toLocal(new WorldPos(x,y,z));
        double reach = radius*2;
        if (Math.abs(p.x())>8+reach || Math.abs(p.z())>8+reach || p.y() < -reach || p.y()>4+reach) return;
        resolve(new Explosion(yard,null,p.x()+8,p.y()+128,p.z()+8,radius,false,interaction));
    }

    private static void resolve(Explosion blast) {
        blast.explode();
        blast.getToBlow().removeIf(at -> ShipAutomation.index(at)<0);
        blast.finalizeExplosion(false);
    }
}
