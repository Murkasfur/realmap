package net.murkas.realmap;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/** Loads map tiles: memory, then disk, then network. All public methods run on the render thread. */
final class Tiles {
    private static final int MAX_TEXTURES = 640;
    private static final int UPLOADS_PER_FRAME = 6;
    private static final long RETRY_MS = 30_000;
    /** The server says it has no such tile; no use asking again soon. */
    private static final long RETRY_MISSING_MS = 600_000;
    private static final String USER_AGENT = "RealMap/" + RealMap.platform().modVersion() + " (Minecraft mod; +https://github.com/Murkasfur/realmap; contact: info@murkas.net)";

    record Key(Layer layer, int z, int x, int y) {}

    private static final class Entry {
        ResourceLocation texture;
        boolean loading;
        long retryAt;
        /** The server has no such tile, so a coarser one is worth asking for. */
        boolean missing;
        volatile long wantedFrame;
    }

    /** A null image with retryMs 0 means the download was skipped, not that it failed. */
    private record Loaded(Key key, Entry entry, NativeImage image, long retryMs, boolean missing) {}

    private static final class MissingTile extends IOException {
        MissingTile() { super("HTTP 404"); }
    }

    private static final class Refused extends IOException {
        final long waitMs;
        Refused(long waitMs) { super("server asked to wait"); this.waitMs = waitMs; }
    }

    private static final LinkedHashMap<Key, Entry> ENTRIES = new LinkedHashMap<>(256, 0.75f, true);
    private static final ConcurrentLinkedQueue<Loaded> READY = new ConcurrentLinkedQueue<>();
    // Newest request first, so the tiles on screen now come before those the player has scrolled past.
    private static final LinkedBlockingDeque<Runnable> QUEUE = new LinkedBlockingDeque<>() {
        @Override public boolean offer(Runnable r) { return super.offerFirst(r); }
    };
    // Two connections at most, as the OpenStreetMap tile policy asks.
    private static final ThreadPoolExecutor POOL = new ThreadPoolExecutor(2, 2, 30, TimeUnit.SECONDS, QUEUE, r -> {
        Thread t = new Thread(r, "RealMap tile loader");
        t.setDaemon(true);
        return t;
    });
    private static final Object DISK = new Object();
    /** Servers that refused requests, by address, and when to try them again. */
    private static final Map<String, Long> PAUSED_UNTIL = new ConcurrentHashMap<>();
    private static final AtomicBoolean CLEANED = new AtomicBoolean();
    private static HttpClient http;
    private static volatile long frame;
    private static long uploadFrame = -1;
    private static int uploads;

    static void beginDraw() {
        long now = System.nanoTime() / 16_000_000L; // about one step per frame at 60 fps
        frame = now;
        if (uploadFrame != now) { uploadFrame = now; uploads = 0; }
        while (uploads < UPLOADS_PER_FRAME) {
            Loaded l = READY.poll();
            if (l == null) break;
            l.entry.loading = false;
            l.entry.missing = l.missing;
            if (l.image == null) { l.entry.retryAt = l.retryMs == 0 ? 0 : System.currentTimeMillis() + l.retryMs; continue; }
            if (ENTRIES.get(l.key) != l.entry) { l.image.close(); continue; }
            DynamicTexture tex = new DynamicTexture(l.image);
            tex.setFilter(true, false);
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(RealMap.ID, "tile/" + l.key.layer.name().toLowerCase(java.util.Locale.ROOT) + "/" + l.key.z + "/" + l.key.x + "/" + l.key.y);
            Minecraft.getInstance().getTextureManager().register(id, tex);
            l.entry.texture = id;
            uploads++;
        }
        trim();
    }

