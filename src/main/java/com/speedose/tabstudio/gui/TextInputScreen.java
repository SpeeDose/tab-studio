package com.speedose.tabstudio.gui;


import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Consumer;

public class TextInputScreen extends Screen {
	private static final int GOLD = 0xFFD6A935;
	private static final int BG = 0xEE171717;
	private static final int ROW = 0xFF242424;
	private final Screen parent;
	private final String label;
	private final String initialValue;
	private final int maxLength;
	private final Consumer<String> setter;
	private boolean allowEmpty;
	private TextFieldWidget valueField;
	private String error = "";
	private int windowX;
	private int windowY;
	private int windowW;
	private int windowH;
	private int labelHeight;

	public TextInputScreen(Screen parent, String label, String initialValue, int maxLength, Consumer<String> setter) {
		super(Text.literal("TAB Studio • текст"));
		this.parent = parent;
		this.label = label;
		this.initialValue = initialValue == null ? "" : initialValue;
		this.maxLength = maxLength;
		this.setter = setter;
	}
	public TextInputScreen(Screen parent, String label, String initialValue, int maxLength, Consumer<String> setter, boolean allowEmpty) {
		this(parent, label, initialValue, maxLength, setter);
		this.allowEmpty = allowEmpty;
	}

	@Override
	protected void init() {
		windowW = Math.min(420, width - 32);
		labelHeight = getLabelLines().size() * 11;
		windowH = 145 + Math.max(0, labelHeight - 11);
		windowX = (width - windowW) / 2;
		windowY = (height - windowH) / 2;
		valueField = new TextFieldWidget(textRenderer, windowX + 16, windowY + 58 + Math.max(0, labelHeight - 11), windowW - 32, 20, Text.literal("Значение"));
		valueField.setMaxLength(maxLength);
		valueField.setText(initialValue);
		addDrawableChild(valueField);
		setFocused(valueField);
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
		context.drawTextWithShadow(textRenderer, Text.literal("TAB Studio • текст"), windowX + 16, windowY + 14, 0xFFFFFFFF);
		int labelY = windowY + 34;
		for (OrderedText line : getLabelLines()) {
			context.drawTextWithShadow(textRenderer, line, windowX + 16, labelY, 0xFFE6E6E6);
			labelY += 11;
		}
		super.render(context, mouseX, mouseY, delta);
		if (!error.isBlank()) {
			context.drawTextWithShadow(textRenderer, error, windowX + 16, valueField.getY() + 26, 0xFFFF7777);
		}
		drawButton(context, mouseX, mouseY, windowX + windowW - 136, windowY + windowH - 30, 120, Text.translatable("gui.done").getString(), true);
		drawButton(context, mouseX, mouseY, windowX + windowW - 264, windowY + windowH - 30, 120, Text.translatable("gui.cancel").getString(), false);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		int doneX = windowX + windowW - 136;
		int doneY = windowY + windowH - 30;
		if (inside(click.x(), click.y(), doneX, doneY, 120, 20)) {
			applyValue();
			return true;
		}
		if (inside(click.x(), click.y(), doneX - 128, doneY, 120, 20)) {
			close();
			return true;
		}
		return super.mouseClicked(click, doubled);
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
			close();
			return true;
		}
		if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER) {
			applyValue();
			return true;
		}
		return super.keyPressed(input);
	}

	private void applyValue() {
		String value = valueField.getText().trim();
		if (value.isBlank() && !allowEmpty) {
			error = Text.literal("Введите непустое значение").getString();
			return;
		}
		try {
			setter.accept(value);

			if (MinecraftClient.getInstance().currentScreen == this) close();
		} catch (IllegalArgumentException | IllegalStateException e) {
			error = e.getMessage() == null ? "Некорректное значение" : e.getMessage();
		}
	}

	private void drawButton(DrawContext context, int mouseX, int mouseY, int x, int y, int w, String text, boolean primary) {
		boolean hovered = inside(mouseX, mouseY, x, y, w, 20);
		StudioUi.fillBox(context, x, y, w, 20, hovered && primary ? 0xFF3F3218 : ROW);
		StudioUi.outline(context, x, y, w, 20, primary ? GOLD : 0xFF444444);
		context.drawTextWithShadow(textRenderer, text, x + (w - textRenderer.getWidth(text)) / 2, y + 6, 0xFFFFFFFF);
	}

	private static boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
		return mouseX >= x && mouseY >= y && mouseX < x + w && mouseY < y + h;
	}

	private List<OrderedText> getLabelLines() {
		return textRenderer.wrapLines(Text.literal(label), Math.max(80, windowW - 32));
	}
}
