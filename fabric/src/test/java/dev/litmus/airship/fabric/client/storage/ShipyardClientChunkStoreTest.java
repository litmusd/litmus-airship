package dev.litmus.airship.fabric.client.storage;

import static org.junit.jupiter.api.Assertions.*;

import dev.litmus.airship.fabric.client.storage.ShipyardClientChunkStore.Section;

import org.junit.jupiter.api.Test;

import java.util.*;

class ShipyardClientChunkStoreTest {
    final UUID a = UUID.randomUUID(), b = UUID.randomUUID();
    final ShipyardClientChunkStore<String> store = new ShipyardClientChunkStore<>("air");

    @Test
    void signedIndicesAndIsolation() {
        for (int i : new int[] {-17, -16, -1, 0, 15, 16}) {
            Section s = Section.at(a, i, i, i);
            assertEquals(Math.floorDiv(i, 16), s.x());
            store.load(s);
            store.load(Section.at(b, i, i, i));
            store.edit(a, i, i, i, "a" + i);
            assertEquals("air", store.read(b, i, i, i).orElseThrow());
        }
        for (int i : new int[] {-17, -16, -1, 0, 15, 16})
            assertEquals("a" + i, store.read(a, i, i, i).orElseThrow());
        store.unload(Section.at(a, 0, 0, 0));
        assertTrue(store.read(a, 0, 0, 0).isEmpty());
        assertThrows(IllegalStateException.class, () -> store.edit(a, 0, 0, 0, "missing"));
        var section = Section.at(a, -1, -1, -1);
        store.replace(section, Map.of(4095, "corner"));
        assertEquals("corner", store.read(a, -1, -1, -1).orElseThrow());
        assertEquals("air", store.read(a, -16, -16, -16).orElseThrow());
    }

    @Test
    void coalescesCornersAndInvalidatesOnArrivalAndRemoval() {
        Section center = new Section(a, 0, 0, 0),
                corner = new Section(a, -1, -1, -1),
                far = new Section(a, 3, 0, 0);
        store.load(center);
        store.load(far);
        store.drainDirty();
        store.load(corner);
        assertEquals(Set.of(center, corner), store.drainDirty());
        store.edit(a, 0, 0, 0, "fence");
        store.edit(a, 0, 0, 0, "glass");
        assertEquals(Set.of(center, corner), store.drainDirty());
        store.edit(a, 0, 0, 0, "glass");
        assertTrue(store.drainDirty().isEmpty());
        store.edit(a, 3, 4, 5, "stone");
        assertEquals(Set.of(center), store.drainDirty());
        store.unload(corner);
        assertEquals(Set.of(center, corner), store.drainDirty());
    }
}
