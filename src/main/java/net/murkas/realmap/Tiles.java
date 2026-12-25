package net.murkas.realmap;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/** Loads map tiles: memory, then disk, then network. All public methods run on the render thread. */
final class Tiles {
    private static final int MAX_TEXTURES = 320;
    private static final int UPLOADS_PER_FRAME = 6;
    /** Used only when a server sends no caching headers; the OpenStreetMap policy asks for at least 7 days then. */
    private static final long DEFAULT_TTL_MS = Duration.ofDays(7).toMillis();
    private static final long RETRY_MS = 30_000;
    private static final String USER_AGENT = "RealMap/" + RealMap.version() + " (Minecraft mod; +https://github.com/Murkasfur/realmap; contact: info@murkas.net)";

    record Key(Layer layer, int z, int x, int y) {}

    private static final class Entry {
        ResourceLocation texture;
        boolean loading;
        long retryAt;
        volatile long wantedFrame;
    }

    private record Loaded(Key key, Entry entry, NativeImage image) {}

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
            if (l.image == null) { l.entry.retryAt = System.currentTimeMillis() + RETRY_MS; continue; }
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

    private static void trim() {
        if (ENTRIES.size() <= MAX_TEXTURES) return;
        List<ResourceLocation> old = new ArrayList<>();
        Iterator<Map.Entry<Key, Entry>> it = ENTRIES.entrySet().iterator();
        while (ENTRIES.size() - old.size() > MAX_TEXTURES && it.hasNext()) {
            Entry e = it.next().getValue();
            if (e.loading) continue;
            it.remove();
            if (e.texture != null) old.add(e.texture);
            if (ENTRIES.size() <= MAX_TEXTURES) break;
        }
        old.forEach(Minecraft.getInstance().getTextureManager()::release);
    }

    private static void load(Key key, Entry entry, String url) {
        NativeImage image = null;
        try {
            // Not on screen for about two seconds: drop it instead of downloading what nobody sees.
            if (frame - entry.wantedFrame <= 125) image = decode(bytes(key, url));
        } catch (Exception ex) {
            LogUtils.getLogger().debug("[realmap] Tile {} failed: {}", key, ex.toString());
        }
        READY.add(new Loaded(key, entry, image));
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
        Path file = FMLPaths.GAMEDIR.get().resolve("realmap-tiles").resolve(folder).resolve(key.z + "/" + key.x + "/" + key.y + ".tile");
        Path tag = file.resolveSibling(key.y + ".etag");
        boolean onDisk = Files.isRegularFile(file);
        if (onDisk && System.currentTimeMillis() < Files.getLastModifiedTime(file).toMillis()) return Files.readAllBytes(file);
        try {
            HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20)).header("User-Agent", USER_AGENT);
            if (onDisk && Files.isRegularFile(tag)) req.header("If-None-Match", Files.readString(tag));
            HttpResponse<byte[]> res = client().send(req.build(), HttpResponse.BodyHandlers.ofByteArray());
            FileTime expires = FileTime.fromMillis(System.currentTimeMillis() + lifetime(res));
            if (res.statusCode() == 304 && onDisk) {
                Files.setLastModifiedTime(file, expires);
                return Files.readAllBytes(file);
            }
            if (res.statusCode() != 200) throw new IOException("HTTP " + res.statusCode());
            Files.createDirectories(file.getParent());
            Path tmp = Files.createTempFile(file.getParent(), "t", ".tmp");
            Files.write(tmp, res.body());
            Files.setLastModifiedTime(tmp, expires);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            String etag = res.headers().firstValue("etag").orElse(null);
            if (etag != null) Files.writeString(tag, etag); else Files.deleteIfExists(tag);
            return res.body();
        } catch (IOException ex) {
            if (onDisk) return Files.readAllBytes(file);
            throw ex;
        }
    }

    private static final Pattern MAX_AGE = Pattern.compile("(?:^|[ ,])max-age=(\\d{1,9})");

    private static long lifetime(HttpResponse<?> res) {
        Matcher m = MAX_AGE.matcher(res.headers().firstValue("cache-control").orElse(""));
        if (m.find()) return Long.parseLong(m.group(1)) * 1000;
        try {
            String e = res.headers().firstValue("expires").orElse(null);
            if (e != null) return Math.max(0, ZonedDateTime.parse(e, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - System.currentTimeMillis());
        } catch (DateTimeParseException ignored) {
            // an unreadable date counts as no date
        }
        return DEFAULT_TTL_MS;
    }

    private static synchronized HttpClient client() {
        if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL)
                .proxy(java.net.ProxySelector.getDefault()).build();
        return http;
    }

    private Tiles() {}
}
