package dev.litmus.airship.fabric.entity;

import dev.litmus.airship.core.collision.*;
import dev.litmus.airship.core.math.*;
import java.util.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import static dev.litmus.airship.core.math.ShipTolerances.*;
import static net.minecraft.core.Direction.Axis.*;

/** World collision boxes for one player's extra displacement after vanilla movement. */
record WorldBoundary(List<AABB> boxes, double radius, double height) {
    @FunctionalInterface
    interface Cells {
        /** Local block shapes. Null means unavailable. */
        List<AABB> shapes(int x, int y, int z);
    }

    static WorldBoundary collect(WorldPos from, WorldPos to, double radius, double height, Cells cells) {
        // Never scan an unbounded sweep after a teleport or malformed pose.
        if (Math.abs(from.x()-to.x()) > 4 || Math.abs(from.z()-to.z()) > 4
                || Math.abs(from.y()-to.y()) > 8) return null;
        double r = radius * 2 + BROADPHASE_MARGIN;
        var sweep = new AABB(from.x(),from.y(),from.z(),to.x(),to.y(),to.z())
                .expandTowards(0,height,0).inflate(r,BROADPHASE_MARGIN,r);
        var boxes = new ArrayList<AABB>();
        // Include blocks whose shapes extend past the cell, such as fences.
        for (int x = (int)Math.floor(sweep.minX)-1; x <= sweep.maxX+1; x++)
            for (int z = (int)Math.floor(sweep.minZ)-1; z <= sweep.maxZ+1; z++)
                for (int y = (int)Math.floor(sweep.minY)-1; y <= sweep.maxY+1; y++) {
                    var parts = cells.shapes(x,y,z);
                    if (parts == null) return null;
                    for (var part : parts) {
                        var box = part.move(x,y,z);
                        if (box.intersects(sweep)) boxes.add(box);
                    }
                }
        return new WorldBoundary(boxes,radius,height);
    }

    boolean supports(WorldPos p) {
        for (var b : boxes)
            if (Math.abs(p.y()-b.maxY) <= CONTACT_SLOP
                    && p.x()+radius > b.minX+SHAPE_EPSILON && p.x()-radius < b.maxX-SHAPE_EPSILON
                    && p.z()+radius > b.minZ+SHAPE_EPSILON && p.z()-radius < b.maxZ-SHAPE_EPSILON)
                return true;
        return false;
    }

    WorldPos clip(WorldPos from, WorldPos to, ShipPose pose) {
        if (boxes.isEmpty()) return to;
        var shapes = boxes.stream().map(Shapes::create).toList();
        var body = new AABB(from.x()-radius,from.y(),from.z()-radius,
                from.x()+radius,from.y()+height,from.z()+radius);
        double dy = Shapes.collide(Y,body,shapes,to.y()-from.y());
        if (Math.abs(from.y()+dy-to.y()) > SHAPE_EPSILON) return null;
        body = body.move(0,dy,0);
        double dx = Shapes.collide(X,body,shapes,to.x()-from.x());
        double dz = Shapes.collide(Z,body.move(dx,0,0),shapes,to.z()-from.z());
        var end = new WorldPos(from.x()+dx,to.y(),from.z()+dz);
        var local = pose.toLocal(end);
        var oriented = OrientedBox2D.fromLocalAabb(new Aabb3d(local.x()-radius,local.y(),local.z()-radius,
                local.x()+radius,local.y()+height,local.z()+radius),pose);
        var obstacles = boxes.stream().map(b ->
                new Aabb3d(b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ)).toList();
        var result = MultiBoxResolver.resolve(oriented,obstacles);
        var correction = result.totalCorrection();
        // Do not lift a rider through the ship or push beyond the region we checked.
        if (result.maxResidualPenetration() > CONTACT_SLOP || correction.y() != 0
                || Math.hypot(correction.x(),correction.z()) > radius * (2-Math.sqrt(2))) return null;
        dx += correction.x();
        dz += correction.z();
        var axisAligned = body.move(dx,0,dz).deflate(SHAPE_EPSILON);
        for (var b : boxes) if (axisAligned.intersects(b)) return null;
        if (Math.abs(from.x()+dx-to.x()) <= SHAPE_EPSILON
                && Math.abs(from.z()+dz-to.z()) <= SHAPE_EPSILON) return to;
        return new WorldPos(from.x()+dx,to.y(),from.z()+dz);
    }
}
