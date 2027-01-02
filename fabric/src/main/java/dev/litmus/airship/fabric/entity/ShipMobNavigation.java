package dev.litmus.airship.fabric.entity;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.sync.ShipTarget;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;

/** Local waypoints survive translation and rotation. Vanilla still selects targets and attacks. */
public final class ShipMobNavigation {
    private final Deque<BlockPos> path = new ArrayDeque<>();
    private BlockPos goal;
    private int retry;
    BlockPos job;

    private static boolean inside(BlockPos p) {
        return p.getX()>=-8 && p.getX()<8 && p.getZ()>=-8 && p.getZ()<8 && p.getY()>=0 && p.getY()<=4;
    }

    private static LocalPos center(BlockPos p) {
        return new LocalPos(p.getX()+.5,p.getY(),p.getZ()+.5);
    }

    private static boolean walkable(ShipCollisionService deck, BlockPos p) {
        if (!inside(p)) return false;
        if (p.getY()<4) {
            var state = deck.blocks().get(p.getX(),p.getY(),p.getZ());
            if (state.is(Blocks.LAVA) || state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)) return false;
        }
        return deck.clear(center(p)) && deck.supports(center(p));
    }

    static List<BlockPos> route(ShipCollisionService deck,BlockPos start,BlockPos goal,boolean adjacent) {
        if (!inside(start) || !inside(goal) || start.getY()!=goal.getY()) return List.of();
        var queue = new ArrayDeque<BlockPos>();
        var parent = new HashMap<BlockPos,BlockPos>();
        parent.put(start,start);
        queue.add(start);
        while (!queue.isEmpty()) {
            var p = queue.remove();
            if (p.equals(goal) || adjacent && p.distManhattan(goal)==1) {
                var result = new ArrayList<BlockPos>();
                for (;!p.equals(start);p=parent.get(p)) result.add(p);
                Collections.reverse(result);
                return result;
            }
            for (var dir : Direction.Plane.HORIZONTAL) {
                var next = p.relative(dir);
                if (parent.containsKey(next) || !walkable(deck,next)) continue;
                parent.put(next,p);
                queue.add(next);
            }
        }
        return List.of();
    }

    static BlockPos cell(ShipPose pose,Entity mob) {
        var p = pose.toLocal(new WorldPos(mob.getX(),mob.getY(),mob.getZ()));
        return BlockPos.containing(p.x(),p.y()+.001,p.z());
    }

    public static void steer(Mob mob) {
        var m = ((ShipPlayerMovement.Holder)mob).airship$getMovement();
        if (m==null || !m.supported() || m.navigation==null) return;
        var target = mob.getTarget();
        var nav = m.navigation;
        if (target==null && nav.job==null) return;
        long time = mob.level.getDayTime()%24000;
        if (target==null && (time<2000 || time>=9000)) return;
        var goal = target!=null ? cell(m.pose(),target) : nav.job;
        nav.follow(mob,m,goal,target==null);
    }

    private void follow(Mob mob,ShipPlayerMovement m,BlockPos destination,boolean adjacent) {
        var pose = m.pose();
        var start = cell(pose,mob);
        if (!inside(destination) || start.getY()!=destination.getY()) return;
        if (!destination.equals(goal) || mob.tickCount>=retry
                || !path.isEmpty() && !walkable(m.deck(),path.peek())) {
            path.clear();
            path.addAll(route(m.deck(),start,destination,adjacent));
            goal = destination;
            retry = mob.tickCount+20;
        }
        while (!path.isEmpty()) {
            var point = pose.toWorld(center(path.peek()));
            if (mob.distanceToSqr(point.x(),point.y(),point.z())>.09) {
                mob.getMoveControl().setWantedPosition(point.x(),point.y(),point.z(),1);
                return;
            }
            path.remove();
        }
    }

    public static boolean blocked(Mob mob, Entity victim) {
        var m = ((ShipPlayerMovement.Holder)mob).airship$getMovement();
        if (m==null || m.navigation==null) return false;
        var eye = mob.getEyePosition();
        var delta = victim.getEyePosition().subtract(eye);
        return ShipTarget.pick(m.pose(),eye,delta.normalize(),delta.length(),i -> {
            var p = ShipTarget.local(i);
            return m.deck().blocks().get(p.getX(),p.getY(),p.getZ());
        })!=null;
    }
}
