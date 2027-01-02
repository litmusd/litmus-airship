package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.fabric.sync.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static dev.litmus.airship.fabric.sync.ShipImage.index;
import static net.minecraft.core.Direction.*;

class ShipBuildPlanTest {
    @BeforeAll static void init() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private final int floor = index(0,0,0), base = index(0,1,0);
    private ShipImage image = flat();
    private static ShipImage flat() {
        int[] ids = new int[1024];
        java.util.Arrays.fill(ids,256,1024,ShipImage.AIR);
        return new ShipImage(ids);
    }

    private BlockState place(int i, Direction face, Block material, double y, Direction facing) {
        var plan = ShipBuildPlan.place(image,new ShipTarget(i,face,1),material.defaultBlockState(),y,facing);
        image = plan.image();
        return DeckPalette.state(image.get(plan.target()));
    }

    @Test void rotatedSensorRejectsBroadphaseCorners() {
        var pose = new dev.litmus.airship.core.math.ShipPose(0,1,0,Math.PI/4);
        var plate = new net.minecraft.world.phys.AABB(-.4,0,-.4,.4,.25,.4);
        assertTrue(ShipAutomation.intersects(plate,pose,new net.minecraft.world.phys.AABB(.4,1,0,.5,2,.1)));
        assertFalse(ShipAutomation.intersects(plate,pose,new net.minecraft.world.phys.AABB(.4,1,.4,.5,2,.5)));
    }

    @Test void removeSignalSupports() {
        for (var block : java.util.List.of(Blocks.REPEATER,Blocks.REDSTONE_WIRE,Blocks.COMPARATOR,
                Blocks.STONE_PRESSURE_PLATE,Blocks.OAK_PRESSURE_PLATE,Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE,
                Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE)) {
            var next = ShipBuildPlan.change(image,base,block.defaultBlockState()).image();
            assertEquals(ShipImage.AIR,ShipBuildPlan.remove(next,floor).image().get(base));
        }
        place(floor,UP,Blocks.STONE,1,NORTH);
        assertTrue(place(base,EAST,Blocks.REDSTONE_TORCH,1.5,NORTH).is(Blocks.REDSTONE_WALL_TORCH));
        image = ShipBuildPlan.change(image,base-1,Blocks.STONE_BUTTON.defaultBlockState()
                .setValue(ButtonBlock.FACING,WEST)).image();
        assertEquals(3,ShipBuildPlan.remove(image,base).changed().size());
    }

    @Test void pairsStayInsideAndRemoveTogether() {
        var bed = Blocks.BLUE_BED.defaultBlockState().setValue(BedBlock.FACING,EAST);
        assertThrows(IllegalArgumentException.class,()->ShipBuildPlan.change(image,index(7,1,0),bed));
        var built = ShipBuildPlan.change(image,base,bed).image();
        assertEquals(BedPart.HEAD,DeckPalette.state(built.get(base+1)).getValue(BedBlock.PART));
        assertEquals(ShipImage.AIR,ShipBuildPlan.remove(built,base+1).image().get(base));
        var plant = ShipBuildPlan.change(image,base,Blocks.SUNFLOWER.defaultBlockState()).image();
        assertEquals(ShipImage.AIR,ShipBuildPlan.remove(plant,base+256).image().get(base));
    }

