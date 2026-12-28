package dev.litmus.airship.fabric.client.storage;

import static dev.litmus.airship.core.collision.SectionOccupancyBitmap.*;

import java.util.*;

/** Client-thread sparse snapshots. Absent sections differ from loaded empty sections. */
public final class ShipyardClientChunkStore<T> {
    public record Section(UUID ship, int x, int y, int z) {
        public static Section at(UUID ship, int x, int y, int z) {
            return new Section(ship, sectionCoord(x), sectionCoord(y), sectionCoord(z));
        }
    }

    private final T air;
    private final Map<Section, Map<Integer, T>> sections = new LinkedHashMap<>();
    private final Set<Section> dirty = new LinkedHashSet<>();

    public ShipyardClientChunkStore(T air) {
        this.air = Objects.requireNonNull(air);
    }

    private static int index(int x, int y, int z) {
        return localInSection(y) << 8 | localInSection(z) << 4 | localInSection(x);
    }

    public Optional<T> read(UUID ship, int x, int y, int z) {
        var data = sections.get(Section.at(ship, x, y, z));
        return data == null
                ? Optional.empty()
                : Optional.of(data.getOrDefault(index(x, y, z), air));
    }

    public void load(Section key) {
        if (!sections.containsKey(key)) replace(key, Map.of());
    }

    public void replace(Section key, Map<Integer, T> snapshot) {
        var copy = new HashMap<Integer, T>();
        snapshot.forEach(
                (i, v) -> {
                    if (i < 0 || i >= 4096) throw new IllegalArgumentException("Outside section");
                    if (!air.equals(v)) copy.put(i, Objects.requireNonNull(v));
                });
        if (!copy.equals(sections.put(key, copy))) invalidate(key, 0, 0, 0, 15, 15, 15);
    }

    public void unload(Section key) {
        if (sections.remove(key) != null) invalidate(key, 0, 0, 0, 15, 15, 15);
    }

    public void edit(UUID ship, int x, int y, int z, T value) {
        Objects.requireNonNull(value);
        var key = Section.at(ship, x, y, z);
        var data = sections.get(key);
        if (data == null) throw new IllegalStateException("Section not loaded");
        int i = index(x, y, z);
        if (value.equals(data.getOrDefault(i, air))) return;
        if (value.equals(air)) data.remove(i);
        else data.put(i, value);
        int u = localInSection(x), v = localInSection(y), w = localInSection(z);
        invalidate(key, u, v, w, u, v, w);
    }

    // Include the one-block halo sampled by face culling and ambient occlusion.
    private void invalidate(Section key, int x0, int y0, int z0, int x1, int y1, int z1) {
        dirty.add(key);
        for (int x = sectionCoord(x0 - 1); x <= sectionCoord(x1 + 1); x++)
            for (int y = sectionCoord(y0 - 1); y <= sectionCoord(y1 + 1); y++)
                for (int z = sectionCoord(z0 - 1); z <= sectionCoord(z1 + 1); z++) {
                    var neighbor = new Section(key.ship, key.x + x, key.y + y, key.z + z);
                    if (sections.containsKey(neighbor)) dirty.add(neighbor);
                }
    }

    public void invalidateAll() {
        dirty.addAll(sections.keySet());
    }

    public Set<Section> drainDirty() {
        var result = new LinkedHashSet<>(dirty);
        dirty.clear();
        return result;
    }

    public Optional<Map<Integer, T>> snapshot(Section key) {
        return Optional.ofNullable(sections.get(key)).map(Map::copyOf);
    }
}
