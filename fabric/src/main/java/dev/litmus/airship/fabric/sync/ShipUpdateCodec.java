package dev.litmus.airship.fabric.sync;

import dev.litmus.airship.fabric.sync.ShipSyncCodec.*;
import dev.litmus.airship.fabric.sync.ShipImage.Edit;
import java.nio.ByteBuffer;
import java.util.*;

public final class ShipUpdateCodec {
    private ShipUpdateCodec() {}

    public enum Channel {
        START("sync_start_v3", 2112), DELTA("sync_delta_v3", 0),
        POSE(Kind.POSE.path, 56), STOP(Kind.STOP.path, 16);

        public final String path;
        private final int size;

        Channel(String path, int size) {
            this.path = path;
            this.size = size;
        }

        public void checkLength(int length, int count) {
            if (this == DELTA ? count < 1 || count > ShipImage.SIZE || length != 34 + 4 * count
                    : length != size)
                throw new IllegalArgumentException("Invalid " + path + " length or count");
        }
    }

    public sealed interface Packet permits Pose, Stop, Bootstrap, Delta {
        UUID id();
        default Channel channel() {
            if (this instanceof Bootstrap) return Channel.START;
            if (this instanceof Delta) return Channel.DELTA;
            if (this instanceof Pose) return Channel.POSE;
            return Channel.STOP;
        }
    }

    public record Bootstrap(UUID id, Sample sample, long revision, ShipImage image) implements Packet {
        public Bootstrap {
            Objects.requireNonNull(id);
            Objects.requireNonNull(sample);
            Objects.requireNonNull(image);
            if (revision < 0) throw new IllegalArgumentException("Negative revision");
        }
    }

    public record Delta(UUID id, long base, long next, List<Edit> edits) implements Packet {
        public Delta {
            Objects.requireNonNull(id);
            if (base < 0 || base == Long.MAX_VALUE || next != base + 1
                    || edits.isEmpty() || edits.size() > ShipImage.SIZE)
                throw new IllegalArgumentException("Invalid delta header");
            edits = List.copyOf(edits);
            int last = -1;
            for (var edit : edits) {
                if (edit.index() <= last) throw new IllegalArgumentException("Unordered delta");
                last = edit.index();
            }
        }
    }

    public static byte[] encode(Packet packet) {
        if (packet instanceof Bootstrap start) {
            var out = ByteBuffer.allocate(2112);
            out.put(ShipSyncCodec.encode(new Pose(start.id(), start.sample()))).putLong(start.revision());
            for (int i = 0; i < ShipImage.SIZE; i++) out.putShort((short)start.image().get(i));
            return out.array();
        }
        if (packet instanceof Delta delta) {
            var out = ByteBuffer.allocate(34 + 4 * delta.edits().size());
            out.putLong(delta.id().getMostSignificantBits()).putLong(delta.id().getLeastSignificantBits())
                    .putLong(delta.base()).putLong(delta.next()).putShort((short) delta.edits().size());
            for (var edit : delta.edits()) out.putShort((short) edit.index()).putShort((short) edit.state());
            return out.array();
        }
        return ShipSyncCodec.encode((Message) packet);
    }

    public static Packet decode(Channel channel, byte[] bytes) {
        var in = ByteBuffer.wrap(bytes);
        channel.checkLength(bytes.length, bytes.length >= 34 ? in.getShort(32) & 65535 : 0);
        if (channel == Channel.POSE) return (Packet) ShipSyncCodec.decode(Kind.POSE, bytes);
        if (channel == Channel.STOP) return (Packet) ShipSyncCodec.decode(Kind.STOP, bytes);
        if (channel == Channel.START) {
            var pose = (Pose) ShipSyncCodec.decode(Kind.POSE, Arrays.copyOf(bytes, 56));
            in.position(64);
            int[] cells = new int[ShipImage.SIZE];
            for (int i=0;i<cells.length;i++) cells[i] = Short.toUnsignedInt(in.getShort());
            return new Bootstrap(pose.id(), pose.sample(), in.getLong(56),new ShipImage(cells));
        }
        var id = new UUID(in.getLong(), in.getLong());
        long base = in.getLong(), next = in.getLong();
        int count = Short.toUnsignedInt(in.getShort());
        List<Edit> edits = new ArrayList<>(count);
        for (int i = 0; i < count; i++) edits.add(new Edit(Short.toUnsignedInt(in.getShort()), Short.toUnsignedInt(in.getShort())));
        return new Delta(id, base, next, edits);
    }
}
