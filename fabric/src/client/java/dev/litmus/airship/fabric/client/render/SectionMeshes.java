package dev.litmus.airship.fabric.client.render;

import java.util.*;
import java.util.function.*;

final class SectionMeshes<K, V> {
    private final Map<K, V> buffers = new LinkedHashMap<>();
    private final Consumer<V> dispose;

    SectionMeshes(Consumer<V> dispose) {
        this.dispose = dispose;
    }

    void put(K key, V value) {
        var old = buffers.put(key, value);
        if (old != null && old != value) dispose.accept(old);
    }

    void remove(K key) {
        var old = buffers.remove(key);
        if (old != null) dispose.accept(old);
    }

    int size() {
        return buffers.size();
    }

    void forEach(BiConsumer<K, V> draw) {
        buffers.forEach(draw);
    }

    void clear() {
        buffers.values().forEach(dispose);
        buffers.clear();
    }
}
