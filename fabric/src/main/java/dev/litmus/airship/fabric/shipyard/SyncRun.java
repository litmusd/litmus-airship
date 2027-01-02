package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.ShipTransform2D;
import dev.litmus.airship.fabric.sync.ShipUpdateCodec.*;
import dev.litmus.airship.fabric.sync.ShipImage;
import dev.litmus.airship.fabric.sync.ProbeMotion;
import dev.litmus.airship.fabric.sync.ShipSyncCodec.*;

import java.util.*;
import java.util.function.ToDoubleBiFunction;

/** One server-thread run. Only the motion clock advances while subscribers change. */
final class SyncRun<V> {
    static final class Geometry {
        private ShipImage image;
        private long revision;

        Geometry(ShipImage image) { this.image = image; }
        long revision() { return revision; }
        ShipImage image() { return image; }

        List<ShipImage.Edit> publish(ShipImage next) {
            List<ShipImage.Edit> edits = new ArrayList<>();
            for (int i = 0; i < ShipImage.SIZE; i++)
                if (image.get(i) != next.get(i)) edits.add(new ShipImage.Edit(i, next.get(i)));
            if (!edits.isEmpty()) {
                revision = Math.incrementExact(revision);
                image = next;
            }
            return List.copyOf(edits);
        }
    }

    private final UUID id = UUID.randomUUID();
    private Sample origin;
    private int orbitStep;
    private int turnLeft, shiftLeft;
    interface Guard { String test(Sample from, Sample to, ShipImage image); }
    private Guard guard = (a,b,i) -> null;
    private String blocked;
    void guard(Guard value) { guard = value; }

    void shift(int blocks) {
        requireStationary();
        shiftLeft = blocks * 8;
    }
    private boolean publishHold;
    private ProbeMotion motion = ProbeMotion.STILL;
    private Geometry geometry;
    private final Map<V, Viewer> viewers = new HashMap<>();
    private final ToDoubleBiFunction<V, Sample> distanceSquared;

    @FunctionalInterface
    interface Delivery {
        boolean send(Packet packet);
    }

    private static final class Viewer {
        final Delivery delivery;
        boolean inRange, visible;
        long starts, deltas, bytes, poses, stops;

        Viewer(Delivery delivery) { this.delivery = delivery; }

        void hide(UUID id) {
            if (!visible) return;
            if (delivery.send(new Stop(id))) stops++;
            visible = false;
        }

        @Override public String toString() {
            return "starts=" + starts + " deltas=" + deltas + " geometryBytes=" + bytes
                    + " poses=" + poses + " stops=" + stops + " visible=" + visible;
        }
    }

    private Sample current;
    private boolean moving;
    private int unsettled;
    private long snapshots, poses, batches, scans, nanos;

    SyncRun(Sample origin) {
        this(origin, (viewer, pose) -> 0);
    }

    SyncRun(Sample origin, ToDoubleBiFunction<V, Sample> distanceSquared) {
        this.distanceSquared = distanceSquared;
        this.origin = current = origin;
    }

    void captureNanos(long elapsed) {
        scans++;
        nanos += elapsed;
    }

    boolean visible(V viewer) {
        var state = viewers.get(viewer);
        return state != null && state.visible;
    }

    boolean accepts(V viewer, dev.litmus.airship.fabric.sync.EditRequest request) {
        return visible(viewer) && unsettled==0 && id.equals(request.ship())
                && geometry!=null && geometry.revision()==request.revision();
    }

    UUID id() { return id; }
    boolean matches(UUID ship) { return id.equals(ship); }

    Sample sample() { return current; }
    ShipImage image() { return geometry.image(); }

    void watch(V viewer, Delivery delivery) {
        viewers.putIfAbsent(viewer, new Viewer(delivery));
    }

    void resync(V viewer) {
        var state = viewers.get(viewer);
        if (state == null || !state.visible) throw new IllegalStateException("Watch within range first");
        state.hide(id);
    }

    void disconnect(V viewer) {
        viewers.remove(viewer);
    }

    void remove(V viewer) {
        var state = viewers.remove(viewer);
        if (state != null) state.hide(id);
    }

    void stop() {
        for (var viewer : List.copyOf(viewers.keySet())) remove(viewer);
    }

    void run() {
        requireStationary();
        origin = current;
        orbitStep = 0;
        moving = true;
    }

