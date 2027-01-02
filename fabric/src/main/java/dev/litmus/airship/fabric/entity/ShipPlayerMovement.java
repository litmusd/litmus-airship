package dev.litmus.airship.fabric.entity;

import dev.litmus.airship.core.entity.*;
import dev.litmus.airship.core.kinematics.*;
import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.LitmusAirshipMod;
import dev.litmus.airship.fabric.sync.ProbeMotion;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import static dev.litmus.airship.core.entity.ShipAttachmentState.*;

/** One watcher on one side of the connection. No world or player references survive unbinding. */
public final class ShipPlayerMovement {
    public interface Holder {
        ShipPlayerMovement airship$getMovement();
        void airship$setMovement(ShipPlayerMovement movement);
    }

    private ShipAttachment attachment;
    ShipMobNavigation navigation;
    ShipPose pose() { return current; }
    ShipCollisionService deck() { return deck; }
    private ShipPose previous;
    private WorldPos projected;
    private ShipCollisionService deck;
    private ShipCollisionService.Result collision;
    private ShipPose current;
    private ProbeMotion mode;
    private double previousY;
    private float renderTurn;
    private boolean docked;

    boolean external(LivingEntity player) {
        return deck!=null && (attachment==null || !eligible(player));
    }

    net.minecraft.world.phys.Vec3 clipExternal(LivingEntity player, net.minecraft.world.phys.Vec3 delta) {
        var start = position(player);
        var body = new ShipCollisionService(deck.blocks(),player.getBbWidth()*.5,player.getBbHeight(),0);
        var result = ShipExternalCollision.clip(body,current,start,delta);
        if (result==delta || result.x==delta.x && result.z==delta.z) return result;
        // Sliding on a rotated wall may introduce a new world-axis displacement.
        var end = new WorldPos(start.x()+result.x,start.y()+result.y,start.z()+result.z);
        var terrain = WorldBoundary.collect(start,end,body.radius(),body.height(),
                new LoadedTerrain(player.level,net.minecraft.world.phys.shapes.CollisionContext.of(player)));
        return terrain!=null && end.equals(terrain.clip(start,end,current))
                ? result : net.minecraft.world.phys.Vec3.ZERO;
    }
    WorldPos projected() { return projected; }
    ShipCollisionService.Result collision() { return collision; }
    boolean docked() { return docked; }

    /** A newly thrown item can hit a cabin wall before its first landing. */
    void launch(ShipCollisionService context, ShipPose pose, WorldPos start) {
        var q = pose.toLocal(start);
        if (q.y()<0 || q.y()>4.5 || !context.clear(q)) return;
        var below = new WorldPos(start.x(),pose.wy(),start.z());
        if (context.board(pose,below,start.y())==null) return;
        attachment = new ShipAttachment(context.supports(q) ? SUPPORTED : SHIP_AIRBORNE,q);
        projected = start;
    }

    /** Vanilla tests offset footprints along X, Z and the diagonal, lowering each by step height. */
    public static boolean sneakSupport(Entity entity, net.minecraft.world.phys.AABB probe) {
        if (!(entity instanceof Player player) || !eligible(player)) return false;
        var m = ((Holder)player).airship$getMovement();
        if (m == null || m.deck == null) return false;
        var feet = m.supported() ? m.attachment.feet() : m.current.toLocal(position(player));
        if (!m.supported() && !player.isOnGround()) return false;
        return sneakSupport(m.deck,m.current,feet,probe.minX-player.getBoundingBox().minX,
                probe.minZ-player.getBoundingBox().minZ);
    }

    static boolean sneakSupport(ShipCollisionService deck, ShipPose pose, LocalPos feet, double dx, double dz) {
        var offset = pose.toLocal(new WorldVec(dx,0,dz));
        return deck.supports(new LocalPos(feet.x()+offset.x(),feet.y(),feet.z()+offset.z()));
    }


    /** Only the owning client turns. Vanilla sends its resulting absolute yaw to the server. */
    public float turnWithShip(Player player, float degrees, boolean snapped) {
        float turn = beginTurn(eligible(player) ? degrees : 0, snapped);
        if (turn != 0) {
            player.setYRot(player.getYRot() + turn);
            player.yHeadRot += turn;
            player.yBodyRot += turn;
        }
        return turn;
    }

    float beginTurn(float degrees, boolean snapped) {
        float turn = attachment == null ? 0 : degrees;
        renderTurn = snapped ? 0 : turn;
        return turn;
    }

    public static float viewYaw(Player player, float vanilla, float partialTick) {
        var movement = ((Holder) player).airship$getMovement();
        if (movement == null || movement.renderTurn == 0 || !eligible(player)) return vanilla;
        return movement.frameYaw(vanilla, partialTick);
    }

    /** LocalPlayer normally returns current yaw even between ticks. Keep mouse input immediate. */
    float frameYaw(float vanilla, float partialTick) {
        return vanilla - (1 - partialTick) * renderTurn;
    }

    public static void bind(Player player, ShipPlayerMovement movement) {
        ((Holder) player).airship$setMovement(movement);
    }

