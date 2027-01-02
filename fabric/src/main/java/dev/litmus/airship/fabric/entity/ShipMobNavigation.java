package dev.litmus.airship.fabric.entity;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.sync.ShipTarget;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.phys.Vec3;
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
        var parent = search(deck,start,goal,adjacent,16);
        var end = goal;
        if (adjacent) {
            end = parent.keySet().stream().filter(p -> p.distManhattan(goal)==1).findFirst().orElse(null);
        }
        if (end==null || !parent.containsKey(end)) return List.of();
        var result = new ArrayList<BlockPos>();
        for (var p=end;!p.equals(start);p=parent.get(p)) result.add(p);
        Collections.reverse(result);
        return result;
    }

    /** Discovery order gives shortest routes. A null goal explores the whole reachable area. */
    private static Map<BlockPos,BlockPos> search(ShipCollisionService deck,BlockPos start,
                                                BlockPos goal,boolean adjacent,int range) {
        var queue = new ArrayDeque<BlockPos>();
        var parent = new LinkedHashMap<BlockPos,BlockPos>();
        parent.put(start,start);
        queue.add(start);
        while (!queue.isEmpty()) {
            var p = queue.remove();
            if (goal!=null && (adjacent ? p.distManhattan(goal)==1 : p.equals(goal))) break;
            for (var dir : Direction.Plane.HORIZONTAL) {
                var next = p.relative(dir);
                if (Math.abs(next.getX()-start.getX())>range || Math.abs(next.getZ()-start.getZ())>range
                        || parent.containsKey(next) || !walkable(deck,next)) continue;
                parent.put(next,p);
                queue.add(next);
            }
        }
        return parent;
    }

    static BlockPos cell(ShipPose pose,Entity mob) {
        var p = pose.toLocal(new WorldPos(mob.getX(),mob.getY(),mob.getZ()));
        return BlockPos.containing(p.x(),p.y()+.001,p.z());
    }

    static BlockPos stroll(ShipCollisionService deck, BlockPos start, int range, RandomSource random) {
        if (!inside(start)) return null;
        var reachable = search(deck,start,null,false,range).keySet();
        if (reachable.size()==1) return null;
        return reachable.stream().skip(1+random.nextInt(reachable.size()-1)).findFirst().orElseThrow();
    }

    private static ShipPlayerMovement walking(Mob mob) {
        var m = ((ShipPlayerMovement.Holder)mob).airship$getMovement();
        return m!=null && m.supported() && m.navigation!=null && mob.getNavigation() instanceof GroundPathNavigation
                && ShipMobMovement.walking(mob) && !mob.isPassenger() ? m : null;
    }

    /** Off deck, leave vanilla in charge. An enclosed mob has no destination. */
    public static void randomPosition(Mob mob,int range,java.util.function.Consumer<Vec3> result) {
        var m = walking(mob);
        if (m==null) return;
        var start = cell(m.pose(),mob);
        var destination = stroll(m.deck(),start,range,mob.getRandom());
        if (destination==null) {
            result.accept(null);
            return;
        }
        var point = m.pose().toWorld(center(destination));
        result.accept(new Vec3(point.x(),point.y(),point.z()));
    }

    private BlockPos request;
    private double speed;
    private boolean adjacentGoal;
    private int expires; // Bound stalled goals even when another entity blocks the route.

    public static boolean active(Mob mob) {
        var m = walking(mob);
        return m!=null && m.navigation.request!=null;
    }

    public static void stop(Mob mob) {
        var m = ((ShipPlayerMovement.Holder)mob).airship$getMovement();
        if (m!=null && m.navigation!=null) m.navigation.request = null;
    }

    private boolean working(Mob mob) {
        long time = mob.level.getDayTime()%24000;
        return job!=null && time>=2000 && time<9000;
    }

    /** Null leaves off-ship navigation untouched. */
    public static Boolean move(Mob mob,double x,double y,double z,double speed) {
        var m = walking(mob);
        if (m==null) return null;
        var nav = m.navigation;
        if (mob.getTarget()!=null || nav.working(mob)) return null;
        var local = m.pose().toLocal(new WorldPos(x,y,z));
        var destination = BlockPos.containing(local.x(),local.y()+.001,local.z());
        if (!destination.equals(nav.request)) {
            nav.request = destination;
            nav.expires = mob.tickCount+400;
        }
        nav.speed = speed;
        if (!nav.plan(mob,m,destination,false)) nav.request = null;
        return nav.request!=null;
    }

    public static void steer(Mob mob) {
        var m = ((ShipPlayerMovement.Holder)mob).airship$getMovement();
        if (m==null || !m.supported() || m.navigation==null) return;
        var target = mob.getTarget();
        var nav = m.navigation;
        boolean work = target==null && nav.working(mob);
        if (target!=null || work || mob.tickCount>=nav.expires) nav.request = null;
        var destination = target!=null ? cell(m.pose(),target) : work ? nav.job : nav.request;
        if (destination==null) return;
        if (nav.plan(mob,m,destination,work)) {
            while (!nav.path.isEmpty()) {
                var point = m.pose().toWorld(center(nav.path.peek()));
                if (mob.distanceToSqr(point.x(),point.y(),point.z())>.09) {
                    mob.getMoveControl().setWantedPosition(point.x(),point.y(),point.z(),
                            nav.request==null ? 1 : nav.speed);
                    return;
                }
                nav.path.remove();
            }
        }
        nav.request = null;
    }

    private boolean plan(Mob mob,ShipPlayerMovement m,BlockPos destination,boolean adjacent) {
        var start = cell(m.pose(),mob);
        if (!inside(destination) || start.getY()!=destination.getY()) return false;
        if (!destination.equals(goal) || adjacentGoal!=adjacent || mob.tickCount>=retry
                || !path.isEmpty() && path.peek().distManhattan(start)>1
                || !path.isEmpty() && !walkable(m.deck(),path.peek())) {
            path.clear();
            path.addAll(route(m.deck(),start,destination,adjacent));
            goal = destination;
            adjacentGoal = adjacent;
            retry = mob.tickCount+20;
        }
        return !path.isEmpty();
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
