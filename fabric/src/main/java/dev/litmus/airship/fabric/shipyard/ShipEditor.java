package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.core.collision.*;
import dev.litmus.airship.fabric.entity.LoadedTerrain;
import dev.litmus.airship.fabric.sync.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.Container;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;

/** One visible player's progress. The world thread owns validation and all writes. */
final class ShipEditor {
    private final Mining mining = new Mining();
    private long lastRequest = Long.MIN_VALUE, nextPlace, nextBreak;

    private MiningUpdate overlay;
    private net.minecraft.world.inventory.AbstractContainerMenu shipMenu;
    private LidUpdate lid;

    void releaseMenu(ServerPlayer player) {
        if (player.containerMenu==shipMenu && !player.hasDisconnected()) player.closeContainer();
        shipMenu = null;
        lid = null;
    }

    LidUpdate openLid(ServerPlayer player) {
        if (player.containerMenu!=shipMenu) {
            lid = null;
            shipMenu = null;
        }
        return lid;
    }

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
        var state = item.getBlock().defaultBlockState();
        return DeckPalette.editable(state) ? DeckPalette.index(state) : -1;
    }

    private long nextHint;
    private void hint(ServerPlayer player,String reason) {
        long now = player.level.getGameTime();
        if (now<nextHint) return;
        player.displayClientMessage(Component.literal(reason),true);
        nextHint = now+12;
    }

    private boolean current(ServerPlayer player, net.minecraft.world.level.chunk.LevelChunk chunk, ShipImage image) {
        for (int i=0;i<ShipImage.SIZE;i++) {
            if (chunk.getBlockState(SyncDeckFixture.position(chunk,i))!=DeckPalette.state(image.get(i))) {
                hint(player,"Ship changed, try again");
                return false;
            }
        }
        return true;
    }

    void handle(ServerPlayer player, ShipyardProbe yard, SyncRun<ServerPlayer> run, EditRequest request) {
        var world = player.getServer().overworld();
        long tick = world.getGameTime();
        if (lastRequest==tick || player.level!=world || !player.isAlive() || !player.mayBuild()
                || player.containerMenu!=player.inventoryMenu || player.isSpectator() || player.isUsingItem() || !yard.ready()
                || !run.accepts(player,request)) return;
        lastRequest = tick;
        var sample = run.sample();
        var pose = new ShipPose(sample.x(),sample.y(),sample.z(),sample.yaw());
        var eye = player.getEyePosition();
        var look = player.getViewVector(1);
        var image = run.image();
        var hit = ShipTarget.pick(pose,eye,look,player.isCreative()?5:4.5,
                i -> DeckPalette.state(image.get(i)),player.getMainHandItem().is(Items.BUCKET));
        if (hit==null || hit.index()!=request.index() || hit.face()!=request.face()) return;
        var end = eye.add(look.scale(hit.distance()));
        var terrain = new LoadedTerrain(world,CollisionContext.of(player));
        if (terrain.clip(new ClipContext(eye,end,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,player))
                .getType()!=HitResult.Type.MISS || !terrain.complete()) return;
        if (ProjectileUtil.getEntityHitResult(player,eye,end,new AABB(eye,end).inflate(1),
                e -> !e.isSpectator() && e.isPickable(),hit.distance()*hit.distance())!=null) return;
        var chunk = yard.readyChunk();
        var stack = player.getMainHandItem();
        ShipBuildPlan plan = null;
        if (request.place()) {
            if (tick<nextPlace || !current(player,chunk,image)) return;
            var ctx = ShipInteractionContext.create(player,chunk,pose,hit,end);
            var point = ShipTarget.local(hit.index());
            var projected = pose.toWorld(new LocalPos(point.getX()+.5,point.getY()+.5,point.getZ()+.5));
            if (!world.mayInteract(player,BlockPos.containing(projected.x(),projected.y(),projected.z()))) return;
            try {
                if (ctx.use(run) || ShipSpawner.egg(ctx,stack) || ShipTools.use(ctx,stack)) {
                    if (player.containerMenu!=player.inventoryMenu) {
                        shipMenu = player.containerMenu;
                        lid = DeckPalette.state(image.get(hit.index())).getBlock() instanceof net.minecraft.world.level.block.ChestBlock
                                ? new LidUpdate(request.ship(),hit.index(),true) : null;
                    }
                    cancel(yard.sync);
                    nextPlace = tick+4;
                    return;
                }
                if (stack.isEmpty()) return;
                if (stack.is(Items.SPAWNER) && !player.canUseGameMasterBlocks())
                    throw new IllegalArgumentException("Spawner placement requires a creative operator");
                int material = material(stack);
                if (material<0) {
                    hint(player,"Unsupported ship material: "+stack.getHoverName().getString());
                    return;
                }
                plan = ctx.place(image,DeckPalette.state(material));
            } catch (IllegalArgumentException invalid) {
                hint(player,invalid.getMessage());
                return;
            }
        }
        int index = plan==null ? hit.index() : plan.target();
        var old = DeckPalette.state(image.get(index));
        var pos = ShipTarget.local(index);
        var center = pose.toWorld(new LocalPos(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5));
        var at = BlockPos.containing(center.x(),center.y(),center.z());
        if (!world.isInWorldBounds(at) || !world.mayInteract(player,at)) {
            hint(player,"Cannot edit this protected position");
            return;
        }
        if (!request.place()) {
            if (tick<nextBreak || old.isAir() || !stack.getItem().canAttackBlock(old,world,at,player)) return;
            if (!DeckPalette.editable(old)) {
                hint(player,"This ship mechanism is read-only");
                return;
            }
            if (!player.isCreative() && !mining.advance(tick,index,request.revision(),stack,
                    old.getDestroyProgress(player,world,at))) {
                overlay = new MiningUpdate(request.ship(),request.revision(),player.getId(),index,mining.stage());
                yard.sync.broadcast(overlay);
                return;
            }
        }

        cancel(yard.sync);
        if (plan==null) {
            if (!current(player,chunk,image)) return;
            plan = ShipBuildPlan.remove(image,index);
        }
        var candidate = plan.image();
        try {
            SyncDeckFixture.scan(i -> DeckPalette.state(candidate.get(i)));
        } catch (IllegalStateException unsafe) {
            hint(player,"Leave room for the ship mechanism");
            return;
        }
        if (new Hull().test(world,sample,sample,candidate)!=null) {
            hint(player,"Ship edit blocked by terrain or unloaded space");
            return;
        }
        for (int i : plan.changed()) {
            var cell = ShipTarget.local(i);
            var point = pose.toWorld(new LocalPos(cell.getX()+.5,cell.getY()+.5,cell.getZ()+.5));
            if (!world.mayInteract(player,BlockPos.containing(point.x(),point.y(),point.z()))) {
                hint(player,"Cannot edit this protected position");
                return;
            }
            if (!clear(world,pose,i,candidate.get(i))) {
                hint(player,"A player or entity is in the way");
                return;
            }
        }
        // Vanilla spills a container into its own dimension on removal. Hold its contents
        // until every write succeeds, and restore the full block entity on rollback.
        var storage = SyncDeckFixture.position(chunk,index);
        var contents = new java.util.ArrayList<ItemStack>();
        ItemStack packed = ItemStack.EMPTY;
        net.minecraft.nbt.CompoundTag saved = null;
        AbstractFurnaceBlockEntity furnace = null;
        if (old.hasBlockEntity()) {
            var entity = chunk.getBlockEntity(storage);
            if (entity==null) {
                hint(player,"Ship container is unavailable");
                return;
            }
            if (entity instanceof RandomizableContainerBlockEntity loot) loot.unpackLootTable(player);
            saved = entity.saveWithoutMetadata();
            if (entity instanceof BeehiveBlockEntity hive && hive.getOccupantCount()>0) {
                packed = new ItemStack(old.getBlock());
                var bees = new net.minecraft.nbt.CompoundTag();
                bees.put("Bees",hive.writeBees());
                BlockItem.setBlockEntityData(packed,BlockEntityType.BEEHIVE,bees);
                hive.load(new net.minecraft.nbt.CompoundTag());
            }
            if (entity instanceof BannerBlockEntity banner) packed = banner.getItem();
            if (entity instanceof SkullBlockEntity skull && skull.getOwnerProfile()!=null) {
                packed = new ItemStack(Items.PLAYER_HEAD);
                packed.addTagElement("SkullOwner",net.minecraft.nbt.NbtUtils.writeGameProfile(
                        new net.minecraft.nbt.CompoundTag(),skull.getOwnerProfile()));
            }
            if (entity instanceof ShulkerBoxBlockEntity box) {
                packed = new ItemStack(old.getBlock());
                box.saveToItem(packed);
                if (box.hasCustomName()) packed.setHoverName(box.getCustomName());
            }
            if (entity instanceof Container container) for (int slot=0;slot<container.getContainerSize();slot++) {
                var item = container.removeItemNoUpdate(slot);
                if (!item.isEmpty()) contents.add(item);
            }
            if (entity instanceof AbstractFurnaceBlockEntity smelter) {
                // Vanilla onRemove pays XP into its own level. Let it see an empty
                // furnace and settle the original only after the entire edit commits.
                furnace = smelter;
                chunk.setBlockEntity(((EntityBlock)old.getBlock()).newBlockEntity(storage,old));
            }
        }
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (int i : plan.changed()) {
            if (chunk.getLevel().setBlock(SyncDeckFixture.position(chunk,i),DeckPalette.state(candidate.get(i)),flags))
                continue;
            for (int written : plan.changed()) {
                if (written==i) break;
                chunk.getLevel().setBlock(SyncDeckFixture.position(chunk,written),DeckPalette.state(image.get(written)),flags);
            }
            if (saved!=null) {
                var restored = chunk.getBlockEntity(storage);
                if (restored==null) throw new IllegalStateException("Missing container during rollback");
                restored.load(saved);
                restored.setChanged();
            }
            hint(player,"Ship edit failed");
            return;
        }
        // Notify only after all dependent cells are in their final positions.
        var level = chunk.getLevel();
        if (request.place() && chunk.getBlockEntity(storage) instanceof BeehiveBlockEntity hive) {
            var tag = BlockItem.getBlockEntityData(stack);
            if (tag!=null) {
                var bees = new net.minecraft.nbt.CompoundTag();
                bees.put("Bees",tag.getList("Bees",10).copy());
                hive.load(bees);
                hive.setChanged();
            }
        }
        if (request.place() && chunk.getBlockEntity(storage) instanceof BannerBlockEntity banner) {
            banner.fromItem(stack);
            banner.setChanged();
        }
        if (request.place() && chunk.getBlockEntity(storage) instanceof SkullBlockEntity skull
                && stack.is(Items.PLAYER_HEAD) && stack.hasTag() && stack.getTag().contains("SkullOwner",10))
            skull.setOwner(net.minecraft.nbt.NbtUtils.readGameProfile(stack.getTag().getCompound("SkullOwner")));
        if (request.place() && chunk.getBlockEntity(storage) instanceof ShulkerBoxBlockEntity box) {
            BlockItem.updateCustomBlockEntityTag(level,player,storage,stack);
            if (stack.hasCustomHoverName()) box.setCustomName(stack.getHoverName());
            box.setChanged();
        }
        for (int i : plan.changed()) {
            var p = SyncDeckFixture.position(chunk,i);
            var previous = DeckPalette.state(image.get(i));
            level.blockUpdated(p,previous.getBlock());
            previous.updateIndirectNeighbourShapes(level,p,Block.UPDATE_CLIENTS);
            var placed = level.getBlockState(p);
            placed.updateNeighbourShapes(level,p,Block.UPDATE_CLIENTS);
            placed.updateIndirectNeighbourShapes(level,p,Block.UPDATE_CLIENTS);
            if (placed.hasAnalogOutputSignal()) level.updateNeighbourForOutputSignal(p,placed.getBlock());
        }
        if (furnace!=null)
            furnace.getRecipesToAwardAndPopExperience(world,new Vec3(center.x(),center.y(),center.z()));
        if (packed.isEmpty()) {
            for (var item : contents) spawn(world,center,item);
        } else if (!player.isCreative() || !contents.isEmpty() || old.getBlock() instanceof net.minecraft.world.level.block.BeehiveBlock) spawn(world,center,packed);
        for (int i : plan.changed()) {
            if (i==index || candidate.get(i)!=ShipImage.AIR) continue;
            var removed = DeckPalette.state(image.get(i));
            if (removed.getBlock() instanceof net.minecraft.world.level.block.BedBlock
                    || removed.getBlock() instanceof net.minecraft.world.level.block.DoublePlantBlock) continue;
            if (removed.getBlock() instanceof DoorBlock && (old.getBlock() instanceof DoorBlock
                    || removed.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER)) continue;
            var cell = ShipTarget.local(i);
            var point = pose.toWorld(new LocalPos(cell.getX()+.5,cell.getY()+.5,cell.getZ()+.5));
            drop(world,player,point,DeckPalette.state(image.get(i)),ItemStack.EMPTY);
        }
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
                if (harvest && (old.is(Blocks.SPAWNER) || old.getBlock() instanceof net.minecraft.world.level.block.InfestedBlock
                        || old.getBlock() instanceof net.minecraft.world.level.block.DropExperienceBlock
                        || old.getBlock() instanceof net.minecraft.world.level.block.RedStoneOreBlock))
                    old.spawnAfterBreak(world,at,tool,true);
                if (harvest && packed.isEmpty()) drop(world,player,center,old.getBlock() instanceof DoorBlock
                        ? old.setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER) : old,tool);
                player.causeFoodExhaustion(.005f);
            }
        }
    }

    private static void drop(ServerLevel world,ServerPlayer player,WorldPos point,BlockState old,ItemStack tool) {
        if (old.getBlock() instanceof net.minecraft.world.level.block.BedBlock)
            old = old.setValue(net.minecraft.world.level.block.BedBlock.PART,net.minecraft.world.level.block.state.properties.BedPart.HEAD);
        if (old.getBlock() instanceof net.minecraft.world.level.block.DoublePlantBlock)
            old = old.setValue(net.minecraft.world.level.block.DoublePlantBlock.HALF,DoubleBlockHalf.LOWER);
        if (!world.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) return;
        var at = BlockPos.containing(point.x(),point.y(),point.z());
        for (var drop : Block.getDrops(old,world,at,null,player,tool)) spawn(world,point,drop);
    }

    private static void spawn(ServerLevel world, WorldPos point, ItemStack stack) {
        if (!world.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) return;
        var item = new net.minecraft.world.entity.item.ItemEntity(world,point.x(),point.y(),point.z(),stack);
        item.setDefaultPickUpDelay();
        world.addFreshEntity(item);
    }

    static boolean clear(ServerLevel world, ShipPose pose, int i, int state) {
        for (var part : Hull.parts(i,state)) {
            var box = OrientedBox2D.fromLocalAabb(new Aabb3d(part.minX,part.minY,part.minZ,
                    part.maxX,part.maxY,part.maxZ),pose);
            var c = box.center();
            var area = new AABB(c.x()-1,c.y()-box.hy(),c.z()-1,c.x()+1,c.y()+box.hy(),c.z()+1);
            for (var entity : world.getEntities((net.minecraft.world.entity.Entity)null,area,
                    e -> e.isAlive() && !e.isSpectator() && e.blocksBuilding)) {
                var b = entity.getBoundingBox();
                if (Sat5Axis.test(box,new Aabb3d(b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ)).colliding())
                    return false;
            }
        }
        return true;
    }
}
