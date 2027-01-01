package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.collision.*;
import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.entity.LoadedTerrain;
import dev.litmus.airship.fabric.sync.*;
import dev.litmus.airship.fabric.sync.ShipSyncCodec.Sample;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Per-run local geometry. Only immutable boxes survive a tick, never world shapes. */
final class Hull {
    interface Cells { List<AABB> shapes(int x,int y,int z); }
    private ShipImage source;
    private List<AABB> boxes;

    static List<AABB> parts(int i, int state) {
        var pos = new BlockPos(i%16-8,i/256,i/16%16-8);
        return DeckPalette.state(state).getCollisionShape(EmptyBlockGetter.INSTANCE,pos)
                .toAabbs().stream().map(b -> b.move(pos)).toList();
    }

    String test(ServerLevel world, Sample from, Sample to, ShipImage image) {
        if (image != source) {
            var next = new ArrayList<AABB>();
            for (int i=0;i<ShipImage.SIZE;i++)
                if (image.get(i)!=ShipImage.AIR) next.addAll(parts(i,image.get(i)));
            boxes = next;
            source = image;
        }
        var terrain = new LoadedTerrain(world,CollisionContext.empty());
        return check(boxes,from,to,terrain::shapes);
    }

    static String check(List<AABB> boxes, Sample from, Sample to, Cells cells) {
        if (boxes.isEmpty()) return null;
        var first = new ShipPose(from.x(),from.y(),from.z(),from.yaw());
        AABB area = null;
        for (var box : boxes) {
            var bounds = bounds(box,first);
            area = area == null ? bounds : area.minmax(bounds);
        }
        boolean still = from.x()==to.x() && from.z()==to.z() && from.yaw()==to.yaw();
        // The maximum rim displacement of the probe is under .268 per tick.
        double margin = still ? 0 : .27;
        var scan = area.inflate(margin,0,margin);
        var obstacles = new ArrayList<AABB>();
        for (int x=(int)Math.floor(scan.minX)-1;x<=Math.ceil(scan.maxX);x++)
            for (int z=(int)Math.floor(scan.minZ)-1;z<=Math.ceil(scan.maxZ);z++)
                for (int y=(int)Math.floor(scan.minY)-1;y<=Math.ceil(scan.maxY);y++) {
                    var parts = cells.shapes(x,y,z);
                    if (parts==null) return "unloaded terrain";
                    for (var part : parts) {
                        var b = part.move(x,y,z);
                        if (b.intersects(scan)) obstacles.add(b);
                    }
                }
        if (obstacles.isEmpty()) return null;
        double turn = ShipTransform2D.shortestYawDelta(from.yaw(),to.yaw());
        var steps = new ArrayList<ShipPose>();
        if (still) steps.add(first);
        else for (int i=1;i<=16;i++) {
            double t = i/16.0;
            steps.add(new ShipPose(from.x()+t*(to.x()-from.x()),from.y(),
                    from.z()+t*(to.z()-from.z()),from.yaw()+turn*t));
        }
        for (var box : boxes) {
            var sweep = bounds(box,first).inflate(margin,0,margin);
            for (var obstacle : obstacles) {
                if (!sweep.intersects(obstacle)) continue;
                var local = convert(box);
                var world = convert(obstacle);
                for (var pose : steps)
                    if (Sat5Axis.test(OrientedBox2D.fromLocalAabb(local,pose),world).colliding())
                        return "terrain at " + obstacle.minX + "," + obstacle.minY + "," + obstacle.minZ;
            }
        }
        return null;
    }

    private static Aabb3d convert(AABB b) {
        return new Aabb3d(b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ);
    }

    private static AABB bounds(AABB b, ShipPose pose) {
        var box = OrientedBox2D.fromLocalAabb(convert(b),pose);
        var c = box.center();
        double dx = Math.abs(pose.cosYaw())*box.hx()+Math.abs(pose.sinYaw())*box.hz();
        double dz = Math.abs(pose.sinYaw())*box.hx()+Math.abs(pose.cosYaw())*box.hz();
        return new AABB(c.x()-dx,c.y()-box.hy(),c.z()-dz,c.x()+dx,c.y()+box.hy(),c.z()+dz);
    }
}
