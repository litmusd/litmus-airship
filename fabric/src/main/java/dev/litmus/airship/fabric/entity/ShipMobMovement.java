package dev.litmus.airship.fabric.entity;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.sync.ProbeMotion;
import java.util.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** The server carries real overworld mobs. Vanilla retains AI, equipment and replication. */
public final class ShipMobMovement {
    private final Map<Mob,ShipPlayerMovement> nearby = new IdentityHashMap<>();
    private ShipPose previous;

    public Iterable<Mob> bodies() { return nearby.keySet(); }

    static float turn(ShipPose from, ShipPose to) {
        return (float)Math.toDegrees(ShipTransform2D.shortestYawDelta(from.yaw(),to.yaw()));
    }

    static boolean walking(Mob mob) {
        return !mob.isNoGravity() && !mob.isFallFlying() && !(mob instanceof FlyingMob)
                && !(mob instanceof FlyingAnimal flying && flying.isFlying());
    }

    public void clear() {
        nearby.keySet().forEach(m -> ((ShipPlayerMovement.Holder)m).airship$setMovement(null));
        nearby.clear();
        previous = null;
    }

    public void tick(Level world, ShipPose pose, ProbeMotion mode, ShipCollisionService.BlocksAt blocks) {
        var area = new AABB(pose.wx()-13,pose.wy()-5,pose.wz()-13,pose.wx()+13,pose.wy()+9,pose.wz()+13);
        var keep = new HashSet<Mob>();
        for (var mob : world.getEntitiesOfClass(Mob.class,area)) {
            if (!mob.isAlive() || mob.noPhysics || mob.isPassenger() || mob.isSleeping()) continue;
            var movement = nearby.computeIfAbsent(mob, m -> new ShipPlayerMovement());
            keep.add(mob);
            if (movement.navigation==null) movement.navigation = new ShipMobNavigation();
            ((ShipPlayerMovement.Holder)mob).airship$setMovement(movement);
            boolean riding = movement.supported();
            movement.prepare(mob,pose,mode,blocks);
            if (mob instanceof net.minecraft.world.entity.animal.WaterAnimal && movement.external(mob)) {
                var before = previous==null ? pose : previous;
                var pos = new WorldPos(mob.getX(),mob.getY(),mob.getZ());
                if (ShipPlayerMovement.depth(blocks,before.toLocal(pos),mob.getBbHeight(),
                        net.minecraft.world.level.material.Fluids.WATER)>0)
                    movement.launch(movement.deck(),before,pos);
            }
            movement.apply(mob);
            if (!movement.supported()) ShipMobNavigation.stop(mob);
            if (riding && previous!=null && movement.supported()) {
                float delta = turn(previous,pose);
                mob.setYRot(mob.getYRot()+delta);
                mob.yHeadRot += delta;
                mob.yBodyRot += delta;
            }
        }
        nearby.keySet().removeIf(m -> {
            if (keep.contains(m)) return false;
            ((ShipPlayerMovement.Holder)m).airship$setMovement(null);
            return true;
        });
        if (world instanceof net.minecraft.server.level.ServerLevel level) ShipVillagers.update(nearby,level);
        previous = pose;
    }
}
