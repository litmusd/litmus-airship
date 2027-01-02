package dev.litmus.airship.fabric.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShipMobNavigationTest {
    @Test void routeAroundPenWithoutCrossingWallOrMissingFloor() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var deck = new ShipCollisionService((x,y,z) -> (y==0 && z!=2 || x==0 && z>=-1 ?
                Blocks.STONE : Blocks.AIR).defaultBlockState(),.3,1.9,.6);
        var start = new BlockPos(-2,1,0);
        var goal = new BlockPos(2,1,0);
        var path = ShipMobNavigation.route(deck,start,goal,false);
        assertEquals(8,path.size());
        assertTrue(path.contains(new BlockPos(0,1,-2)));
        assertTrue(ShipMobNavigation.route(deck,start,new BlockPos(1,1,3),false).isEmpty());
        assertTrue(ShipMobNavigation.route(deck,start,new BlockPos(0,1,0),false).isEmpty());
        assertEquals(1,ShipMobNavigation.route(deck,start,new BlockPos(0,1,0),true).size());
    }

    @Test void strollStaysInsidePenAndStopsWhenEnclosed() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var start = new BlockPos(0,1,0);
        var random = net.minecraft.util.RandomSource.create(42);
        for (int radius : new int[]{1,2}) {
            var deck = new ShipCollisionService((x,y,z) -> (y==0 ? Blocks.STONE :
                    Math.max(Math.abs(x),Math.abs(z))==radius ? Blocks.OAK_FENCE :
                    x==1 && z==0 ? Blocks.LAVA : Blocks.AIR).defaultBlockState(),.45,1.4,.6);
            for (int i=0;i<20;i++) {
                var goal = ShipMobNavigation.stroll(deck,start,10,random);
                if (radius==1) assertNull(goal);
                else {
                    assertNotNull(goal);
                    assertNotEquals(start,goal);
                    assertNotEquals(start.east(),goal);
                    assertTrue(Math.abs(goal.getX())<radius && Math.abs(goal.getZ())<radius);
                }
            }
        }
    }
}
