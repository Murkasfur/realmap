package net.murkas.realmap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

/** The buttons added to Xaero's full-screen map. */
public final class MapControls {
    public static final class Toggle extends Button {
        private final ModConfigSpec.BooleanValue value;
        private final String name;
        private final ResourceLocation icon;

        public Toggle(int x, int y, String name, ModConfigSpec.BooleanValue value) {
            super(x, y, 20, 20, CommonComponents.EMPTY, b -> {}, DEFAULT_NARRATION);
            this.value = value;
            this.name = name;
            this.icon = ResourceLocation.fromNamespaceAndPath(RealMap.ID, "textures/gui/" + name + ".png");
            refresh();
        }

        private void refresh() {
            Component text = WorldScale.get() <= 0 ? Component.translatable("realmap.noscale")
                    : Component.translatable("realmap." + name + (value.get() ? ".on" : ".off"));
            setMessage(text);
            setTooltip(Tooltip.create(text));
        }

        @Override public void onPress() { Config.toggle(value); refresh(); }

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean on = value.get();
            g.fill(getX(), getY(), getX() + width, getY() + height, isHoveredOrFocused() ? 0xC0606060 : 0xA0202020);
            g.renderOutline(getX(), getY(), width, height, on ? 0xFF55DD66 : 0xFF707070);
            if (!on) g.setColor(0.5f, 0.5f, 0.5f, 1);
            g.blit(icon, getX() + 2, getY() + 2, 0, 0, 16, 16, 16, 16);
            g.setColor(1, 1, 1, 1);
        }
    }

    public static final class Opacity extends AbstractSliderButton {
        private static final int MIN = 5, MAX = 100;

        public Opacity(int x, int y) {
            super(x, y, 92, 14, CommonComponents.EMPTY, (Config.OPACITY.get() - MIN) / (double) (MAX - MIN));
            setTooltip(Tooltip.create(Component.translatable("realmap.opacity.tip")));
            updateMessage();
        }

        private int percent() { return (int) Math.round(MIN + value * (MAX - MIN)); }
        @Override protected void updateMessage() { setMessage(Component.translatable("realmap.opacity", percent())); }
        @Override protected void applyValue() { Config.OPACITY.set(percent()); }
        @Override public boolean keyPressed(int key, int scan, int mods) {
            int before = Config.OPACITY.get();
            boolean used = super.keyPressed(key, scan, mods);
            if (Config.OPACITY.get() != before) Config.OPACITY.save();
            return used;
        }
        @Override public void onRelease(double mx, double my) { super.onRelease(mx, my); Config.OPACITY.save(); }

        @Override public void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            g.fill(getX(), getY(), getX() + width, getY() + height, 0xA0202020);
            g.fill(getX(), getY(), getX() + (int) (value * width), getY() + height, 0x9055DD66);
            g.renderOutline(getX(), getY(), width, height, isHoveredOrFocused() ? 0xFFFFFFFF : 0xFF707070);
            label(g, this);
        }
    }

    /** Centred text, shrunk when a translation is longer than the button. */
    private static void label(GuiGraphics g, AbstractWidget w) {
        var font = Minecraft.getInstance().font;
        float scale = Math.min(1, (w.getWidth() - 4f) / Math.max(1, font.width(w.getMessage())));
        g.pose().pushPose();
        g.pose().translate(w.getX() + w.getWidth() / 2f, w.getY() + w.getHeight() / 2f, 0);
        g.pose().scale(scale, scale, 1);
        g.drawCenteredString(font, w.getMessage(), 0, -4, 0xFFFFFFFF);
        g.pose().popPose();
    }

    /** Steps through streets, topographic and satellite pictures. */
    public static final class LayerButton extends Button {
        public LayerButton(int x, int y) {
            super(x, y, 48, 20, CommonComponents.EMPTY, b -> {}, DEFAULT_NARRATION);
            refresh();
        }

        private void refresh() {
            setMessage(Component.translatable(Layer.current().key()));
            setTooltip(Tooltip.create(Component.translatable("realmap.layer.tip")));
        }

        @Override public void onPress() {
            Config.LAYER.set(Layer.current().next());
            Config.LAYER.save();
            refresh();
        }

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            g.fill(getX(), getY(), getX() + width, getY() + height, isHoveredOrFocused() ? 0xC0606060 : 0xA0202020);
            g.renderOutline(getX(), getY(), width, height, 0xFF707070);
            label(g, this);
        }
    }

    /** Full credit in the corner of the full-screen map. */
    public static void attribution(GuiGraphics g, int width, int height) {
        String s = Layer.current().credit();
        if (s.isBlank()) return;
        var font = Minecraft.getInstance().font;
        float scale = font.width(s) <= width / 2 - 60 ? 1 : 0.75f;
        var lines = font.getSplitter().splitLines(s, (int) ((width / 2f - 60) / scale), Style.EMPTY);
        float bottom = height - 3;
        for (int i = lines.size() - 1; i >= 0; i--, bottom -= 11 * scale) credit(g, lines.get(i).getString(), width - 24, bottom, scale);
    }

    /** Short credit on the minimap's bottom frame, so it hides neither the map nor the compass letters. */
    public static void minimapCredit(GuiGraphics g, float left, float bottom, float size) {
        String s = Layer.current().shortCredit();
        if (s.isBlank()) return;
        float w = Minecraft.getInstance().font.width(s), scale = Math.min(0.5f, size / w);
        credit(g, s, left + (size + w * scale) / 2, bottom + 7, scale);
    }

    private static void credit(GuiGraphics g, String s, float right, float bottom, float scale) {
        var font = Minecraft.getInstance().font;
        int w = font.width(s);
        g.pose().pushPose();
        g.pose().translate(right, bottom, 0);
        g.pose().scale(scale, scale, 1);
        g.fill(-w - 2, -10, 2, 1, 0xA0202020);
        g.drawString(font, s, -w, -8, 0xFFE0E0E0, false);
        g.pose().popPose();
    }

    private MapControls() {}
}
