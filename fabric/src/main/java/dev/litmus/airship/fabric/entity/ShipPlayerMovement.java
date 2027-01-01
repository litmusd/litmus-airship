package dev.litmus.airship.fabric.entity;

import dev.litmus.airship.core.entity.*;
import dev.litmus.airship.core.kinematics.*;
import dev.litmus.airship.core.math.*;
import dev.litmus.airship.fabric.LitmusAirshipMod;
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
    private ShipPose previous;
    private WorldPos projected;
    private ShipCollisionService deck;
    private ShipCollisionService.Result collision;
    private ShipPose current;
    private boolean orbiting;
    private double previousY;
    private float renderTurn;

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

    public void prepare(Player player, ShipPose pose, boolean orbiting, ShipCollisionService.BlocksAt blocks) {
        current = pose;
        this.orbiting = orbiting;
        deck = new ShipCollisionService(blocks, player.getBbWidth() * .5,
                player.getBbHeight(), player.maxUpStep());
        if (previous == null || player.level.isClientSide) previousY = player.getY();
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

    private static boolean eligible(Player p) {
        return p.level.dimension() == Level.OVERWORLD && p.isAlive() && !p.isSpectator()
                && !p.isPassenger() && !p.getAbilities().flying && !p.isFallFlying()
                && !p.isSleeping() && !p.noPhysics;
    }

    private static WorldPos position(Player p) {
        return new WorldPos(p.getX(), p.getY(), p.getZ());
    }

    boolean supported() {
        return attachment != null && attachment.state() == SUPPORTED;
    }

    static ShipMotionTick motion(ShipPose a, ShipPose b, boolean orbiting) {
        // The orbit never pauses after tick zero. Differentiate its curve even if
        // a client tick consumed multiple samples or reused the previous one.
        double omega = orbiting ? Math.PI / 180 : 0;
        double yaw = ShipTransform2D.wrapYaw(b.yaw() - a.yaw());
        return new ShipMotionTick(a, b, yaw,
                new WorldVel(4 * omega * b.cosYaw(), 0, 4 * omega * b.sinYaw()), omega);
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

    public void apply(Player player) {
        if (!eligible(player)) {
            attachment = null;
            return;
        }
        var old = attachment == null ? WORLD : attachment.state();
        var tick = motion(previous == null ? current : previous, current, orbiting);
        previous = current;
        var next = advance(deck, current, position(player), previousY);
        previousY = player.getY();
        if (next == null) return;
        if (!player.level.isClientSide && old != next.state())
            LitmusAirshipMod.LOGGER.info("Deck {} -> {} at {}", old, next.state(), next.feet());
        player.setPos(projected.x(), projected.y(), projected.z());
        player.setOnGround(supported());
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
        if (supported()) {
            player.verticalCollision = player.verticalCollisionBelow = true;
            player.fallDistance = 0;
            if (velocity.y < 0) player.setDeltaMovement(velocity.x, 0, velocity.z);
        } else if (next.state() == WORLD) {
            var local = current.toLocal(new WorldVec(velocity.x, velocity.y, velocity.z));
            var released = next.release(tick, new LocalVel(local.x(), local.y(), local.z()));
            player.setDeltaMovement(released.x(), released.y(), released.z());
        }
    }
}
