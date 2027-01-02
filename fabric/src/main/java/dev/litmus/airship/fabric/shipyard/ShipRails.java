package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.*;
import dev.litmus.airship.core.kinematics.VelocityTransfer;
import dev.litmus.airship.fabric.entity.ShipPlayerMovement;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.*;
import net.minecraft.world.entity.vehicle.AbstractMinecart.Type;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;

public final class ShipRails {
    private final Map<AbstractMinecart,ShipPose> previous = new WeakHashMap<>();

    void clear() { previous.clear(); }

    static boolean place(ShipInteractionContext ctx, ItemStack stack) {
        var p = ctx.hit().getBlockPos();
        var state = ctx.chunk().getBlockState(p);
        if (!(state.getBlock() instanceof BaseRailBlock rail))
            throw new IllegalArgumentException("Aim at a ship rail");
        double rise = state.getValue(rail.getShapeProperty()).isAscending() ? .5 : 0;
        var q = ctx.pose().toWorld(new LocalPos(p.getX()-7.5,p.getY()-128+.0625+rise,p.getZ()-7.5));
        var world = ctx.player().getServer().overworld();
        var type = stack.is(Items.MINECART) ? Type.RIDEABLE : stack.is(Items.CHEST_MINECART) ? Type.CHEST
                : stack.is(Items.HOPPER_MINECART) ? Type.HOPPER : stack.is(Items.FURNACE_MINECART) ? Type.FURNACE
                : stack.is(Items.TNT_MINECART) ? Type.TNT : null;
        if (type==null) throw new IllegalArgumentException("Unsupported minecart");
        var cart = AbstractMinecart.createMinecart(world,q.x(),q.y(),q.z(),type);
        if (stack.hasCustomHoverName()) cart.setCustomName(stack.getHoverName());
        if (!world.noCollision(cart,cart.getBoundingBox()) || !world.addFreshEntity(cart))
            throw new IllegalArgumentException("Cart obstructed");
        var yard = (ServerLevel)ctx.chunk().getLevel();
        ShipyardProbe.of(yard).sync.rails.previous.put(cart,ctx.pose());
        if (!ctx.player().isCreative()) stack.shrink(1);
        return true;
    }

    // A detached vanilla cart evaluates track shape, slopes, braking and acceleration.
    // Only the overworld entity owns inventory, passengers and lifetime.
    private static final class Guide extends Minecart {
        Guide(ServerLevel yard, LocalPos p) { super(yard,p.x()+8,p.y()+128,p.z()+8); }
        void follow(BlockPos rail, BlockState state) { moveAlongTrack(rail,state); }
    }

    public static boolean step(AbstractMinecart cart) {
        if (!(cart.level instanceof ServerLevel world) || world.dimension()!=net.minecraft.world.level.Level.OVERWORLD)
            return false;
        var yard = world.getServer().getLevel(ShipyardLevel.KEY);
        if (yard==null) return false;
        var sync = ShipyardProbe.of(yard).sync;
        var run = sync.currentRun();
        if (run==null) return false;
        var now = ShipAutomation.pose(run);
        var prev = sync.rails.previous.remove(cart);
        var before = prev==null ? now : prev;
        var local = before.toLocal(new WorldPos(cart.getX(),cart.getY(),cart.getZ()));
        var at = BlockPos.containing(local.x()+8,local.y()+128,local.z()+8);
        if (prev==null && ShipAutomation.index(at)<0 && ShipAutomation.index(at.below())<0) return false;
        if (ShipAutomation.index(at.below())>=0 && BaseRailBlock.isRail(yard,at.below())) at = at.below();
        var state = ShipAutomation.index(at)<0 ? Blocks.AIR.defaultBlockState() : yard.getBlockState(at);
        var v = cart.getDeltaMovement();
        var velocity = before.toLocal(new WorldVec(v.x,v.y,v.z));
        if (ShipAutomation.index(at)<0 || !(state.getBlock() instanceof BaseRailBlock rail)) {
            if (prev!=null) {
                var released = VelocityTransfer.releaseVelocity(ShipPlayerMovement.motion(before,now,run.motion()),
                        local,new LocalVel(velocity.x(),velocity.y(),velocity.z()));
                cart.setDeltaMovement(released.x(),released.y(),released.z());
            }
            return false;
        }
        double above = local.y()+128-at.getY();
        if (above>(state.getValue(rail.getShapeProperty()).isAscending()?1.2:.35)) return false;
        var guide = new Guide(yard,local);
        guide.setDeltaMovement(velocity.x(),0,velocity.z());
        if (cart.getFirstPassenger() instanceof net.minecraft.world.entity.player.Player rider
                && rider.zza>0 && v.horizontalDistanceSqr()<.01) {
            var look = rider.getLookAngle();
            var along = before.toLocal(new WorldVec(look.x,0,look.z));
            guide.setDeltaMovement(along.x()*.1,0,along.z()*.1);
        }
        guide.follow(at,state);
        var p = now.toWorld(new LocalPos(guide.getX()-8,guide.getY()-128,guide.getZ()-8));
        var delta = guide.getDeltaMovement();
        var out = now.toWorld(new LocalVec(delta.x,delta.y,delta.z));
        var box = cart.getBoundingBox().move(p.x()-cart.getX(),p.y()-cart.getY(),p.z()-cart.getZ());
        if (world.getChunkSource().getChunkNow((int)Math.floor(p.x())>>4,(int)Math.floor(p.z())>>4)!=null
                && world.noCollision(cart,box)) {
            cart.setPos(p.x(),p.y(),p.z());
            cart.setDeltaMovement(out.x(),out.y(),out.z());
        } else cart.setDeltaMovement(0,0,0);
        cart.fallDistance = 0;
        sync.rails.previous.put(cart,now);
        if (state.is(Blocks.ACTIVATOR_RAIL)) cart.activateMinecart(at.getX(),at.getY(),at.getZ(),
                state.getValue(PoweredRailBlock.POWERED));
        if (state.is(Blocks.DETECTOR_RAIL)) state.entityInside(yard,at,cart);
        return true;
    }
}
