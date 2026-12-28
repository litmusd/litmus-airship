package dev.litmus.airship.core.stats;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.*;
import java.util.regex.Pattern;

class ArchitectureTest {
    @Test
    void pureCore() throws IOException {
        var forbidden =
                Pattern.compile(
                        "\\b(net\\.(minecraft|fabricmc)|org\\.(joml|spongepowered)|carpet|io\\.netty|Mth)\\b");
        try (var files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                assertFalse(forbidden.matcher(Files.readString(file)).find(), file.toString());
            }
        }
    }
}
