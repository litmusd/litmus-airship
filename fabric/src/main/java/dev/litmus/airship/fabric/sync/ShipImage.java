package dev.litmus.airship.fabric.sync;

/** Immutable local fixture in Y, Z, X order. */
public final class ShipImage {
    public static final int SIZE = 1024;
    public static final int AIR = 4, PISTON = 9, EXTENDED_PISTON = 10, HEAD = 11;
    private final byte[] cells;

    public ShipImage(byte[] source) {
        if (source.length != SIZE) throw new IllegalArgumentException("Invalid volume");
        cells = source.clone();
        for (byte state : cells) validate(state);
    }

    private static void validate(int state) {
        if (state < 0 || state > HEAD) throw new IllegalArgumentException("Invalid state " + state);
    }

    public static int index(int x, int y, int z) {
        if (x < -8 || x > 7 || y < 0 || y > 3 || z < -8 || z > 7)
            throw new IllegalArgumentException("Outside fixture");
        return (y * 16 + z + 8) * 16 + x + 8;
    }

    public byte get(int index) { return cells[index]; }

    public record Edit(int index, int state) {
        public Edit {
            if (index < 0 || index >= SIZE) throw new IllegalArgumentException("Invalid cell");
            validate(state);
        }
    }
}
