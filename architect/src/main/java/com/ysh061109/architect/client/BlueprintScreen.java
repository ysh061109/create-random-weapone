package com.ysh061109.architect.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import com.ysh061109.architect.Sounds;
import com.ysh061109.architect.net.Network;
import com.ysh061109.architect.net.UploadPacket;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * A blue blueprint sheet that unrolls open, lists the .nbt files under {@code <game dir>/schematics}, and lets
 * the player flip through and pick one. Confirming sends the raw file to the server to build.
 */
public final class BlueprintScreen extends Screen {
	private static final int ROWS = 8;

	private final List<Path> files = new ArrayList<>();
	private int selected;
	private int scroll;
	private int age;
	private Button confirmButton;

	public BlueprintScreen() {
		super(Component.translatable("architect.picker.title"));
	}

	public static Path folder() {
		return FMLPaths.GAMEDIR.get().resolve("schematics");
	}

	@Override
	protected void init() {
		files.clear();
		Path dir = folder();
		try {
			Files.createDirectories(dir);
			try (Stream<Path> list = Files.list(dir)) {
				list.filter(p -> p.toString().endsWith(".nbt")).sorted().forEach(files::add);
			}
		} catch (IOException ignored) {
			// an empty list is shown below; nothing more to do
		}
		selected = Math.min(selected, Math.max(0, files.size() - 1));
		int panelWidth = 220, bottom = height / 2 + 70;
		confirmButton = addRenderableWidget(Button.builder(Component.translatable("architect.picker.confirm"), b -> confirm())
			.bounds(width / 2 - panelWidth / 2 + 10, bottom - 24, 90, 20)
			.build());
		confirmButton.active = !files.isEmpty();
		addRenderableWidget(Button.builder(Component.translatable("architect.picker.cancel"), b -> onClose())
			.bounds(width / 2 + panelWidth / 2 - 100, bottom - 24, 90, 20)
			.build());
		if (minecraft != null && minecraft.player != null)
			minecraft.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
		if (minecraft != null)
			minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance
				.forUI(Sounds.UNFURL.get(), 1f));
	}

	@Override
	public void tick() {
		age++;
	}

	private void move(int delta) {
		if (files.isEmpty())
			return;
		selected = Math.floorMod(selected + delta, files.size());
		if (selected < scroll)
			scroll = selected;
		if (selected >= scroll + ROWS)
			scroll = selected - ROWS + 1;
		if (minecraft != null)
			minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(Sounds.FLIP.get(), 1f));
	}

	private void confirm() {
		if (files.isEmpty() || selected >= files.size())
			return;
		try {
			byte[] data = Files.readAllBytes(files.get(selected));
			Network.sendToServer(new UploadPacket(data));
			if (minecraft != null && minecraft.player != null)
				minecraft.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
			if (minecraft != null)
				minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(Sounds.CONFIRM.get(), 1f));
			onClose();
		} catch (IOException ignored) {
			// the file vanished or can't be read; just leave the picker open
		}
	}

	@Override
	public boolean keyPressed(int key, int scanCode, int modifiers) {
		if (key == 265) { // up
			move(-1);
			return true;
		}
		if (key == 264) { // down
			move(1);
			return true;
		}
		if (key == 257 || key == 335) { // enter
			confirm();
			return true;
		}
		return super.keyPressed(key, scanCode, modifiers);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double hDelta, double vDelta) {
		move(vDelta < 0 ? 1 : -1);
		return true;
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		int panelWidth = 220, panelHeight = unrollHeight(), top = height / 2 - panelHeight / 2;
		int listTop = top + 34, rowHeight = 14;
		int left = width / 2 - panelWidth / 2 + 10, right = width / 2 + panelWidth / 2 - 10;
		if (x >= left && x <= right) {
			int row = (int) ((y - listTop) / rowHeight);
			if (row >= 0 && row < ROWS && scroll + row < files.size()) {
				if (scroll + row == selected)
					confirm();
				else {
					selected = scroll + row;
					if (minecraft != null)
						minecraft.getSoundManager()
							.play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(Sounds.FLIP.get(), 1f));
				}
				return true;
			}
		}
		return super.mouseClicked(x, y, button);
	}

	private int unrollHeight() {
		int full = 34 + ROWS * 14 + 40;
		return (int) (full * Math.min(1.0, age / 8.0));
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		renderBackground(g);
		int panelWidth = 220;
		int panelHeight = unrollHeight();
		int left = width / 2 - panelWidth / 2, top = height / 2 - panelHeight / 2;
		// the blueprint: a dark blue sheet with a lighter blue grid, growing open
		g.fill(left, top, left + panelWidth, top + panelHeight, 0xE0123A5C);
		g.fill(left, top, left + panelWidth, top + 2, 0xFF6FB7E8);
		g.fill(left, top + panelHeight - 2, left + panelWidth, top + panelHeight, 0xFF6FB7E8);
		for (int gx = left + 8; gx < left + panelWidth; gx += 16)
			g.fill(gx, top, gx + 1, top + panelHeight, 0x206FB7E8);
		if (panelHeight < 34 + ROWS * 14 + 40)
			return; // still unrolling: nothing readable fits yet
		g.drawCenteredString(font, title, width / 2, top + 10, 0xFFEAF6FF);
		if (files.isEmpty()) {
			g.drawCenteredString(font, Component.translatable("architect.no_schematics").withStyle(ChatFormatting.GRAY),
				width / 2, top + panelHeight / 2, 0xFFBBD8EE);
		} else {
			int listTop = top + 34;
			for (int row = 0; row < ROWS && scroll + row < files.size(); row++) {
				int index = scroll + row;
				int y = listTop + row * 14;
				String name = files.get(index).getFileName().toString();
				if (name.endsWith(".nbt"))
					name = name.substring(0, name.length() - 4);
				if (index == selected)
					g.fill(left + 8, y - 1, left + panelWidth - 8, y + 11, 0x506FB7E8);
				g.drawString(font, name, left + 14, y + 2, index == selected ? 0xFFFFFFFF : 0xFFBBD8EE);
			}
		}
		g.drawCenteredString(font, Component.translatable("architect.picker.hint").withStyle(ChatFormatting.GRAY),
			width / 2, top + panelHeight - 36, 0xFF8FB9D8);
		super.render(g, mouseX, mouseY, partialTick);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
