package com.ysh061109.architect.client;


import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** A button drawn like a drafting label: a Prussian-blue plate with a white keyline, lit up when hovered. */
public final class BlueprintButton extends AbstractWidget {
	private final Runnable action;

	public BlueprintButton(int x, int y, int w, int h, Component message, Runnable action) {
		super(x, y, w, h, message);
		this.action = action;
	}

	@Override
	protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		int x1 = getX(), y1 = getY(), x2 = x1 + getWidth(), y2 = y1 + getHeight();
		boolean hot = active && mouseX >= x1 && mouseX < x2 && mouseY >= y1 && mouseY < y2;
		g.fill(x1, y1, x2, y2, !active ? 0x9C0A2A4E : hot ? 0xF0357FB8 : 0xE61E5E8E);
		outline(g, x1, y1, x2, y2, !active ? 0x667FA6C4 : hot ? 0xFFFFFFFF : 0xCCEAF6FF);
		int color = !active ? 0xFF6F8FA8 : hot ? 0xFFFFFFFF : 0xFFEAF6FF;
		g.drawCenteredString(Minecraft.getInstance().font, getMessage(), x1 + getWidth() / 2, y1 + (getHeight() - 8) / 2, color);
	}

	@Override
	public void onClick(double mouseX, double mouseY) {
		if (active)
			action.run();
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, getMessage());
	}

	/** A one-pixel keyline around a rectangle; shared with the other blueprint-styled screens. */
	public static void outline(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
		g.fill(x1, y1, x2, y1 + 1, color);
		g.fill(x1, y2 - 1, x2, y2, color);
		g.fill(x1, y1, x1 + 1, y2, color);
		g.fill(x2 - 1, y1, x2, y2, color);
	}
}
