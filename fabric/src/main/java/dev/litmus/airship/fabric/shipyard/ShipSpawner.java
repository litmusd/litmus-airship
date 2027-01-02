package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.phys.AABB;

public final class ShipSpawner {
    private ShipSpawner() {}

    public static boolean near(Level level,double x,double y,double z,double range) {
        if (!(level instanceof ServerLevel yard) || level.dimension()!=ShipyardLevel.KEY)
            return level.hasNearbyAlivePlayer(x,y,z,range);
        var run = ShipAutomation.run(yard);
        if (run==null || ShipAutomation.index(BlockPos.containing(x,y,z))<0) return false;
        var point = ShipAutomation.pose(run).toWorld(new LocalPos(x-8,y-128,z-8));
        return yard.getServer().overworld().hasNearbyAlivePlayer(point.x(),point.y(),point.z(),range);
    }

    private static boolean loaded(ServerLevel world,AABB box) {
        if (!world.getWorldBorder().isWithinBounds(box) || box.minY<world.getMinBuildHeight()
                || box.maxY>world.getMaxBuildHeight()) return false;
        for (int x=(int)Math.floor(box.minX-1)>>4;x<=(int)Math.floor(box.maxX+1)>>4;x++)
            for (int z=(int)Math.floor(box.minZ-1)>>4;z<=(int)Math.floor(box.maxZ+1)>>4;z++)
                if (world.getChunkSource().getChunkNow(x,z)==null) return false;
        return true;
    }

    public static boolean fits(ServerLevel yard, AABB box) {
        if (yard.dimension()!=ShipyardLevel.KEY) return yard.noCollision(box);
        return box.minX>=0 && box.maxX<=16 && box.minZ>=0 && box.maxZ<=16
                && box.minY>=128 && box.minY<132 && yard.noCollision(box);
    }

    private static boolean exposed(ServerLevel yard,BlockPos feet) {
        for (var p=feet.above();p.getY()<132;p=p.above())
            if (yard.getBlockState(p).getLightBlock(yard,p)>=15) return false;
        return true;
    }

    // Vanilla resolves the spawn table, timing, local light, obstruction and mob rules.
    public static boolean add(ServerLevel yard, Entity candidate) {
        if (yard.dimension()!=ShipyardLevel.KEY) return yard.tryAddFreshEntityWithPassengers(candidate);
        var run = ShipAutomation.run(yard);
        if (run==null || !(candidate instanceof Mob) || !fits(yard,candidate.getBoundingBox())) return false;
        var pose = ShipAutomation.pose(run);
        var p = pose.toWorld(new LocalPos(candidate.getX()-8,candidate.getY()-128,candidate.getZ()-8));
        var world = yard.getServer().overworld();
        var at = BlockPos.containing(p.x(),p.y(),p.z());
        if (!loaded(world,candidate.getType().getAABB(p.x(),p.y(),p.z()))) return false;
        if (candidate instanceof net.minecraft.world.entity.monster.Enemy
                && (world.getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL
                || world.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,at)>0
                || world.getMaxLocalRawBrightness(at)>7 && exposed(yard,candidate.blockPosition()))) return false;
        var entity = candidate.getType().create(world);
        if (!(entity instanceof Mob mob)) return false;
        mob.restoreFrom(candidate);
        mob.moveTo(p.x(),p.y(),p.z(),candidate.getYRot()+(float)Math.toDegrees(pose.yaw()),candidate.getXRot());
        if (!loaded(world,mob.getBoundingBox()) || !world.noCollision(mob)
                || !world.getEntities(mob,mob.getBoundingBox(),e -> e instanceof LivingEntity && !e.isSpectator()).isEmpty()
                || !world.tryAddFreshEntityWithPassengers(mob)) return false;
        world.levelEvent(2004,at,0);
        mob.spawnAnim();
        return true;
    }

    static boolean egg(ShipInteractionContext ctx, ItemStack stack) {
        if (!(stack.getItem() instanceof SpawnEggItem egg)) return false;
        var player = ctx.player();
        var world = player.getServer().overworld();
        var yard = (ServerLevel)ctx.chunk().getLevel();
        var type = egg.getType(null);
        if (ctx.chunk().getBlockEntity(ctx.hit().getBlockPos()) instanceof SpawnerBlockEntity cage) {
            if (!player.canUseGameMasterBlocks()) throw new IllegalArgumentException("Spawner setup requires a creative operator");
            cage.setEntityId(type,yard.random);
            cage.setChanged();
        } else {
            var cell = ctx.hit().getBlockPos().relative(ctx.hit().getDirection());
            if (!fits(yard,type.getAABB(cell.getX()+.5,cell.getY(),cell.getZ()+.5)))
                throw new IllegalArgumentException("No room for this creature");
            var p = ctx.pose().toWorld(new LocalPos(cell.getX()-7.5,cell.getY()-128,cell.getZ()-7.5));
            var at = BlockPos.containing(p.x(),p.y(),p.z());
            if (!loaded(world,type.getAABB(p.x(),p.y(),p.z())) || !world.mayInteract(player,at)
                    || !(type.create(world) instanceof Mob mob)) throw new IllegalArgumentException("Cannot spawn here");
            mob.moveTo(p.x(),p.y(),p.z(),world.random.nextFloat()*360,0);
            mob.finalizeSpawn(world,world.getCurrentDifficultyAt(at),MobSpawnType.SPAWN_EGG,null,null);
            if (stack.hasCustomHoverName()) mob.setCustomName(stack.getHoverName());
            if (!world.noCollision(mob) || !world.getEntities(mob,mob.getBoundingBox(),
                    e -> e instanceof LivingEntity && !e.isSpectator()).isEmpty()
                    || !world.tryAddFreshEntityWithPassengers(mob)) throw new IllegalArgumentException("Creature obstructed");
        }
        if (!player.isCreative()) stack.shrink(1);
        return true;
    }
}
