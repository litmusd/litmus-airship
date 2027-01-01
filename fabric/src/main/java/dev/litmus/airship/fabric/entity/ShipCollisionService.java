package dev.litmus.airship.fabric.entity;

import dev.litmus.airship.core.entity.*;
import dev.litmus.airship.core.collision.*;
import dev.litmus.airship.fabric.sync.DeckPalette;
import dev.litmus.airship.core.math.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.*;
import static dev.litmus.airship.core.entity.ShipAttachmentState.*;
import static dev.litmus.airship.core.math.ShipTolerances.*;
import static net.minecraft.core.Direction.Axis.*;

/** Tick-local, dry fixture geometry. All boxes and displacements are in ship coordinates. */
public record ShipCollisionService(BlocksAt blocks, double radius, double height, double step) {
    @FunctionalInterface
    public interface BlocksAt {
        BlockState get(int x, int y, int z);
    }

    public record Result(ShipAttachment attachment, boolean blockX, boolean blockZ, boolean ceiling) {}

    private AABB box(LocalPos q) {
        return new AABB(q.x()-radius, q.y(), q.z()-radius, q.x()+radius, q.y()+height, q.z()+radius);
    }

    private List<VoxelShape> shapes(AABB area) {
        var result = new ArrayList<VoxelShape>();
        int minX = Math.max(-8, (int)Math.floor(area.minX - BROADPHASE_MARGIN));
        int minZ = Math.max(-8, (int)Math.floor(area.minZ - BROADPHASE_MARGIN));
        for (int x = minX; x <= 7 && x <= area.maxX + BROADPHASE_MARGIN; x++)
            for (int z = minZ; z <= 7 && z <= area.maxZ + BROADPHASE_MARGIN; z++)
                for (int y = 0; y <= 3 && y <= area.maxY + BROADPHASE_MARGIN; y++) {
                    if (y + 1.5 < area.minY - BROADPHASE_MARGIN) continue;
                    var state = blocks.get(x,y,z);
                    if (state.isAir()) continue;
                    // The palette encodes all neighbor-dependent fence and stair properties.
                    var shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, new BlockPos(x,y,z));
                    if (!shape.isEmpty()) result.add(shape.move(x,y,z));
                }
        return result;
    }

    private static boolean supported(AABB box, List<VoxelShape> shapes) {
        return Shapes.collide(Y, box, shapes, -CONTACT_SLOP) > -CONTACT_SLOP;
    }

    boolean clear(LocalPos feet) {
        var body = box(feet).deflate(SHAPE_EPSILON);
        for (var shape : shapes(body)) for (var part : shape.toAabbs())
            if (body.intersects(part)) return false;
        return true;
    }

    public boolean supports(LocalPos feet) {
        var box = box(feet);
        return supported(box, shapes(box));
    }

    /** Descending world feet must contact the same top face in both coordinate frames. */
    public ShipAttachment board(ShipPose pose, WorldPos end, double previousY) {
        double start = previousY - pose.wy();
        var p = pose.toLocal(end);
        if (start < 1-CONTACT_SLOP || p.y() > 4+CONTACT_SLOP || end.y() > previousY
                || Math.max(Math.abs(p.x()), Math.abs(p.z())) > 8+radius) return null;
        var sweep = box(p).expandTowards(0,start-p.y(),0);
        var nearby = shapes(sweep);
        double highest = Double.NEGATIVE_INFINITY;
        for (var shape : nearby) for (var b : shape.toAabbs()) {
            if (b.maxY <= highest || b.maxY <= 1 || b.maxY > start+CONTACT_SLOP
                    || b.maxY < p.y()-CONTACT_SLOP || b.maxX <= sweep.minX+SHAPE_EPSILON
                    || b.minX >= sweep.maxX-SHAPE_EPSILON || b.maxZ <= sweep.minZ+SHAPE_EPSILON
                    || b.minZ >= sweep.maxZ-SHAPE_EPSILON) continue;
            var local = new Aabb3d(b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ);
            double top = pose.wy()+b.maxY;
            var feet = new Aabb3d(end.x()-radius,top-CONTACT_SLOP,end.z()-radius,
                    end.x()+radius,top+CONTACT_SLOP,end.z()+radius);
            if (Sat5Axis.test(OrientedBox2D.fromLocalAabb(local,pose),feet).colliding())
                highest = b.maxY;
        }
        var hit = Double.isFinite(highest)
                ? new ShipAttachment(SUPPORTED,new LocalPos(p.x(),highest,p.z()))
                : new ShipPhysicsContext((x,z) -> DeckPalette.supportsPlayer(blocks.get(x,0,z)),radius)
                        .board(pose,end,previousY);
        if (hit == null) return null;
        var body = box(hit.feet()).deflate(SHAPE_EPSILON);
        for (var shape : nearby) for (var part : shape.toAabbs())
            if (body.intersects(part)) return null;
        return hit;
    }

    private static LocalVec slide(AABB box, List<VoxelShape> shapes, LocalVec request, double dy) {
        box = box.move(0,dy,0);
        double dx = request.x(), dz = request.z();
        // Resolve the larger component first, as vanilla does at corners.
        if (Math.abs(dx) < Math.abs(dz)) {
            dz = Shapes.collide(Z, box, shapes, dz);
            dx = Shapes.collide(X, box.move(0,0,dz), shapes, dx);
        } else {
            dx = Shapes.collide(X, box, shapes, dx);
            dz = Shapes.collide(Z, box.move(dx,0,0), shapes, dz);
        }
        return new LocalVec(dx,dy,dz);
    }

    private static double distanceSquared(LocalVec v) {
        return v.x()*v.x() + v.z()*v.z();
    }

    public Result move(ShipAttachment a, LocalVec request) {
        var q = a.feet();
        var start = box(q);
        var area = start.expandTowards(request.x(), request.y(), request.z()).expandTowards(0,step,0);
        var shapes = shapes(area);
        double dy = Shapes.collide(Y, start, shapes, request.y());
        var delta = slide(start, shapes, request, dy);
        if (a.state() == SUPPORTED && request.y() <= 0 && step > 0
                && distanceSquared(delta) < distanceSquared(request) && supported(start,shapes)) {
            double lift = Shapes.collide(Y, start, shapes, step);
            var raised = slide(start, shapes, request, lift);
            if (distanceSquared(raised) > distanceSquared(delta)) {
                var above = start.move(raised.x(),lift,raised.z());
                double down = Shapes.collide(Y, above, shapes, request.y()-lift);
                delta = new LocalVec(raised.x(),lift+down,raised.z());
            }
        }
        var end = new LocalPos(q.x()+delta.x(), q.y()+delta.y(), q.z()+delta.z());
        boolean outside = Math.max(Math.abs(end.x()),Math.abs(end.z())) > 8 + radius + DETACH_MARGIN
                || end.y() < 1 - DETACH_MARGIN;
        // A client may already have climbed a half step. Its positive Y displacement
        // still ends on a real support face. A jump has no support beneath the feet.
        var state = outside ? WORLD : supported(box(end),shapes)
                ? SUPPORTED : SHIP_AIRBORNE;
        return new Result(new ShipAttachment(state,end),
                Math.abs(delta.x()-request.x()) > SHAPE_EPSILON,
                Math.abs(delta.z()-request.z()) > SHAPE_EPSILON,
                request.y() > 0 && dy < request.y()-SHAPE_EPSILON);
    }
}