    /** The tile's texture if it is loaded, otherwise null; asks for it when request is true. */
    static ResourceLocation get(Key key, boolean request) {
        Entry e = request ? ENTRIES.computeIfAbsent(key, k -> new Entry()) : ENTRIES.get(key);
        if (e == null) return null;
        if (request) e.wantedFrame = frame;
        if (e.texture == null && request && !e.loading && System.currentTimeMillis() >= e.retryAt) {
            e.loading = true;
            String url = key.layer.url().replace("{z}", "" + key.z).replace("{x}", "" + key.x).replace("{y}", "" + key.y);
            POOL.execute(() -> load(key, e, url));
        }
        return e.texture;
    }

    /** True when the server said it has no such tile. Other errors must not cause extra requests. */
    static boolean missing(Key key) {
        Entry e = ENTRIES.get(key);
        return e != null && e.missing;
    }

    /**
     * Drops the tiles unseen for longest. Waiting downloads count too: after a fast scroll there can be thousands, and
     * keeping them would push out the pictures on screen. Tiles wanted in the last two seconds always stay.
     */
    private static void trim() {
        if (ENTRIES.size() <= MAX_TEXTURES) return;
        List<ResourceLocation> old = new ArrayList<>();
        Iterator<Entry> it = ENTRIES.values().iterator();
        while (ENTRIES.size() > MAX_TEXTURES && it.hasNext()) {
            Entry e = it.next();
            if (wanted(e)) continue;
            it.remove();
            if (e.texture != null) old.add(e.texture);
        }
        old.forEach(Minecraft.getInstance().getTextureManager()::release);
    }

    private static boolean wanted(Entry e) { return frame - e.wantedFrame <= 125; }

    private static void load(Key key, Entry entry, String url) {
        NativeImage image = null;
        long retry = 0;
        boolean missing = false;
        try {
            cleanOnce();
            // Not on screen for about two seconds: drop it instead of downloading what nobody sees.
            if (wanted(entry)) image = decode(bytes(key, url));
        } catch (Exception ex) {
            missing = ex instanceof MissingTile;
            retry = missing ? RETRY_MISSING_MS : ex instanceof Refused r ? Math.max(1000, r.waitMs) : RETRY_MS;
            LogUtils.getLogger().debug("[realmap] Tile {} failed: {}", key, ex.toString());
        }
        READY.add(new Loaded(key, entry, image, retry, missing));
    }

    private static Path root() { return RealMap.platform().gameDir().resolve("realmap-tiles"); }

