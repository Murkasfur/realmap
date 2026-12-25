package net.murkas.realmap.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.murkas.realmap.Config;
import net.murkas.realmap.MapControls;
import net.murkas.realmap.Overlay;
import net.murkas.realmap.WorldScale;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.map.MapProcessor;
import xaero.map.gui.GuiMap;
import xaero.map.world.MapDimension;

@Mixin(value = GuiMap.class, remap = false)
public abstract class GuiMapMixin extends Screen {
    @Shadow private double cameraX;
    @Shadow private double cameraZ;
    @Shadow private double scale;
    @Shadow private MapProcessor mapProcessor;
    @Shadow public static boolean hiddenUI;

    @Shadow public abstract <T extends GuiEventListener & Renderable & NarratableEntry> T addButton(T widget);

    private GuiMapMixin(Component c) { super(c); }

    @Unique private boolean realmap$visible() {
        if (!Config.WORLD_MAP.get() || WorldScale.get() <= 0) return false;
        // Xaero numbers cave layers; this value stands for the surface.
        if (mapProcessor.getCurrentCaveLayer() != Integer.MAX_VALUE) return false;
        MapDimension d = mapProcessor.getMapWorld().getFutureDimension();
        return d != null && d.getDimId() == Level.OVERWORLD;
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void realmap$buttons(CallbackInfo ci) {
        addButton(new MapControls.Toggle(2, 66, "world", Config.WORLD_MAP));
        addButton(new MapControls.Toggle(24, 66, "minimap", Config.MINIMAP));
        addButton(new MapControls.LayerButton(46, 66));
        addButton(new MapControls.Opacity(2, 88));
    }

    /** After the map picture and before waypoints and arrows. The pose here maps (block - camera) to the screen. */
    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lxaero/map/radar/tracker/PlayerTrackerMapElementRenderer;update(Lnet/minecraft/client/Minecraft;)V"))
    private void realmap$overlay(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        if (!realmap$visible()) return;
        var w = Minecraft.getInstance().getWindow();
        Overlay.draw(g.pose().last().pose(), cameraX, cameraZ, w.getWidth() / 2.0 / scale, w.getHeight() / 2.0 / scale, scale, WorldScale.get(), Overlay.alpha());
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void realmap$credit(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        if (!hiddenUI && realmap$visible()) MapControls.attribution(g, width, height);
    }
}
