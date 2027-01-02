package dev.litmus.airship.fabric.sync;

import dev.litmus.airship.core.math.*;
import net.minecraft.core.*;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A hit in the local 16 x 4 x 16 volume. No storage coordinates on the wire. */
public record ShipTarget(int index, Direction face, double distance) {
    public interface Cells { BlockState read(int index); }

    public static BlockPos local(int i) {
        return new BlockPos(i%16-8,i/256,i/16%16-8);
    }

    public int adjacent() {
        var p = local(index).relative(face);
        if (p.getX() < -8 || p.getX()>7 || p.getZ() < -8 || p.getZ()>7
                || p.getY()<0 || p.getY()>3) return -1;
        return ShipImage.index(p.getX(),p.getY(),p.getZ());
    }

    public static ShipTarget pick(ShipPose pose, Vec3 eye, Vec3 look, double reach, Cells blocks) {
        return pick(pose,eye,look,reach,blocks,false);
    }

    public static ShipTarget pick(ShipPose pose, Vec3 eye, Vec3 look, double reach, Cells blocks, boolean source) {
        var p = pose.toLocal(new WorldPos(eye.x,eye.y,eye.z));
        var v = pose.toLocal(new WorldVec(look.x,look.y,look.z));
        var start = new Vec3(p.x(),p.y(),p.z());
        var end = start.add(v.x()*reach,v.y()*reach,v.z()*reach);
        var area = new net.minecraft.world.phys.AABB(start,end).inflate(.001);
        ShipTarget best = null;
        for (int y=Math.max(0,(int)Math.floor(area.minY));y<=Math.min(3,area.maxY);y++)
            for (int z=Math.max(-8,(int)Math.floor(area.minZ));z<=Math.min(7,area.maxZ);z++)
                for (int x=Math.max(-8,(int)Math.floor(area.minX));x<=Math.min(7,area.maxX);x++) {
                    int i = ShipImage.index(x,y,z);
                    var state = blocks.read(i);
                    if (state.isAir()) continue;
                    var pos = local(i);
                    var shape = source && state.getFluidState().isSource()
                            ? net.minecraft.world.phys.shapes.Shapes.block() : state.getShape(EmptyBlockGetter.INSTANCE,pos);
                    var hit = shape.clip(start,end,pos);
                    if (hit == null) continue;
                    double distance = start.distanceTo(hit.getLocation());
                    if (best == null || distance < best.distance)
                        best = new ShipTarget(i,hit.getDirection(),distance);
                }
        return best;
    }
}
