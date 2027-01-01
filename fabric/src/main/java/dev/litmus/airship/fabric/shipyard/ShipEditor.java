package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.core.collision.*;
import dev.litmus.airship.fabric.entity.LoadedTerrain;
import dev.litmus.airship.fabric.sync.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;

/** One visible player's progress. The world thread owns validation and all writes. */
final class ShipEditor {
    private final Mining mining = new Mining();
    private long lastRequest = Long.MIN_VALUE, nextPlace, nextBreak;

    private MiningUpdate overlay;

    void cancel(ShipSyncProbe session) {
        mining.cancel();
        if (overlay==null) return;
        session.broadcast(new MiningUpdate(overlay.ship(),overlay.revision(),overlay.miner(),overlay.index(),-1));
        overlay = null;
    }

    static final class Mining {
        private long last = Long.MIN_VALUE;
        private int index;
        private long revision;
        private ItemStack tool = ItemStack.EMPTY;
        private float progress;

        void cancel() { progress = 0; }
        int stage() { return progress<=0 ? -1 : Math.min(9,(int)(progress*10)); }

        boolean advance(long tick, int cell, long version, ItemStack held, float amount) {
            if (tick == last) return false;
            if (tick > last+3 || cell!=index || revision!=version || !ItemStack.isSameItemSameTags(tool,held)) {
                progress = 0;
                tool = held.copy();
            }
            last = tick;
            index = cell;
            revision = version;
            progress += amount;
            if (progress < 1) return false;
            progress = 0;
            return true;
        }
    }

    static int material(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem item)) return -1;
        for (int i=0;i<=5;i++)
            if (i!=ShipImage.AIR && DeckPalette.state(i).is(item.getBlock())) return i;
        return -1;
    }

    void handle(ServerPlayer player, ShipyardProbe yard, SyncRun<ServerPlayer> run, EditRequest request) {
        var world = player.getServer().overworld();
        long tick = world.getGameTime();
        if (lastRequest==tick || player.level!=world || !player.isAlive() || !player.mayBuild()
                || player.isSpectator() || player.isUsingItem() || !yard.ready()
                || !run.accepts(player,request)) return;
        lastRequest = tick;
        var sample = run.sample();
        var pose = new ShipPose(sample.x(),sample.y(),sample.z(),sample.yaw());
        var eye = player.getEyePosition();
        var look = player.getViewVector(1);
        var image = run.image();
        var hit = ShipTarget.pick(pose,eye,look,player.isCreative()?5:4.5,
                i -> DeckPalette.state(image.get(i)));
        if (hit==null || hit.index()!=request.index() || hit.face()!=request.face()) return;
        var end = eye.add(look.scale(hit.distance()));
        var terrain = new LoadedTerrain(world,CollisionContext.of(player));
        if (terrain.clip(new ClipContext(eye,end,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,player))
                .getType()!=HitResult.Type.MISS || !terrain.complete()) return;
        if (ProjectileUtil.getEntityHitResult(player,eye,end,new AABB(eye,end).inflate(1),
                e -> !e.isSpectator() && e.isPickable(),hit.distance()*hit.distance())!=null) return;
        var stack = player.getMainHandItem();
        int index = request.place() ? hit.adjacent() : hit.index();
        if (index<0) return;
        var old = DeckPalette.state(image.get(index));
        var pos = ShipTarget.local(index);
        var center = pose.toWorld(new LocalPos(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5));
        var at = BlockPos.containing(center.x(),center.y(),center.z());
        if (!world.mayInteract(player,at) || !world.isInWorldBounds(at)) return;
        int replacement = ShipImage.AIR;
        if (request.place()) {
            replacement = material(stack);
            if (tick<nextPlace || !old.isAir() || replacement<0 || !clear(world,pose,pos)) return;
        } else {
            if (tick<nextBreak || image.get(index)>5 || old.isAir()
                    || !stack.getItem().canAttackBlock(old,world,at,player)) return;
            if (!player.isCreative() && !mining.advance(tick,index,request.revision(),stack,
                    old.getDestroyProgress(player,world,at))) {
                overlay = new MiningUpdate(request.ship(),request.revision(),player.getId(),index,mining.stage());
                yard.sync.broadcast(overlay);
                return;
            }
        }

        cancel(yard.sync);
        // Never overwrite an unpublished change, including a second player's edit.
        var chunk = yard.readyChunk();
        var storage = SyncDeckFixture.position(chunk,index);
        var next = DeckPalette.state(replacement);
        SyncDeckFixture.Capture candidate;
        try {
            candidate = SyncDeckFixture.scan(i -> i==index ? next
                    : chunk.getBlockState(SyncDeckFixture.position(chunk,i)));
        } catch (IllegalStateException unsafe) {
            return;
        }
        if (candidate.image()==null || chunk.getBlockState(storage)!=old) return;
        for (int i=0;i<ShipImage.SIZE;i++)
            if (i!=index && candidate.image().get(i)!=image.get(i)) return;
        if (new Hull().test(world,sample,sample,candidate.image())!=null) return;
        if (!chunk.getLevel().setBlock(storage,next,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) return;
        if (request.place()) {
            nextPlace = tick+4;
            if (!player.isCreative()) stack.shrink(1);
        } else {
            nextBreak = tick+5;
            var sound = old.getSoundType();
            world.playSound(null,center.x(),center.y(),center.z(),sound.getBreakSound(),
                    net.minecraft.sounds.SoundSource.BLOCKS,(sound.getVolume()+1)/2,sound.getPitch()*.8f);
            world.sendParticles(new net.minecraft.core.particles.BlockParticleOption(
                    net.minecraft.core.particles.ParticleTypes.BLOCK,old),
                    center.x(),center.y(),center.z(),32,.25,.25,.25,.08);
            if (!player.isCreative()) {
                var tool = stack.copy();
                boolean harvest = player.hasCorrectToolForDrops(old);
                stack.mineBlock(world,old,at,player);
                if (harvest && world.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS))
                    for (var drop : Block.getDrops(old,world,at,null,player,tool)) {
                        var item = new net.minecraft.world.entity.item.ItemEntity(world,
                                center.x(),center.y(),center.z(),drop);
                        item.setDefaultPickUpDelay();
                        world.addFreshEntity(item);
                    }
                player.causeFoodExhaustion(.005f);
            }
        }
    }

    private static boolean clear(ServerLevel world, ShipPose pose, BlockPos p) {
        int x=p.getX(), y=p.getY(), z=p.getZ();
        var box = OrientedBox2D.fromLocalAabb(new Aabb3d(x,y,z,x+1,y+1,z+1),pose);
        var c = box.center();
        var area = new AABB(c.x()-1,c.y()-.5,c.z()-1,c.x()+1,c.y()+.5,c.z()+1);
        for (var entity : world.getEntities((net.minecraft.world.entity.Entity)null,area,e -> e.isAlive() && !e.isSpectator() && e.blocksBuilding)) {
            var b = entity.getBoundingBox();
            if (Sat5Axis.test(box,new Aabb3d(b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ)).colliding())
                return false;
        }
        return true;
    }
}
