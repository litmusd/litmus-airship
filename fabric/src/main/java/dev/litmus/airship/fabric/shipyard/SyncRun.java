package dev.litmus.airship.fabric.shipyard;

import dev.litmus.airship.core.math.ShipTransform2D;
import dev.litmus.airship.fabric.sync.DeckSnapshot;
import dev.litmus.airship.fabric.sync.ShipSyncCodec.*;

import java.util.*;
import java.util.function.Consumer;

/** One server-thread run. Only the motion clock advances while subscribers change. */
final class SyncRun<V> {
    private final UUID id = UUID.randomUUID();
    private final Sample origin;
    private final DeckSnapshot deck;
    private final Map<V, Consumer<Message>> viewers = new HashMap<>();
    private Sample current;
    private boolean moving;
    private long snapshots, poses;

    SyncRun(Sample origin, DeckSnapshot deck) {
        this.origin = current = origin;
        this.deck = deck;
    }

    void watch(V viewer, Consumer<Message> send) {
        if (viewers.putIfAbsent(viewer, send) == null) {
            send.accept(new Start(id, current, deck));
            snapshots++;
        }
    }

    void disconnect(V viewer) {
        viewers.remove(viewer);
    }

    void remove(V viewer) {
        var send = viewers.remove(viewer);
        if (send != null) send.accept(new Stop(id));
    }

    void stop() {
        for (var viewer : List.copyOf(viewers.keySet())) remove(viewer);
    }

    void run() {
        if (moving) throw new IllegalStateException("Already moving");
        moving = true;
    }

    void tick() {
        if (!moving) return;
        long tick = current.tick() + 1;
        double angle = 2 * Math.PI * (tick % 360) / 360;
        current = new Sample(tick, origin.x() + 4 * Math.sin(angle), origin.y(),
                origin.z() + 4 * (1 - Math.cos(angle)), ShipTransform2D.wrapYaw(angle));
        var pose = new Pose(id, current);
        for (var send : viewers.values()) send.accept(pose);
        poses += viewers.size();
    }

    String status() {
        return "ship=" + id + " " + current + " moving=" + moving + " viewers=" + viewers.size()
                + " snapshots=" + snapshots + " poses=" + poses;
    }
}
