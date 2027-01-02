package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.sync.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.*;

/** One server-verified hit. The player and their inventory always stay in the overworld. */
record ShipInteractionContext(ServerPlayer player, LevelChunk chunk, ShipPose pose, ShipTarget target,
                              BlockHitResult hit, float yaw) {
    static ShipInteractionContext create(ServerPlayer player, LevelChunk chunk, ShipPose pose,
                                         ShipTarget target, Vec3 end) {
        var point = pose.toLocal(new WorldPos(end.x,end.y,end.z));
        var local = ShipTarget.local(target.index());
        var storage = SyncDeckFixture.position(chunk,target.index());
        var location = Vec3.atLowerCornerOf(storage).add(point.x()-local.getX(),
                point.y()-local.getY(),point.z()-local.getZ());
        return new ShipInteractionContext(player,chunk,pose,target,
                new BlockHitResult(location,target.face(),storage,false),
                (float)(player.getYRot()-Math.toDegrees(pose.yaw())));
    }

    private final class Placement extends BlockPlaceContext {
        Placement() {
            super(chunk.getLevel(),player,InteractionHand.MAIN_HAND,player.getMainHandItem(),hit);
        }
        @Override public Direction getHorizontalDirection() { return Direction.fromYRot(yaw); }
        @Override public float getRotation() { return yaw; }
        private Direction[] lookOrder() {
            var look = player.getViewVector(1);
            var v = pose.toLocal(new WorldVec(look.x,look.y,look.z));
            var order = Direction.values();
            java.util.Arrays.sort(order,java.util.Comparator.comparingDouble(d ->
                    -(v.x()*d.getStepX()+v.y()*d.getStepY()+v.z()*d.getStepZ())));
            return order;
        }
        @Override public Direction[] getNearestLookingDirections() {
            var order = lookOrder();
            if (!replacingClickedOnBlock()) {
                var first = getClickedFace().getOpposite();
                int i = java.util.Arrays.asList(order).indexOf(first);
                System.arraycopy(order,0,order,1,i);
                order[0] = first;
            }
            return order;
        }
        @Override public Direction getNearestLookingDirection() { return lookOrder()[0]; }
    }

    ShipBuildPlan place(ShipImage image, BlockState material) {
        var block = material.getBlock();
        if (block instanceof SlabBlock || block instanceof TorchBlock || block instanceof LanternBlock)
            return ShipBuildPlan.place(image,target,material,hit.getLocation().y-hit.getBlockPos().getY()
                    +ShipTarget.local(target.index()).getY(),Direction.fromYRot(yaw));
        int i = target.adjacent();
        if (i<0) throw new IllegalArgumentException("Outside the 16 × 4 × 16 ship volume");
        if (image.get(i)!=ShipImage.AIR && !(DeckPalette.state(image.get(i)).getBlock() instanceof LiquidBlock)) throw new IllegalArgumentException("Ship cell is occupied");
        var context = new Placement();
        if (target.face().getAxis().isHorizontal()) {
            if (block instanceof BannerBlock || block instanceof StandingSignBlock || block instanceof CeilingHangingSignBlock || block instanceof SkullBlock) {
                var item = block.asItem();
                for (var candidate : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
                    if (candidate.asItem()==item && (candidate instanceof WallBannerBlock || candidate instanceof WallSignBlock
                            || candidate instanceof WallHangingSignBlock || candidate instanceof WallSkullBlock)) {
                        block = candidate;
                        break;
                    }
                }
            }
        }
        if (!context.getClickedPos().equals(SyncDeckFixture.position(chunk,i)))
            throw new IllegalArgumentException("Cannot replace this ship block");
        var state = block.getStateForPlacement(context);
        if (state==null || !DeckPalette.editable(state) || !state.canSurvive(chunk.getLevel(),context.getClickedPos()))
            throw new IllegalArgumentException("Invalid ship placement or missing support");
        return ShipBuildPlan.change(image,i,state);
    }

    boolean use(SyncRun<ServerPlayer> run) {
        var image = run.image();
        var state = DeckPalette.state(image.get(target.index()));
        if (!DeckPalette.usable(state) || player.isSecondaryUseActive()
                && (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty())) return false;
        if (state.getBlock() instanceof DoorBlock || state.is(Blocks.LEVER))
            checkMechanism(image,state);
        if (chunk.getBlockEntity(hit.getBlockPos()) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign) {
            ShipyardProbe.of((net.minecraft.server.level.ServerLevel)chunk.getLevel()).sync.signs.edit(player,run.id(),target.index(),sign);
            return true;
        }
        if (state.is(Blocks.RESPAWN_ANCHOR)) {
            int charges = state.getValue(RespawnAnchorBlock.CHARGE);
            var held = player.getMainHandItem();
            if (held.is(net.minecraft.world.item.Items.GLOWSTONE) && charges<RespawnAnchorBlock.MAX_CHARGES) {
                RespawnAnchorBlock.charge(player,chunk.getLevel(),hit.getBlockPos(),state);
                if (!player.isCreative()) held.shrink(1);
                return true;
            }
            if (charges==0) return false;
            ShipBlast.anchor(this);
            return true;
        }
        var previous = player.containerMenu;
        if (state.is(Blocks.DRAGON_EGG)) {
            var level = chunk.getLevel();
            for (int attempt=0;attempt<1000;attempt++) {
                int i = level.random.nextInt(ShipImage.SIZE);
                var p = SyncDeckFixture.position(chunk,i);
                if (!level.isEmptyBlock(p)) continue;
                var q = ShipTarget.local(i);
                var at = pose.toWorld(new LocalPos(q.getX()+.5,q.getY()+.5,q.getZ()+.5));
                if (!player.level.mayInteract(player,BlockPos.containing(at.x(),at.y(),at.z()))) continue;
                if (!level.setBlockAndUpdate(p,state)) continue;
                level.removeBlock(hit.getBlockPos(),false);
                return true;
            }
            throw new IllegalArgumentException("No safe destination for the dragon egg");
        }
        if (state.is(Blocks.SUSPICIOUS_SAND) && player.getMainHandItem().is(net.minecraft.world.item.Items.BRUSH)
                && chunk.getBlockEntity(hit.getBlockPos()) instanceof net.minecraft.world.level.block.entity.SuspiciousSandBlockEntity sand) {
            if (sand.brush(chunk.getLevel().getGameTime(),player,hit.getDirection()))
                player.getMainHandItem().hurtAndBreak(1,player,p -> p.broadcastBreakEvent(InteractionHand.MAIN_HAND));
            return true;
        }
        if (state.is(Blocks.LECTERN) && player.getMainHandItem().is(net.minecraft.tags.ItemTags.LECTERN_BOOKS)
                && LecternBlock.tryPlaceBook(player,chunk.getLevel(),hit.getBlockPos(),state,player.getMainHandItem()))
            return true;
        if (state.is(Blocks.JUKEBOX) && player.getMainHandItem().getItem() instanceof net.minecraft.world.item.RecordItem
                && !state.getValue(JukeboxBlock.HAS_RECORD)) {
            player.getMainHandItem().getItem().useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,hit) {
                @Override public net.minecraft.world.level.Level getLevel() { return chunk.getLevel(); }
            });
            return true;
        }
        var result = state.use(chunk.getLevel(),player,InteractionHand.MAIN_HAND,hit);
        if (player.containerMenu!=previous && player.containerMenu instanceof ShipMenu.Holder menu)
            menu.airship$bind(new ShipMenu(player,run,target.index(),state.getBlock(),
                    chunk.getBlockEntity(hit.getBlockPos())));
        return result.consumesAction() || result==net.minecraft.world.InteractionResult.FAIL;
    }

    // A lever can also power a door through its support. Check potential swings before vanilla writes.
    private void checkMechanism(ShipImage image, BlockState clicked) {
        var cells = new int[ShipImage.SIZE];
        boolean changed = false;
        var origin = ShipTarget.local(target.index());
        for (int i=0;i<cells.length;i++) {
            cells[i] = image.get(i);
            var state = DeckPalette.state(cells[i]);
            if (!(state.getBlock() instanceof DoorBlock)) continue;
            var pos = ShipTarget.local(i);
            if (clicked.is(Blocks.LEVER) ? origin.distManhattan(pos)>3 :
                    origin.getX()!=pos.getX() || origin.getZ()!=pos.getZ() || origin.distManhattan(pos)>1) continue;
            cells[i] = DeckPalette.index(state.cycle(DoorBlock.OPEN));
            if (!ShipEditor.clear(player.getServer().overworld(),pose,i,cells[i]))
                throw new IllegalArgumentException("Door blocked by an entity");
            changed = true;
        }
        if (!changed) return;
        var at = new ShipSyncCodec.Sample(0,pose.wx(),pose.wy(),pose.wz(),pose.yaw());
        if (new Hull().test(player.getServer().overworld(),at,at,new ShipImage(cells))!=null)
            throw new IllegalArgumentException("Door blocked by terrain");
    }
}
