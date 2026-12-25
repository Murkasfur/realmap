package net.murkas.realmap;

import java.nio.file.Path;

/** What the mod needs from its loader. A port to another loader implements this and {@link Config.Store}. */
public interface Platform {
    Path gameDir();
    boolean isModLoaded(String id);
    String modVersion();
}
