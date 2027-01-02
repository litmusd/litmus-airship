package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.kinematics.VelocityTransfer;
import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.entity.ShipPlayerMovement;
import net.minecraft.core.*;
import net.minecraft.core.dispenser.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Capture one vanilla output synchronously in its owning yard, before it enters any entity manager. */
public final class ShipOutput {
    private boolean capturing;
    private Entity pending;

    static boolean projectile(Item item) {
        return item==Items.ARROW || item==Items.TIPPED_ARROW || item==Items.SPECTRAL_ARROW
                || item==Items.SPLASH_POTION || item==Items.LINGERING_POTION || item==Items.FIRE_CHARGE
                || item==Items.EGG || item==Items.SNOWBALL || item==Items.EXPERIENCE_BOTTLE;
    }

    // Intercept before vanilla or Fabric transfer handlers can discover a foreign inventory.
    public static boolean outward(BlockState state, ServerLevel level, BlockPos pos) {
        if (level.dimension()!=ShipyardLevel.KEY || !state.is(Blocks.DROPPER)) return false;
        if (ShipAutomation.index(pos)<0) return true;
        if (ShipAutomation.index(pos.relative(state.getValue(DispenserBlock.FACING)))>=0) return false;
        if (level.getBlockEntity(pos) instanceof DispenserBlockEntity inventory) {
            int slot = inventory.getRandomSlot(level.random);
            if (slot>=0) inventory.setItem(slot,dispense(new DefaultDispenseItemBehavior(),
                    new BlockSourceImpl(level,pos),inventory.getItem(slot)));
        }
        return true;
    }

    public static void capture(ServerLevel level, Entity entity, CallbackInfoReturnable<Boolean> ci) {
        if (level.dimension()!=ShipyardLevel.KEY) return;
        var output = ShipyardProbe.of(level).output;
        if (!output.capturing) {
            if (entity instanceof net.minecraft.world.entity.item.PrimedTnt || entity instanceof ItemEntity
                    || entity instanceof net.minecraft.world.entity.animal.Bee || entity instanceof net.minecraft.world.entity.monster.Silverfish) {
                var run = ShipAutomation.run(level);
                if (run!=null && ShipAutomation.index(entity.blockPosition())>=0)
                    ci.setReturnValue(project(level,entity,run));
            }
            return;
        }
        output.pending = entity;
        ci.setReturnValue(true);
    }

    public static ItemStack dispense(DispenseItemBehavior behavior, BlockSource source, ItemStack stack) {
        var level = source.getLevel();
        if (level.dimension()!=ShipyardLevel.KEY) return behavior.dispense(source,stack);
        if (ShipAutomation.index(source.getPos())<0) return stack;
        var run = ShipAutomation.run(level);
        if (run==null) return stack;
        if (!stack.is(Items.TNT) && behavior.getClass()!=DefaultDispenseItemBehavior.class && !projectile(stack.getItem())) {
            var world = level.getServer().overworld();
            var center = ShipAutomation.pose(run);
            for (var player : world.players())
                if (player.distanceToSqr(center.wx(),center.wy(),center.wz())<256)
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                            "Unsupported ship dispenser action: "+stack.getHoverName().getString()),true);
            return stack;
        }
        var output = ShipyardProbe.of(level).output;
        if (output.capturing) return stack;
        output.capturing = true;
        try {
            var remaining = behavior.dispense(source,stack.copy());
            var entity = output.pending;
            if (!(entity instanceof ItemEntity || entity instanceof Projectile || entity instanceof net.minecraft.world.entity.item.PrimedTnt)) return stack;
            return project(level,entity,run) ? remaining : stack;
        } finally {
            output.pending = null;
            output.capturing = false;
        }
    }

    private static boolean project(ServerLevel level, Entity entity, SyncRun<net.minecraft.server.level.ServerPlayer> run) {
        if (entity instanceof ItemEntity item && item.getItem().isEmpty()) return false;
        var pose = ShipAutomation.pose(run);
        var local = new LocalPos(entity.getX()-8,entity.getY()-128,entity.getZ()-8);
        var point = pose.toWorld(local);
        var world = level.getServer().overworld();
        var pos = BlockPos.containing(point.x(),point.y(),point.z());
        if (!world.isInWorldBounds(pos) || !world.getWorldBorder().isWithinBounds(pos)
                || world.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null) return false;
        var projected = entity.getType().create(world);
        if (projected==null) return false;
        projected.restoreFrom(entity);
        projected.moveTo(point.x(),point.y(),point.z(),
                entity.getYRot()-(float)Math.toDegrees(pose.yaw()),entity.getXRot());
        var v = entity.getDeltaMovement();
        var velocity = VelocityTransfer.releaseVelocity(ShipPlayerMovement.motion(pose,pose,run.motion()),
                local,new LocalVel(v.x,v.y,v.z));
        projected.setDeltaMovement(velocity.x(),velocity.y(),velocity.z());
        if (projected instanceof AbstractHurtingProjectile fire) {
            var power = pose.toWorld(new LocalVec(fire.xPower,fire.yPower,fire.zPower));
            fire.xPower = power.x();
            fire.zPower = power.z();
        }
        return world.addFreshEntity(projected);
    }
}