    void requireStationary() {
        if (moving || turnLeft != 0 || shiftLeft != 0) throw new IllegalStateException("Pause the ship first");
    }

    void pause() {
        publishHold |= moving || turnLeft != 0 || shiftLeft != 0;
        moving = false;
        turnLeft = shiftLeft = 0;
    }

    void yaw(int degrees) {
        requireStationary();
        double arc = ShipTransform2D.shortestYawDelta(current.yaw(), Math.toRadians(degrees));
        turnLeft = (int)Math.round(Math.toDegrees(arc));
    }

    ProbeMotion motion() { return motion; }

    private boolean advancePose() {
        if (!moving && turnLeft == 0 && shiftLeft == 0 && !publishHold) return false;
        var before = current;
        long tick = Math.incrementExact(current.tick());
        publishHold = false;
        if (moving) {
            orbitStep = (orbitStep + 1) % 360;
            double angle = origin.yaw() + 2 * Math.PI * orbitStep / 360;
            current = new Sample(tick, origin.x() + 4 * (Math.sin(angle) - Math.sin(origin.yaw())),
                    origin.y(), origin.z() + 4 * (Math.cos(origin.yaw()) - Math.cos(angle)),
                    ShipTransform2D.wrapYaw(angle));
        } else if (shiftLeft != 0) {
            int direction = Integer.signum(shiftLeft);
            shiftLeft -= direction;
            publishHold = shiftLeft == 0;
            current = new Sample(tick,before.x()+direction*.125,before.y(),before.z(),before.yaw());
        } else {
            int step = Integer.signum(turnLeft);
            turnLeft -= step;
            publishHold = step != 0 && turnLeft == 0;
            double yaw = step == 0 ? current.yaw()
                    : Math.toRadians(Math.round(Math.toDegrees(current.yaw())) + step);
            current = new Sample(tick,current.x(),current.y(),current.z(),ShipTransform2D.wrapYaw(yaw));
        }
        blocked = guard.test(before,current,geometry.image());
        if (blocked != null) {
            pause();
            publishHold = false;
            current = new Sample(tick,before.x(),before.y(),before.z(),before.yaw());
        }
        motion = ProbeMotion.between(before,current);
        return true;
    }

    void hold(String reason) {
        if (geometry == null) throw new IllegalStateException("Invalid initial capture: " + reason);
        if (++unsettled > 20) throw new IllegalStateException("Piston timeout: " + reason);
        deliver(null);
    }

    void tick(ShipImage image) {
        unsettled = 0;
        boolean initial = geometry == null;
        if (initial) geometry = new Geometry(image);
        long base = geometry.revision();
        var edits = geometry.publish(image);
        if (initial || !edits.isEmpty()) {
            String conflict = guard.test(current,current,geometry.image());
            if (conflict != null) throw new IllegalStateException("Unsafe geometry: " + conflict);
        }
        var delta = edits.isEmpty() ? null : new Delta(id, base, geometry.revision(), edits);
        deliver(delta);
    }

    private void deliver(Delta delta) {
        boolean publish = advancePose();
        var pose = new Pose(id, current);
        viewers.forEach((viewer, state) -> {
            double d2 = distanceSquared.applyAsDouble(viewer, current);
            state.inRange = state.inRange ? d2 < 80 * 80 : unsettled == 0 && d2 <= 64 * 64;
            if (!state.inRange) {
                state.hide(id);
                return;
            }
            if (!state.visible) {
                if (unsettled > 0) return;
                if (!state.delivery.send(new Bootstrap(id, current, geometry.revision(), geometry.image()))) return;
                state.visible = true;
                state.starts++;
                state.bytes += 2112;
                snapshots++;
                return;
            }
            if (delta != null) {
                if (!state.delivery.send(delta)) return;
                state.deltas++;
                state.bytes += 34 + 4L * delta.edits().size();
                batches++;
            }
            if (publish && state.delivery.send(pose)) {
                state.poses++;
                poses++;
            }
        });
    }

    String status() {
        return "ship=" + id + " " + current + " moving=" + moving + " turnRemaining=" + turnLeft + " shiftSteps=" + shiftLeft + " blocked=" + blocked + " viewers=" + viewers.size()
                + " snapshots=" + snapshots + " poses=" + poses + " revision=" + (geometry == null ? "pending" : geometry.revision())
                + " batches=" + batches + " scans=" + scans + " meanNs=" + nanos / Math.max(1, scans)
                + " subscriptions=" + viewers;
    }
}
