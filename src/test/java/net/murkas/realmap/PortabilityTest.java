package net.murkas.realmap;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Keeps the shared code free of loader classes, so a port only has to replace the neoforge package. */
class PortabilityTest {
    @Test void onlyTheNeoForgePackageUsesNeoForge() throws Exception {
        Path root = Path.of("src/main/java/net/murkas/realmap");
        List<Path> files;
        try (var s = Files.walk(root)) { files = s.filter(p -> p.toString().endsWith(".java")).toList(); }
        for (Path p : files)
            if (!p.startsWith(root.resolve("neoforge")))
                assertFalse(Files.readString(p).contains("net.neoforged"), p.toString());
    }
}