    /** Once per game start, on a loader thread: deletes tiles that expired over a week ago. */
    private static void cleanOnce() {
        if (!CLEANED.compareAndSet(false, true) || !Files.isDirectory(root())) return;
        long now = System.currentTimeMillis();
        try {
            Files.walkFileTree(root(), new SimpleFileVisitor<>() {
                @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
                    String name = f.getFileName().toString();
                    synchronized (DISK) {
                        // An .etag has no expiry of its own and goes with its tile; other files are tiles or leftovers.
                        if (!name.endsWith(".etag") && CacheRules.shouldDelete(a.lastModifiedTime().toMillis(), now)) {
                            Files.deleteIfExists(f);
                            Files.deleteIfExists(f.resolveSibling(name.replace(".tile", ".etag")));
                        }
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override public FileVisitResult visitFileFailed(Path f, IOException ex) { return FileVisitResult.CONTINUE; }

                @Override public FileVisitResult postVisitDirectory(Path d, IOException ex) throws IOException {
                    synchronized (DISK) {
                        boolean empty;
                        try (var list = Files.list(d)) { empty = list.findAny().isEmpty(); }
                        if (empty) Files.deleteIfExists(d);
                    }
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException ex) {
            LogUtils.getLogger().warn("[realmap] Could not clean old map tiles: {}", ex.toString());
        }
    }

    /** Minecraft's own reader takes PNG only; satellite tiles are JPEG. */
    private static NativeImage decode(byte[] data) throws IOException {
        ByteBuffer buf = MemoryUtil.memAlloc(data.length).put(data).flip();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var w = stack.mallocInt(1);
            var h = stack.mallocInt(1);
            ByteBuffer px = STBImage.stbi_load_from_memory(buf, w, h, stack.mallocInt(1), 4);
            if (px == null) throw new IOException("Not a picture: " + STBImage.stbi_failure_reason());
            try {
                NativeImage image = new NativeImage(w.get(0), h.get(0), false);
                for (int y = 0; y < h.get(0); y++)
                    for (int x = 0; x < w.get(0); x++) image.setPixelRGBA(x, y, px.getInt((y * w.get(0) + x) * 4));
                return image;
            } finally {
                STBImage.stbi_image_free(px);
            }
        } finally {
            MemoryUtil.memFree(buf);
        }
    }

    /** A stored tile's modification time is the moment it expires; after that the server is asked whether it changed. */
    private static byte[] bytes(Key key, String url) throws IOException, InterruptedException {
        String folder = key.layer == Layer.CUSTOM ? "custom-" + Integer.toHexString(key.layer.url().hashCode())
                : key.layer.name().toLowerCase(java.util.Locale.ROOT);
        Path file = root().resolve(folder).resolve(key.z + "/" + key.x + "/" + key.y + ".tile");
        Path tag = file.resolveSibling(key.y + ".etag");
        byte[] stored = null;
        String storedTag = null;
        synchronized (DISK) {
            if (Files.isRegularFile(file)) {
                stored = Files.readAllBytes(file);
                if (System.currentTimeMillis() < Files.getLastModifiedTime(file).toMillis()) return stored;
                if (Files.isRegularFile(tag)) storedTag = Files.readString(tag);
            }
        }
        // Keyed by address, so switching the custom server starts afresh.
        String server = key.layer.url();
        long wait = PAUSED_UNTIL.getOrDefault(server, 0L) - System.currentTimeMillis();
        if (wait > 0) {
            if (stored != null) return stored;
            throw new Refused(wait);
        }
        try {
            HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20)).header("User-Agent", USER_AGENT);
            if (storedTag != null) req.header("If-None-Match", storedTag);
            HttpResponse<byte[]> res = client().send(req.build(), HttpResponse.BodyHandlers.ofByteArray());
            boolean unchanged = res.statusCode() == 304 && stored != null;
            if (res.statusCode() == 404) throw new MissingTile();
            long asked = System.currentTimeMillis();
            long pause = CacheRules.refusalPause(res.statusCode(), res.headers().firstValue("retry-after").orElse(null), asked);
            if (pause > 0) {
                PAUSED_UNTIL.merge(server, asked + pause, Math::max);
                LogUtils.getLogger().warn("[realmap] {} answered HTTP {}. No new pictures from it for {} min.",
                        URI.create(url).getHost(), res.statusCode(), Math.ceilDiv(pause, 60_000L));
                throw new Refused(pause);
            }
            if (!unchanged && res.statusCode() != 200) throw new IOException("HTTP " + res.statusCode());
            byte[] body = unchanged ? stored : res.body();
            String newTag = res.headers().firstValue("etag").orElse(unchanged ? storedTag : null);
            long now = System.currentTimeMillis();
            long life = CacheRules.lifetime(res.headers().firstValue("cache-control").orElse(null), res.headers().firstValue("expires").orElse(null), now);
            synchronized (DISK) {
                Files.createDirectories(file.getParent());
                Path tmp = Files.createTempFile(file.getParent(), "t", ".tmp");
                Files.write(tmp, body);
                Files.setLastModifiedTime(tmp, FileTime.fromMillis(now + life));
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
                if (newTag != null) Files.writeString(tag, newTag); else Files.deleteIfExists(tag);
            }
            return body;
        } catch (IOException ex) {
            if (stored != null) return stored;
            throw ex;
        }
    }

    private static synchronized HttpClient client() {
        if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL)
                .proxy(java.net.ProxySelector.getDefault()).build();
        return http;
    }

    private Tiles() {}
}
