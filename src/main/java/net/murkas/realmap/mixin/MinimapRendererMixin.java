package net.murkas.realmap.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.murkas.realmap.Config;
import net.murkas.realmap.MapControls;
import net.murkas.realmap.WorldScale;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xaero.common.minimap.render.MinimapRenderer;
import xaero.hud.minimap.Minimap;
import xaero.hud.minimap.info.render.InfoDisplayRenderer;
import xaero.hud.minimap.module.MinimapSession;

@Mixin(value = MinimapRenderer.class, remap = false)
public abstract class MinimapRendererMixin {
    /** The text under the minimap is drawn last, in units where the map box starts at x, y and has a 9 px frame. */
    @WrapOperation(method = "renderMinimap", at = @At(value = "INVOKE", target = "Lxaero/hud/minimap/info/render/InfoDisplayRenderer;render(Lnet/minecraft/client/gui/GuiGraphics;Lxaero/hud/minimap/module/MinimapSession;Lxaero/hud/minimap/Minimap;IILnet/minecraft/core/BlockPos;IIFLnet/minecraft/client/renderer/MultiBufferSource$BufferSource;)V"))
    private void realmap$credit(InfoDisplayRenderer self, GuiGraphics g, MinimapSession session, Minimap minimap, int height, int size, BlockPos pos,
                                int x, int y, float scale, MultiBufferSource.BufferSource buffers, Operation<Void> original) {
        original.call(self, g, session, minimap, height, size, pos, x, y, scale, buffers);
        var level = Minecraft.getInstance().level;
        if (Config.MINIMAP.get() && level != null && level.dimension() == Level.OVERWORLD && WorldScale.get() > 0
                && !session.getProcessor().isCaveModeDisplayed())
            MapControls.minimapCredit(g, x + 9, y + size - 9, size - 18);
    }
}