    @Test void standingWallAndHangingSupport() {
        assertTrue(place(floor,UP,Blocks.COBBLESTONE,1,NORTH).is(Blocks.COBBLESTONE));
        assertTrue(place(base,UP,Blocks.TORCH,2,NORTH).is(Blocks.TORCH));
        var wall = place(base,EAST,Blocks.TORCH,1.5,NORTH);
        assertTrue(wall.is(Blocks.WALL_TORCH));
        assertEquals(EAST,wall.getValue(WallTorchBlock.FACING));
        assertTrue(wall.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,
                net.minecraft.core.BlockPos.ZERO).isEmpty());
        var removed = ShipBuildPlan.remove(image,base);
        assertEquals(3,removed.changed().size());
        assertEquals(ShipImage.AIR,removed.image().get(base+1));
        assertEquals(ShipImage.AIR,removed.image().get(base+256));
        image = removed.image();
        place(floor,UP,Blocks.STONE,1,NORTH);
        place(base,UP,Blocks.STONE,2,NORTH);
        place(base+256,EAST,Blocks.STONE,2.5,NORTH);
        assertTrue(place(base+257,DOWN,Blocks.LANTERN,2,NORTH).getValue(LanternBlock.HANGING));
        assertEquals(2,ShipBuildPlan.remove(image,base+257).changed().size());
    }

    @Test void slabMergeAndUnsupportedLights() {
        assertEquals(SlabType.BOTTOM,place(floor,UP,Blocks.STONE_SLAB,1,NORTH).getValue(SlabBlock.TYPE));
        assertThrows(IllegalArgumentException.class,()->place(base,UP,Blocks.TORCH,1.5,NORTH));
        assertEquals(SlabType.DOUBLE,place(base,UP,Blocks.STONE_SLAB,1.5,NORTH).getValue(SlabBlock.TYPE));
        assertFalse(place(base,UP,Blocks.LANTERN,2,NORTH).getValue(LanternBlock.HANGING));
        assertThrows(IllegalArgumentException.class,()->place(floor,DOWN,Blocks.STONE,0,NORTH));
        assertThrows(IllegalArgumentException.class,()->place(base,EAST,Blocks.COMMAND_BLOCK,1.5,NORTH));
    }

    @Test void axesStairCornersAndFenceConnections() {
        place(floor,UP,Blocks.STONE,1,NORTH);
        assertEquals(Axis.X,place(base,EAST,Blocks.OAK_LOG,1.6,NORTH).getValue(RotatedPillarBlock.AXIS));
        var stair = place(base,WEST,Blocks.OAK_STAIRS,1.8,NORTH);
        assertEquals(Half.TOP,stair.getValue(StairBlock.HALF));
        assertEquals(NORTH,stair.getValue(StairBlock.FACING));
        place(base-1,NORTH,Blocks.OAK_STAIRS,1.8,EAST);
        assertEquals(StairsShape.OUTER_RIGHT,DeckPalette.state(image.get(base-1)).getValue(StairBlock.SHAPE));
        place(base,SOUTH,Blocks.OAK_FENCE,1.5,EAST);
        place(base+16,EAST,Blocks.OAK_FENCE,1.5,EAST);
        assertTrue(DeckPalette.state(image.get(base+16)).getValue(FenceBlock.EAST));
        assertFalse(DeckPalette.state(ShipBuildPlan.remove(image,base+17).image().get(base+16))
                .getValue(FenceBlock.EAST));
    }

    @Test void doorPairAndAttachedSwitch() {
        var door = Blocks.OAK_DOOR.defaultBlockState();
        var installed = ShipBuildPlan.change(image,base,door);
        assertEquals(2,installed.changed().size());
        assertEquals(DoubleBlockHalf.UPPER,DeckPalette.state(installed.image().get(base+256)).getValue(DoorBlock.HALF));
        for (int i : new int[]{base,base+256})
            assertEquals(image.get(base),ShipBuildPlan.remove(installed.image(),i).image().get(base));
        assertEquals(3,ShipBuildPlan.remove(installed.image(),floor).changed().size());
        assertThrows(IllegalArgumentException.class,()->ShipBuildPlan.change(image,base+512,door));
        var lever = Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE,AttachFace.FLOOR);
        var switched = ShipBuildPlan.change(image,base,lever);
        assertEquals(2,ShipBuildPlan.remove(switched.image(),floor).changed().size());
        assertTrue(DeckPalette.usable(lever));
        assertTrue(DeckPalette.editable(Blocks.REDSTONE_LAMP.defaultBlockState()));
        assertTrue(DeckPalette.usable(Blocks.TNT.defaultBlockState()));
    }

    @Test void anvilsNeedStableFloorAndDetachOnSupportLoss() {
        for (var block : java.util.List.of(Blocks.ANVIL,Blocks.CHIPPED_ANVIL,Blocks.DAMAGED_ANVIL)) {
            var state = block.defaultBlockState();
            assertTrue(DeckPalette.usable(state));
            assertThrows(IllegalArgumentException.class,()->ShipBuildPlan.change(image,base+256,state));
            var installed = ShipBuildPlan.change(image,base,state);
            var removed = ShipBuildPlan.remove(installed.image(),floor);
            assertEquals(ShipImage.AIR,removed.image().get(base));
        }
    }

    @Test void chestPairIsReciprocalAndNeverWraps() {
        var single = Blocks.CHEST.defaultBlockState();
        for (var face : Direction.Plane.HORIZONTAL) {
            var half = single.setValue(ChestBlock.FACING,face).setValue(ChestBlock.TYPE,ChestType.LEFT);
            int other = ShipBuildPlan.partner(base,half);
            var first = ShipBuildPlan.change(image,other,single.setValue(ChestBlock.FACING,face));
            var pair = ShipBuildPlan.change(first.image(),base,half);
            assertEquals(2,pair.changed().size());
            assertEquals(base,ShipBuildPlan.partner(other,DeckPalette.state(pair.image().get(other))));
            var split = ShipBuildPlan.remove(pair.image(),base);
            assertEquals(first.image().get(other),split.image().get(other));
            assertThrows(IllegalArgumentException.class,()->ShipBuildPlan.change(image,base,half));
        }
        var east = single.setValue(ChestBlock.FACING,NORTH).setValue(ChestBlock.TYPE,ChestType.LEFT);
        assertThrows(IllegalArgumentException.class,()->ShipBuildPlan.partner(index(7,1,0),east));
    }
}
