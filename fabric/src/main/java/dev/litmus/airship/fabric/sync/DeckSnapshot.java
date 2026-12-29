package dev.litmus.airship.fabric.sync;

import java.nio.ByteBuffer;
import java.util.Arrays;

/** Immutable row-major deck, addressed in ship-local coordinates. */
public final class DeckSnapshot {
    public static final int STONE = 0, YELLOW = 1, RED = 2, BLUE = 3;
    private final byte[] cells;

    public DeckSnapshot(byte[] cells) {
        if (cells.length != 256) throw new IllegalArgumentException("Expected 256 deck cells");
        this.cells = cells.clone();
        for (byte cell : this.cells)
            if (cell < STONE || cell > BLUE) throw new IllegalArgumentException("Unknown deck state");
    }

    public int at(int x, int z) {
        if (x < -8 || x > 7 || z < -8 || z > 7) throw new IndexOutOfBoundsException();
        return cells[(z + 8) * 16 + x + 8];
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof DeckSnapshot deck && Arrays.equals(cells, deck.cells);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(cells);
    }

    void write(ByteBuffer out) {
        out.put(cells);
    }
}
