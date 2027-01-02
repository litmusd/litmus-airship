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
}
