package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.fabric.sync.*;
import dev.litmus.airship.fabric.sync.ShipSyncCodec.Sample;
import java.util.*;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HullTest {
    final Sample start = new Sample(0,0,64,0,0);
    final AABB cube = new AABB(0,0,0,1,1,1);
    final Hull.Cells dock = (x,y,z) -> x==8 && y==64 && z==-3 ? List.of(cube) : List.of();

    @Test void contactTurnAndHole() {
        var boxes = List.of(new AABB(-8,0,-8,8,1,8));
        assertNull(Hull.check(boxes,start,start,dock));
        assertNotNull(Hull.check(boxes,start,new Sample(1,0,64,0,Math.PI/180),dock));
        assertNull(Hull.check(boxes,start,new Sample(1,-.125,64,0,0),dock));
        assertNull(Hull.check(List.of(new AABB(7,0,-1,8,1,1)),start,
                new Sample(1,.125,64,0,0),dock));
        assertNotNull(Hull.check(boxes,start,start,(x,y,z)->null));
    }

    @Test void thinObstacleBetweenEndpoints() {
        assertNotNull(Hull.check(List.of(new AABB(-.05,0,0,-.04,1,1)),start,
                new Sample(1,.125,64,0,0),(x,y,z)-> x==0 && y==64 && z==0
                        ? List.of(new AABB(.01,0,0,.03,1,1)) : List.of()));
    }

    @Test void rejectedStepPublishesHoldAndAllowsRetreat() {
        var run = new SyncRun<String>(start);
        var image = new ShipImage(new byte[1024]);
        run.guard((a,b,i)-> b.x()>0 || b.yaw()!=0 ? "dock" : null);
        run.run();
        run.tick(image);
        assertEquals(ProbeMotion.STILL,run.motion());
        assertEquals(0,run.sample().x());
        assertTrue(run.status().contains("blocked=dock"));
        run.yaw(90);
        run.tick(image);
        assertEquals(0,run.sample().yaw());
        run.shift(-1);
        for(int i=0;i<9;i++) run.tick(image);
        assertEquals(-1,run.sample().x());
        assertEquals(ProbeMotion.STILL,run.motion());
    }
}
