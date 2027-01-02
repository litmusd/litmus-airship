package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.core.collision.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import java.util.List;
import dev.litmus.airship.fabric.sync.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** The development ship occupies chunk (0,0), layers 128 through 131. */
public final class ShipAutomation {
    private ShipAutomation() {}

    static int index(BlockPos p) {
        int x = p.getX(), y = p.getY()-128, z = p.getZ();
        return x<0 || x>=16 || y<0 || y>=4 || z<0 || z>=16 ? -1 : (y*16+z)*16+x;
    }

    static SyncRun<ServerPlayer> run(ServerLevel level) {
        var yard = ShipyardProbe.of(level);
        return yard.ready() ? yard.sync.currentRun() : null;
    }

    static ShipPose pose(SyncRun<ServerPlayer> run) {
        var s = run.sample();
        return new ShipPose(s.x(),s.y(),s.z(),s.yaw());
    }

    // A scheduled pulse may arrive long after a player last touched the circuit.
    public static boolean blockedDoor(Level level, BlockPos pos, BlockState state) {
        if (level.dimension()!=ShipyardLevel.KEY || !(level instanceof ServerLevel yard) || index(pos)<0)
            return false;
        var run = run(yard);
        if (run==null) return false;
        var lower = state.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER ? pos : pos.below();
        boolean powered = level.hasNeighborSignal(lower) || level.hasNeighborSignal(lower.above());
        if (powered==state.getValue(DoorBlock.POWERED) || powered==state.getValue(DoorBlock.OPEN)) return false;
        var world = yard.getServer().overworld();
        var terrain = new dev.litmus.airship.fabric.entity.LoadedTerrain(world,
                net.minecraft.world.phys.shapes.CollisionContext.empty());
        for (var part : new BlockPos[]{lower,lower.above()}) {
            int i = index(part);
            if (i<0 || !level.getBlockState(part).is(state.getBlock())) return true;
            int code = DeckPalette.index(level.getBlockState(part).setValue(DoorBlock.OPEN,powered));
            if (!ShipEditor.clear(world,pose(run),i,code)
                    || Hull.check(Hull.parts(i,code),run.sample(),run.sample(),terrain::shapes)!=null) return true;
        }
        return false;
    }

    static boolean intersects(AABB local, ShipPose pose, AABB entity) {
        var plate = OrientedBox2D.fromLocalAabb(new Aabb3d(local.minX,local.minY,local.minZ,
                local.maxX,local.maxY,local.maxZ),pose);
        return Sat5Axis.test(plate,new Aabb3d(entity.minX,entity.minY,entity.minZ,
                entity.maxX,entity.maxY,entity.maxZ)).colliding();
    }

    public static List<Entity> all(Level level, Entity excluded, AABB area) {
        if (level.dimension()!=ShipyardLevel.KEY) return level.getEntities(excluded,area);
        return entities(level,Entity.class,area);
    }

    public static <T extends Entity> List<T> effect(Level level, Class<T> type, AABB area) {
        if (!(level instanceof ServerLevel yard) || level.dimension()!=ShipyardLevel.KEY)
            return level.getEntitiesOfClass(type,area);
        var run = run(yard);
        if (run==null) return List.of();
        var p = pose(run);
        var local = area.move(-8,-128,-8);
        var c = local.getCenter();
        var center = p.toWorld(new LocalPos(c.x,c.y,c.z));
        var broad = AABB.ofSize(new net.minecraft.world.phys.Vec3(center.x(),center.y(),center.z()),
                local.getXsize()+local.getZsize(),local.getYsize(),local.getXsize()+local.getZsize());
        return yard.getServer().overworld().getEntitiesOfClass(type,broad,
                e -> !e.isSpectator() && intersects(local,p,e.getBoundingBox()));
    }

    public static BlockPos effectPosition(net.minecraft.world.entity.player.Player player,Level level) {
        if (!(level instanceof ServerLevel yard) || level.dimension()!=ShipyardLevel.KEY) return player.blockPosition();
        var run = run(yard);
        if (run==null) return player.blockPosition();
        var p = pose(run).toLocal(new WorldPos(player.getX(),player.getY(),player.getZ()));
        return BlockPos.containing(p.x()+8,p.y()+128,p.z()+8);
    }

    public static <T extends Entity> List<T> carts(Level level, Class<T> type, AABB area,
                                                  java.util.function.Predicate<? super T> filter) {
        if (level.dimension()!=ShipyardLevel.KEY) return level.getEntitiesOfClass(type,area,filter);
        return entities(level,type,area).stream().filter(filter).toList();
    }

    public static <T extends Entity> List<T> entities(Level level, Class<T> type, AABB area) {
        if (level.dimension()!=ShipyardLevel.KEY || !(level instanceof ServerLevel yard)
                || index(BlockPos.containing(area.getCenter()))<0) return level.getEntitiesOfClass(type,area);
        var run = run(yard);
        if (run==null) return List.of();
        var local = area.move(-8,-128,-8);
        var pose = pose(run);
        var center = local.getCenter();
        var point = pose.toWorld(new LocalPos(center.x,center.y,center.z));
        var broad = AABB.ofSize(new net.minecraft.world.phys.Vec3(point.x(),point.y(),point.z()),2,1,2);
        return yard.getServer().overworld().getEntitiesOfClass(type,broad,
                e -> !e.isSpectator() && intersects(local,pose,e.getBoundingBox()));
    }

    // Only synthesize entry. Vanilla scheduled ticks handle rechecks and release.
    static void pressPlates(LevelChunk chunk, SyncRun<ServerPlayer> run) {
        var image = run.image();
        if (image==null) return;
        for (int i=0;i<ShipImage.SIZE;i++) {
            var contact = DeckPalette.state(image.get(i));
            if (contact.is(Blocks.TRIPWIRE) || contact.is(Blocks.POWDER_SNOW)
                    || contact.getBlock() instanceof net.minecraft.world.level.block.CampfireBlock || contact.is(Blocks.CACTUS) || contact.is(Blocks.MAGMA_BLOCK)
                    || contact.is(Blocks.SWEET_BERRY_BUSH) || contact.is(Blocks.COBWEB)) {
                var pos = SyncDeckFixture.position(chunk,i);
                for (var e : entities(chunk.getLevel(),Entity.class,new AABB(pos).inflate(0,.02,0))) {
                    if (contact.is(Blocks.MAGMA_BLOCK)) {
                        if (e.getY()>=pose(run).wy()+i/256+1) contact.getBlock().stepOn(chunk.getLevel(),pos,contact,e);
                    } else contact.entityInside(chunk.getLevel(),pos,e);
                }
            }
            if (DeckPalette.state(image.get(i)).getBlock() instanceof net.minecraft.world.level.block.BaseFireBlock) {
                var fire = SyncDeckFixture.position(chunk,i);
                for (var e : entities(chunk.getLevel(),Entity.class,new AABB(fire)))
                    if (!e.fireImmune()) e.setSecondsOnFire(8);
            }
            if (!(DeckPalette.state(image.get(i)).getBlock() instanceof BasePressurePlateBlock)) continue;
            var p = SyncDeckFixture.position(chunk,i);
            var state = chunk.getBlockState(p);
            if (!(state.getBlock() instanceof BasePressurePlateBlock) || state.getSignal(chunk.getLevel(),p,
                    net.minecraft.core.Direction.UP)>0) continue;
            var hits = entities(chunk.getLevel(),Entity.class,new AABB(p));
            if (!hits.isEmpty()) state.entityInside(chunk.getLevel(),p,hits.get(0));
        }
    }
}