    public void prepare(LivingEntity player, ShipPose pose, ProbeMotion mode, ShipCollisionService.BlocksAt blocks) {
        current = pose;
        this.mode = mode;
        deck = new ShipCollisionService(blocks, player.getBbWidth() * .5,
                player.getBbHeight(), player.maxUpStep());
        if (player instanceof Mob) previousY = player.yo;
        else if (previous == null || player.level.isClientSide) previousY = player.getY();
    }

    public static void afterMove(Entity entity, MoverType type, ShipPlayerMovement movement) {
        if (movement != null && type == MoverType.SELF && entity.level.isClientSide
                && entity instanceof Player player && movement.deck != null)
            movement.apply(player);
    }

    public static boolean floating(Entity entity, boolean vanilla) {
        if (!vanilla || !(entity instanceof Player player)) return vanilla;
        var movement = ((Holder) entity).airship$getMovement();
        if (movement == null || !movement.supported() || !eligible(player)) return vanilla;
        // Re-check the actual packet destination before granting support.
        return !movement.deck.supports(movement.current.toLocal(position(player)));
    }

    private static boolean eligible(LivingEntity entity) {
        if (entity instanceof Mob mob) return ShipMobMovement.walking(mob);
        if (!(entity instanceof Player p)) return false;
        return p.level.dimension() == Level.OVERWORLD && p.isAlive() && !p.isSpectator()
                && !p.isPassenger() && !p.getAbilities().flying && !p.isFallFlying()
                && !p.isSleeping() && !p.noPhysics;
    }

    private static WorldPos position(LivingEntity p) {
        return new WorldPos(p.getX(), p.getY(), p.getZ());
    }

    boolean supported() {
        return attachment != null && attachment.state() == SUPPORTED;
    }

    public static ShipMotionTick motion(ShipPose a, ShipPose b, ProbeMotion mode) {
        double omega = mode.omega;
        double speed = mode == ProbeMotion.ORBIT ? 4 * omega : 0;
        double yaw = ShipTransform2D.wrapYaw(b.yaw() - a.yaw());
        return new ShipMotionTick(a, b, yaw,
                new WorldVel(mode == ProbeMotion.EAST ? .125 : mode == ProbeMotion.WEST ? -.125 : speed * b.cosYaw(), 0, speed * b.sinYaw()), omega);
    }

    ShipAttachment advance(ShipCollisionService context, ShipPose pose, WorldPos end, double startY) {
        collision = null;
        if (attachment == null) {
            attachment = context.board(pose, end, startY);
        } else {
            // Only integrate displacement since the last projection. Never invert the projected
            // position itself. An external relocation must not pull the player back onto the deck.
            var change = new WorldVec(end.x()-projected.x(), end.y()-projected.y(), end.z()-projected.z());
            if (Math.max(Math.abs(change.x()), Math.max(Math.abs(change.y()), Math.abs(change.z()))) > 2) {
                attachment = null;
                return null;
            }
            collision = context.move(attachment, pose.toLocal(change));
            attachment = collision.attachment();
        }
        if (attachment == null) return null;
        projected = pose.toWorld(attachment.feet());
        var result = attachment;
        if (result.state() == WORLD) attachment = null;
        return result;
    }

    ShipAttachment advance(ShipCollisionService context, ShipPose pose, WorldPos end, double startY,
            WorldBoundary.Cells cells) {
        docked = false;
        var next = advance(context,pose,end,startY);
        if (next == null) return null;
        var terrain = WorldBoundary.collect(end,projected,context.radius(),context.height(),cells);
        // Vanilla already handled walking and landing on world terrain. Never drag those feet.
        if (terrain == null || terrain.supports(end)) {
            attachment = null;
            return null;
        }
        var safe = terrain.clip(end,projected,pose);
        if (safe == null) {
            attachment = null;
            return null;
        }
        if (!safe.equals(projected)) {
            // Integrate only the physical correction, never round-trip the whole projection.
            var offset = pose.toLocal(new WorldVec(safe.x()-projected.x(),0,safe.z()-projected.z()));
            var q = next.feet();
            var corrected = new LocalPos(q.x()+offset.x(),q.y(),q.z()+offset.z());
            if (!context.clear(corrected) || (supported() && !context.supports(corrected))) {
                attachment = null;
                return null;
            }
            next = new ShipAttachment(next.state(),corrected);
            if (attachment != null) attachment = next;
            projected = safe;
        }
        if (terrain.supports(projected)) {
            docked = true;
            attachment = null;
            return new ShipAttachment(WORLD,next.feet());
        }
        return next;
    }

