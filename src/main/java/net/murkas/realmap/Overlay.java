package net.murkas.realmap;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/** Draws web-map tiles in block coordinates. Tellus uses the same Mercator projection, so tiles stay straight. */
public final class Overlay {
    private static final double EQUATOR = 4.0075017E7;

    /**
     * @param pose     maps (block - origin) to the screen
     * @param originX  block drawn at 0,0 (as double, subtracted before going to float)
     * @param halfW    half of the visible area, in blocks
     * @param pxPerBlock screen pixels per block, used to pick the tile zoom
     */
    public static void draw(Matrix4f pose, double originX, double originZ, double halfW, double halfH, double pxPerBlock, double metres, float alpha) {
        if (metres <= 0 || pxPerBlock <= 0 || alpha <= 0) return;
        Layer layer = Layer.current();
        double blocks = EQUATOR / metres;
        int z = Mth.clamp((int) Math.round(Math.log(blocks * pxPerBlock / 256.0) / Math.log(2)), 0, layer.maxZoom());
        int n = 1 << z;
        double size = blocks / n;
        int x0 = Mth.floor((originX - halfW + blocks / 2) / size), x1 = Mth.floor((originX + halfW + blocks / 2) / size);
        int y0 = Math.max(0, Mth.floor((originZ - halfH + blocks / 2) / size)), y1 = Math.min(n - 1, Mth.floor((originZ + halfH + blocks / 2) / size));
        if ((long) (x1 - x0 + 1) * (y1 - y0 + 1) > 200) return;

        Tiles.beginDraw();
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST), blend = GL11.glIsEnabled(GL11.GL_BLEND), cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        int a = Math.round(alpha * 255);
        for (int ty = y0; ty <= y1; ty++) {
            for (int tx = x0; tx <= x1; tx++) {
                float left = (float) (tx * size - blocks / 2 - originX), top = (float) (ty * size - blocks / 2 - originZ);
                float right = (float) ((tx + 1) * size - blocks / 2 - originX), bottom = (float) ((ty + 1) * size - blocks / 2 - originZ);
                int wx = Math.floorMod(tx, n);
                ResourceLocation tex = Tiles.get(new Tiles.Key(layer, z, wx, ty), true);
                float u0 = 0, v0 = 0, span = 1;
                // Until the tile arrives, show the matching part of a coarser one.
                for (int up = 1; tex == null && up <= 5 && up <= z; up++) {
                    tex = Tiles.get(new Tiles.Key(layer, z - up, wx >> up, ty >> up), false);
                    if (tex != null) {
                        span = 1f / (1 << up);
                        u0 = (wx & ((1 << up) - 1)) * span;
                        v0 = (ty & ((1 << up) - 1)) * span;
                    }
                }
                if (tex != null) quad(pose, tex, left, top, right, bottom, u0, v0, span, a);
            }
        }
        RenderSystem.defaultBlendFunc();
        if (!blend) RenderSystem.disableBlend();
        if (depth) RenderSystem.enableDepthTest();
        if (cull) RenderSystem.enableCull();
    }

    private static void quad(Matrix4f pose, ResourceLocation tex, float l, float t, float r, float b, float u, float v, float s, int a) {
        RenderSystem.setShaderTexture(0, tex);
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        bb.addVertex(pose, l, b, 0).setUv(u, v + s).setColor(255, 255, 255, a);
        bb.addVertex(pose, r, b, 0).setUv(u + s, v + s).setColor(255, 255, 255, a);
        bb.addVertex(pose, r, t, 0).setUv(u + s, v).setColor(255, 255, 255, a);
        bb.addVertex(pose, l, t, 0).setUv(u, v).setColor(255, 255, 255, a);
        BufferUploader.drawWithShader(bb.buildOrThrow());
    }

    public static float alpha() { return Config.OPACITY.get() / 100f; }

    private Overlay() {}
}
