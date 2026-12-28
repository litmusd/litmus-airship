package dev.litmus.airship.fabric.client.render;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;

class SectionMeshesTest {
    @Test
    void replacementRemovalAndShutdownReleaseExactlyOnce() {
        var released = new ArrayList<String>();
        var meshes = new SectionMeshes<Integer, String>(released::add);
        meshes.put(0, "old");
        meshes.put(1, "control");
        meshes.put(0, "new");
        assertEquals(java.util.List.of("old"), released);
        meshes.remove(0);
        meshes.remove(0);
        assertEquals(1, meshes.size());
        meshes.clear();
        meshes.clear();
        assertEquals(java.util.List.of("old", "new", "control"), released);
        assertEquals(0, meshes.size());
    }
}
