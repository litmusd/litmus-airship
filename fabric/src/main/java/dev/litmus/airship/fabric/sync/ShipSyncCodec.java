package dev.litmus.airship.fabric.sync;

import java.nio.ByteBuffer;
import java.util.Objects;
import java.util.UUID;

public final class ShipSyncCodec {
    private ShipSyncCodec() {}

    public enum Kind {
        START("sync_start_v1", 312), POSE("sync_pose_v1", 56), STOP("sync_stop_v1", 16);

        public final String path;
        public final int size;

        Kind(String path, int size) {
            this.path = path;
            this.size = size;
        }
    }

    public record Sample(long tick, double x, double y, double z, double yaw) {
        public Sample {
            if (tick < 0 || !Double.isFinite(x) || !Double.isFinite(y)
                    || !Double.isFinite(z) || !Double.isFinite(yaw))
                throw new IllegalArgumentException("Invalid ship sample");
        }
    }

    public sealed interface Message permits Start, Pose, Stop {
        UUID id();
        Kind kind();
    }

    public record Start(UUID id, Sample sample, DeckSnapshot deck) implements Message {
        public Start {
            Objects.requireNonNull(id);
            Objects.requireNonNull(sample);
            Objects.requireNonNull(deck);
        }
        public Kind kind() { return Kind.START; }
    }

    public record Pose(UUID id, Sample sample) implements Message, ShipUpdateCodec.Packet {
        public Pose {
            Objects.requireNonNull(id);
            Objects.requireNonNull(sample);
        }
        public Kind kind() { return Kind.POSE; }
    }

    public record Stop(UUID id) implements Message, ShipUpdateCodec.Packet {
        public Stop { Objects.requireNonNull(id); }
        public Kind kind() { return Kind.STOP; }
    }

    public static byte[] encode(Message message) {
        var out = ByteBuffer.allocate(message.kind().size);
        out.putLong(message.id().getMostSignificantBits()).putLong(message.id().getLeastSignificantBits());
        if (message instanceof Stop) return out.array();
        Sample s = message instanceof Pose pose ? pose.sample() : ((Start) message).sample();
        out.putLong(s.tick()).putDouble(s.x()).putDouble(s.y()).putDouble(s.z()).putDouble(s.yaw());
        if (message instanceof Start start) start.deck().write(out);
        return out.array();
    }

    public static Message decode(Kind kind, byte[] bytes) {
        if (bytes.length != kind.size) throw new IllegalArgumentException("Invalid " + kind + " length");
        var in = ByteBuffer.wrap(bytes);
        UUID id = new UUID(in.getLong(), in.getLong());
        if (kind == Kind.STOP) return new Stop(id);
        var sample = new Sample(in.getLong(), in.getDouble(), in.getDouble(), in.getDouble(), in.getDouble());
        if (kind == Kind.POSE) return new Pose(id, sample);
        byte[] cells = new byte[256];
        in.get(cells);
        return new Start(id, sample, new DeckSnapshot(cells));
    }
}
