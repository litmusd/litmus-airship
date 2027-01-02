package dev.litmus.airship.fabric.entity;

import dev.litmus.airship.core.entity.ShipAttachment;
import dev.litmus.airship.core.entity.ShipAttachmentState;
import dev.litmus.airship.core.math.*;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import static dev.litmus.airship.core.math.ShipTolerances.SHAPE_EPSILON;

/** Collision for a free body. Contact alone does not bind its heading or position to the deck. */
public final class ShipExternalCollision {
    private ShipExternalCollision() {}
    /** Plan all pushes before moving anyone. A rejected pose must have no player side effects. */
    public static String guard(Iterable<ServerPlayer> viewers, Iterable<Mob> mobs, ShipPose before, ShipPose after,
            ShipCollisionService.BlocksAt blocks) {
        var planned = new java.util.HashMap<LivingEntity,WorldPos>();
        var bodies = new java.util.ArrayList<LivingEntity>();
        viewers.forEach(bodies::add);
        mobs.forEach(bodies::add);
        for (var entity : bodies) {
            var movement = ((ShipPlayerMovement.Holder)entity).airship$getMovement();
            if (!entity.isAlive() || entity.noPhysics || entity.isPassenger() || entity.isSleeping()
                    || entity.isSpectator() || entity.level.dimension()!=Level.OVERWORLD
                    || movement==null || !movement.external(entity)) continue;
            var body = new ShipCollisionService(blocks,entity.getBbWidth()*.5,entity.getBbHeight(),0);
            var start = new WorldPos(entity.getX(),entity.getY(),entity.getZ());
            var end = push(body,before,after,start,new LoadedTerrain(entity.level,
                    net.minecraft.world.phys.shapes.CollisionContext.of(entity)));
            if (end==null) return entity instanceof Player ? "player blocked by terrain" : "mob blocked by terrain";
            if (!start.equals(end)) planned.put(entity,end);
        }
        planned.forEach((entity,end) -> {
            if (entity instanceof ServerPlayer p)
                p.connection.teleport(end.x(),end.y(),end.z(),p.getYRot(),p.getXRot());
            else entity.setPos(end.x(),end.y(),end.z());
        });
        return null;
    }

    static WorldPos push(ShipCollisionService deck, ShipPose before, ShipPose after, WorldPos start,
            WorldBoundary.Cells terrain) {
        var q = before.toLocal(start);
        if (q.y()>=4.5 || q.y()+deck.height()<=0 || Math.max(Math.abs(q.x()),Math.abs(q.z()))>9)
            return start;
        var goal = after.toLocal(start);
        // Resolve the inverse motion of a stationary body in the moving hull's local frame.
        var relative = new LocalVec(goal.x()-q.x(),goal.y()-q.y(),goal.z()-q.z());
        var body = new ShipAttachment(ShipAttachmentState.SHIP_AIRBORNE,q);
        var result = deck.move(body,relative);
        if (!result.blockX() && !result.blockZ()) return start;
        var feet = result.attachment().feet();
        if (!deck.clear(feet)) return null;
        var end = after.toWorld(feet);
        var world = WorldBoundary.collect(start,end,deck.radius(),deck.height(),terrain);
        return world!=null && end.equals(world.clip(start,end,after)) ? end : null;
    }


    static boolean physical(Player p) {
        return p.level.dimension()==Level.OVERWORLD && p.isAlive() && !p.isSpectator()
                && !p.isPassenger() && !p.isSleeping() && !p.noPhysics;
    }

    public static Vec3 constrain(Entity entity, Vec3 delta) {
        if (!(entity instanceof net.minecraft.world.entity.LivingEntity player) || delta.lengthSqr()==0
                || player instanceof Player p && !physical(p) || player.isPassenger() || player.noPhysics) return delta;
        var movement = ((ShipPlayerMovement.Holder)entity).airship$getMovement();
        if (movement==null || !movement.external(player)) return delta;
        return movement.clipExternal(player,delta);
    }

    /** Vanilla may overwrite the result of move() with the packet endpoint, especially in creative. */
    public static boolean reject(ServerPlayer player, ServerboundMovePlayerPacket packet) {
        if (!packet.hasPosition()) return false;
        var request = new Vec3(packet.getX(player.getX())-player.getX(),
                packet.getY(player.getY())-player.getY(),packet.getZ(player.getZ())-player.getZ());
        var safe = constrain(player,request);
        if (safe.distanceToSqr(request)<=SHAPE_EPSILON*SHAPE_EPSILON) return false;
        player.connection.teleport(player.getX(),player.getY(),player.getZ(),player.getYRot(),player.getXRot());
        return true;
    }

    static Vec3 clip(ShipCollisionService deck, ShipPose pose, WorldPos start, Vec3 delta) {
        var q = pose.toLocal(start);
        var d = pose.toLocal(new WorldVec(delta.x,delta.y,delta.z));
        double edge = 8+deck.radius();
        if (Math.min(q.x(),q.x()+d.x())>edge || Math.max(q.x(),q.x()+d.x()) < -edge
                || Math.min(q.z(),q.z()+d.z())>edge || Math.max(q.z(),q.z()+d.z()) < -edge
                || Math.min(q.y(),q.y()+d.y())>4.5 || Math.max(q.y(),q.y()+d.y()) < -deck.height())
            return delta;
        // Sweep each axis with vanilla shapes. Split diagonal travel so it cannot skip a corner
        // by doing the entire vertical leg before entering the ship's footprint.
        double span = Math.max(Math.abs(d.y()),Math.max(Math.abs(d.x()),Math.abs(d.z())));
        int steps = Math.max(1,Math.min(128,(int)Math.ceil(span*8)));
        var step = new LocalVec(d.x()/steps,d.y()/steps,d.z()/steps);
        var feet = q;
        for (int i=0;i<steps;i++) {
            var body = new ShipAttachment(ShipAttachmentState.SHIP_AIRBORNE,feet);
            feet = deck.move(body,step).attachment().feet();
        }
        var actual = pose.toWorld(new LocalVec(feet.x()-q.x(),feet.y()-q.y(),feet.z()-q.z()));
        var result = new Vec3(actual.x(),actual.y(),actual.z());
        return result.distanceToSqr(delta)<=SHAPE_EPSILON*SHAPE_EPSILON ? delta : result;
    }
}
