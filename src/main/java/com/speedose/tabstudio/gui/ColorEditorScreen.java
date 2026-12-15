package com.speedose.tabstudio.gui;


import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.function.IntConsumer;

public class ColorEditorScreen extends Screen {
    private static final int GOLD = 0xFFD6A935;
    private static final int BG = 0xEE171717;
    private static final int ROW = 0xFF242424;
    private final Screen parent;
    private final IntConsumer setter;
    private int red;
    private int green;
    private int blue;
    private TextFieldWidget hexField;
    private int windowX;
    private int windowY;
    private int windowW;
    private int windowH;
    private Slider draggingSlider;

    public ColorEditorScreen(Screen parent, int initialColor, IntConsumer setter) {
        super(Text.literal("TAB Studio • редактор цвета"));
        this.parent = parent;
        this.setter = setter;
        this.red = (initialColor >> 16) & 255;
        this.green = (initialColor >> 8) & 255;
        this.blue = initialColor & 255;
    }

    @Override
    protected void init() {
        windowW = Math.min(430, width - 32);
        windowH = 210;
        windowX = (width - windowW) / 2;
        windowY = (height - windowH) / 2;
        hexField = new TextFieldWidget(textRenderer, windowX + 16, windowY + 42, 130, 20, Text.literal("HEX цвет"));
        hexField.setMaxLength(7);
        hexField.setText(formatHex());
        hexField.setChangedListener(this::parseHex);
        addDrawableChild(hexField);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(parent);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0x66000000);
        StudioUi.fillBox(context, windowX, windowY, windowW, windowH, BG);
        StudioUi.outline(context, windowX, windowY, windowW, windowH, GOLD);
        context.drawTextWithShadow(textRenderer, Text.literal("TAB Studio • редактор цвета"), windowX + 16, windowY + 14, 0xFFFFFFFF);
        super.render(context, mouseX, mouseY, delta);

        drawPreview(context);
        drawSlider(context, mouseX, mouseY, Slider.RED, windowY + 82, red, 0xFFFF5555);
        drawSlider(context, mouseX, mouseY, Slider.GREEN, windowY + 112, green, 0xFF55FF55);
        drawSlider(context, mouseX, mouseY, Slider.BLUE, windowY + 142, blue, 0xFF5555FF);
        drawButton(context, mouseX, mouseY, windowX + windowW - 136, windowY + windowH - 30, 120, Text.translatable("gui.done").getString(), true);
        drawButton(context, mouseX, mouseY, windowX + windowW - 264, windowY + windowH - 30, 120, Text.translatable("gui.cancel").getString(), false);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (inside(click.x(), click.y(), sliderX(), windowY + 78, sliderW(), 18)) {
            draggingSlider = Slider.RED;
            updateSlider(click.x());
            return true;
        }
        if (inside(click.x(), click.y(), sliderX(), windowY + 108, sliderW(), 18)) {
            draggingSlider = Slider.GREEN;
            updateSlider(click.x());
            return true;
        }
        if (inside(click.x(), click.y(), sliderX(), windowY + 138, sliderW(), 18)) {
            draggingSlider = Slider.BLUE;
            updateSlider(click.x());
            return true;
        }
        int doneX = windowX + windowW - 136;
        int doneY = windowY + windowH - 30;
        if (inside(click.x(), click.y(), doneX, doneY, 120, 20)) {
            setter.accept(getColor());

            close();
            return true;
        }
        if (inside(click.x(), click.y(), doneX - 128, doneY, 120, 20)) {
            close();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (draggingSlider != null) {
            updateSlider(click.x());
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        draggingSlider = null;
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    private void drawPreview(DrawContext context) {
        int x = windowX + windowW - 70;
        StudioUi.fillBox(context, x, windowY + 40, 42, 42, 0xFF101010);
        StudioUi.fillBox(context, x + 4, windowY + 44, 34, 34, 0xFF000000 | getColor());
        StudioUi.outline(context, x, windowY + 40, 42, 42, 0xFF555555);
    }

    private void drawSlider(DrawContext context, int mouseX, int mouseY, Slider slider, int y, int value, int color) {
        String name = switch (slider) {
            case RED -> "R";
            case GREEN -> "G";
            case BLUE -> "B";
        };
        context.drawTextWithShadow(textRenderer, name + ": " + value, windowX + 16, y - 3, color);
        int x = sliderX();
        int w = sliderW();
        StudioUi.fillBox(context, x, y, w, 4, 0xFF3A3A3A);
        int filled = (int)(w * (value / 255.0D));
        StudioUi.fillBox(context, x, y, filled, 4, color);
        StudioUi.fillBox(context, x + filled - 2, y - 5, 4, 14, 0xFFFFFFFF);
    }

    private void drawButton(DrawContext context, int mouseX, int mouseY, int x, int y, int w, String text, boolean primary) {
        boolean hovered = inside(mouseX, mouseY, x, y, w, 20);
        StudioUi.fillBox(context, x, y, w, 20, hovered && primary ? 0xFF3F3218 : ROW);
        StudioUi.outline(context, x, y, w, 20, primary ? GOLD : 0xFF444444);
        context.drawTextWithShadow(textRenderer, text, x + (w - textRenderer.getWidth(text)) / 2, y + 6, 0xFFFFFFFF);
    }

    private void updateSlider(double mouseX) {
        int value = (int)Math.round(Math.clamp((mouseX - sliderX()) / (double)sliderW(), 0.0D, 1.0D) * 255.0D);
        switch (draggingSlider) {
            case RED -> red = value;
            case GREEN -> green = value;
            case BLUE -> blue = value;
        }
        hexField.setText(formatHex());
    }

    private void parseHex(String value) {
        String normalized = value.startsWith("#") ? value.substring(1) : value;
        if (!normalized.matches("[0-9a-fA-F]{6}")) {
            return;
        }
        int color = Integer.parseInt(normalized, 16);
        red = (color >> 16) & 255;
        green = (color >> 8) & 255;
        blue = color & 255;
    }

    private String formatHex() {
        return String.format(Locale.ROOT, "#%06X", getColor());
    }

    private int getColor() {
        return red << 16 | green << 8 | blue;
    }

    private int sliderX() {
        return windowX + 82;
    }

    private int sliderW() {
        return windowW - 112;
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseY >= y && mouseX < x + w && mouseY < y + h;
    }

    private enum Slider {
        RED,
        GREEN,
        BLUE
    }
}
