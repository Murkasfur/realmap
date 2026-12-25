package net.murkas.realmap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class TranslationsTest {
    private static final Path LANG = Path.of("src/main/resources/assets/realmap/lang");

    @SuppressWarnings("unchecked")
    private static Map<String, String> read(Path p) throws Exception {
        return new TreeMap<>(new Gson().fromJson(Files.readString(p), Map.class));
    }

    @Test void everyLanguageHasEveryLine() throws Exception {
        Map<String, String> english = read(LANG.resolve("en_us.json"));
        List<Path> files;
        try (var s = Files.list(LANG)) { files = s.toList(); }
        for (Path p : files) {
            Map<String, String> t = read(p);
            assertEquals(english.keySet(), t.keySet(), p.toString());
            assertTrue(t.get("realmap.opacity").contains("%s") && t.get("realmap.opacity").contains("%%"), p.toString());
        }
    }
}
