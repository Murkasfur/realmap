package net.murkas.realmap.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.murkas.realmap.Config;
import net.murkas.realmap.Overlay;
import net.murkas.realmap.WorldScale;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.common.graphics.CustomVertexConsumers;
import xaero.common.minimap.MinimapProcessor;
import xaero.common.minimap.render.MinimapFBORenderer;
import xaero.hud.minimap.module.MinimapSession;

@Mixin(value = MinimapFBORenderer.class, remap = false)
public abstract class MinimapFBORendererMixin {
    /**
     * Right before Xaero finishes its unrotated north-up map picture. The matrix there puts the player's block at the
     * centre of a 512x512 picture and scales by zoom, so Xaero itself rotates, crops and adds icons on top afterwards.
     */
    @Inject(method = "renderChunksToFBO", at = @At(value = "INVOKE", target = "Lxaero/common/graphics/ImprovedFramebuffer;unbindWrite()V", ordinal = 0))
    private void realmap$overlay(MinimapSession session, GuiGraphics g, MinimapProcessor p, Vec3 pos, ResourceKey<Level> dim, double dimScale,
                                 int viewW, float partial, int level, boolean useWorldMap, boolean lockedNorth, int shape, double ps, double pc,
                                 boolean cave, CustomVertexConsumers cvc, CallbackInfo ci) {
        if (!Config.MINIMAP.get() || dim != Level.OVERWORLD || p.isCaveModeDisplayed()) return;
        double metres = WorldScale.get();
        if (metres <= 0) return;
        double zoom = ((MinimapRendererAccessor) this).realmap$zoom();
        int x = Mth.floor(pos.x), z = Mth.floor(pos.z);
        if (zoom == 0.5) { x = x >> 1 << 1; z = z >> 1 << 1; }
        Overlay.draw(new Matrix4f(), x, z, 256 / zoom, 256 / zoom, zoom, metres, Overlay.alpha());
    }
}
