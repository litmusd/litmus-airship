package dev.litmus.airship.fabric.entity;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.sync.ProbeMotion;
import java.util.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import static dev.litmus.airship.core.entity.ShipAttachmentState.*;

/** One run per side. Vanilla owns item identity, pickup, merging, gravity and lifetime. */
public final class ShipItemMovement {
    private final Map<UUID,ShipPlayerMovement> attached = new HashMap<>();
    private ShipPose previous;

    public void clear() {
        attached.clear();
        previous = null;
    }

    public void tick(Level world, ShipPose pose, ProbeMotion mode, ShipCollisionService.BlocksAt blocks) {
        var area = new AABB(pose.wx()-13,pose.wy()-4,pose.wz()-13,
                pose.wx()+13,pose.wy()+9,pose.wz()+13);
        var keep = new HashSet<UUID>();
        var before = previous==null ? pose : previous;
        for (var item : world.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,area,
                e -> e instanceof ItemEntity || e instanceof net.minecraft.world.entity.ExperienceOrb || e instanceof net.minecraft.world.entity.item.PrimedTnt)) {
            if (!item.isAlive() || item.isPassenger() || item.noPhysics || item.isInWater()
                    || item.isInLava() || item.isNoGravity() || item.tickCount==0) continue;
            var deck = new ShipCollisionService(blocks,item.getBbWidth()*.5,item.getBbHeight(),0);
            var m = attached.get(item.getUUID());
            if (m==null) {
                m = new ShipPlayerMovement();
                if (item.tickCount==1 && !item.isOnGround())
                    m.launch(deck,before,new WorldPos(item.xo,item.yo,item.zo));
            }
            var end = new WorldPos(item.getX(),item.getY(),item.getZ());
            var next = m.advance(deck,pose,end,item.yo,new LoadedTerrain(world,CollisionContext.of(item)));
            if (next==null) continue;
            var p = m.projected();
            item.setPos(p.x(),p.y(),p.z());
            boolean grounded = next.state()==SUPPORTED || m.docked();
            item.setOnGround(grounded);
            if (grounded) item.fallDistance = 0;
            var v = item.getDeltaMovement();
            var local = pose.toLocal(new WorldVec(v.x,v.y,v.z));
            var hit = m.collision();
            // Vanilla already applied air drag. Apply the additional solid floor friction once.
            double drag = grounded ? .6 : 1;
            double dx = hit!=null && hit.blockX() ? 0 : local.x()*drag;
            double dz = hit!=null && hit.blockZ() ? 0 : local.z()*drag;
            double dy = grounded && v.y<0 || hit!=null && hit.ceiling() && v.y>0 ? 0 : v.y;
            if (grounded && dx*dx+dz*dz < 1e-5) dx = dz = 0;
            if (next.state()==WORLD && !m.docked()) {
                var released = next.release(ShipPlayerMovement.motion(before,pose,mode),new LocalVel(dx,dy,dz));
                item.setDeltaMovement(released.x(),released.y(),released.z());
            } else {
                var velocity = pose.toWorld(new LocalVec(dx,dy,dz));
                item.setDeltaMovement(velocity.x(),velocity.y(),velocity.z());
            }
            if (next.state()!=WORLD) {
                attached.put(item.getUUID(),m);
                keep.add(item.getUUID());
            }
        }
        attached.keySet().retainAll(keep);
        previous = pose;
    }
}
