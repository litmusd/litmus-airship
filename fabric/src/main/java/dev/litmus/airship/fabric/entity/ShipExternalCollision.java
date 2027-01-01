package dev.litmus.airship.fabric.entity;

import dev.litmus.airship.core.entity.ShipAttachment;
import dev.litmus.airship.core.entity.ShipAttachmentState;
import dev.litmus.airship.core.math.*;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import static dev.litmus.airship.core.math.ShipTolerances.SHAPE_EPSILON;

/** Collision for a free body. Contact alone does not bind its heading or position to the deck. */
public final class ShipExternalCollision {
    private ShipExternalCollision() {}

    static boolean physical(Player p) {
        return p.level.dimension()==Level.OVERWORLD && p.isAlive() && !p.isSpectator()
                && !p.isPassenger() && !p.isSleeping() && !p.noPhysics;
    }

    public static Vec3 constrain(Entity entity, Vec3 delta) {
        if (!(entity instanceof Player player) || !physical(player) || delta.lengthSqr()==0) return delta;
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