    public void apply(LivingEntity player) {
        if (!eligible(player)) {
            attachment = null;
            return;
        }
        var old = attachment == null ? WORLD : attachment.state();
        var tick = motion(previous == null ? current : previous, current, mode);
        previous = current;
        var terrain = new LoadedTerrain(player.level,
                net.minecraft.world.phys.shapes.CollisionContext.of(player));
        var next = advance(deck, current, position(player), previousY, terrain);
        previousY = player.getY();
        if (next == null) return;
        if (player instanceof Player && !player.level.isClientSide && old != next.state())
            LitmusAirshipMod.LOGGER.info("Deck {} -> {} at {}", old, next.state(), next.feet());
        player.setPos(projected.x(), projected.y(), projected.z());
        player.setOnGround(supported() || docked);
        var velocity = player.getDeltaMovement();
        if (collision != null && (collision.blockX() || collision.blockZ() || collision.ceiling())) {
            var v = current.toLocal(new WorldVec(velocity.x, velocity.y, velocity.z));
            var clipped = current.toWorld(new LocalVec(collision.blockX() ? 0 : v.x(),
                    collision.ceiling() ? Math.min(0,v.y()) : v.y(), collision.blockZ() ? 0 : v.z()));
            player.setDeltaMovement(clipped.x(),clipped.y(),clipped.z());
            velocity = player.getDeltaMovement();
            player.horizontalCollision |= collision.blockX() || collision.blockZ();
            player.verticalCollision |= collision.ceiling();
        }
        if (supported() || docked) {
            player.verticalCollision = player.verticalCollisionBelow = true;
            player.fallDistance = 0;
            if (velocity.y < 0) player.setDeltaMovement(velocity.x, 0, velocity.z);
        } else if (next.state() == WORLD) {
            var local = current.toLocal(new WorldVec(velocity.x, velocity.y, velocity.z));
            var released = next.release(tick, new LocalVel(local.x(), local.y(), local.z()));
            player.setDeltaMovement(released.x(), released.y(), released.z());
        }
    }

    // World liquid still exists behind a projected hull. Suppress its push and eye
    // contact only inside an enclosed compartment. Local depth is applied separately.
    static boolean sealed(ShipCollisionService.BlocksAt blocks, LocalPos point) {
        var start = net.minecraft.core.BlockPos.containing(point.x(),point.y(),point.z());
        var pending = new java.util.ArrayDeque<net.minecraft.core.BlockPos>();
        var visited = new java.util.HashSet<net.minecraft.core.BlockPos>();
        pending.add(start);
        while (!pending.isEmpty()) {
            var p = pending.remove();
            if (!visited.add(p)) continue;
            int x=p.getX(), y=p.getY(), z=p.getZ();
            if (x < -8 || x>=8 || z < -8 || z>=8 || y<0 || y>=4) return false;
            var state = blocks.get(x,y,z);
            if (!state.isAir() && !(state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock)) {
                if (p.equals(start)) return false;
                continue;
            }
            for (var face : net.minecraft.core.Direction.values()) pending.add(p.relative(face));
        }
        return true;
    }

    public static net.minecraft.world.level.material.FluidState exterior(Entity entity,
            net.minecraft.world.level.material.FluidState state) {
        if (state.isEmpty() || !(entity instanceof LivingEntity player)) return state;
        var m = ((Holder)player).airship$getMovement();
        if (m==null || m.deck==null || m.current==null) return state;
        var feet = m.current.toLocal(new WorldPos(player.getX(),player.getY()+.001,player.getZ()));
        return sealed(m.deck.blocks(),feet) ? net.minecraft.world.level.material.Fluids.EMPTY.defaultFluidState() : state;
    }

    static double depth(ShipCollisionService.BlocksAt blocks, LocalPos point, double height,
                        net.minecraft.world.level.material.Fluid fluid) {
        int x = (int)Math.floor(point.x()), z = (int)Math.floor(point.z());
        if (x < -8 || x>=8 || z < -8 || z>=8) return 0;
        double depth = 0;
        for (int y=Math.max(0,(int)Math.floor(point.y()));y<4 && y<point.y()+height;y++) {
            var f = blocks.get(x,y,z).getFluidState();
            if (f.isEmpty() || !f.getType().isSame(fluid)) continue;
            var above = y<3 ? blocks.get(x,y+1,z).getFluidState() : null;
            double h = above!=null && f.getType().isSame(above.getType()) ? 1 : f.getOwnHeight();
            depth = Math.max(depth,y+h-point.y());
        }
        return depth;
    }

    public static boolean fluid(Entity entity, boolean vanilla,
            net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid> tag,
            it.unimi.dsi.fastutil.objects.Object2DoubleMap<net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid>> heights) {
        if (vanilla || !(entity instanceof LivingEntity player)) return vanilla;
        var m = ((Holder)player).airship$getMovement();
        if (m==null || m.deck==null || m.current==null) return false;
        var p = m.current.toLocal(new WorldPos(player.getX(),heights==null ? player.getEyeY()-.111 : player.getY(),player.getZ()));
        var fluid = tag==net.minecraft.tags.FluidTags.WATER ? net.minecraft.world.level.material.Fluids.WATER
                : tag==net.minecraft.tags.FluidTags.LAVA ? net.minecraft.world.level.material.Fluids.LAVA : null;
        if (fluid==null) return false;
        double amount = depth(m.deck.blocks(),p,heights==null ? .001 : player.getBbHeight(),fluid);
        if (amount<=0) return false;
        if (heights!=null) heights.put(tag,amount);
        return true;
    }
}
