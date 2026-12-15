package com.ysh061109.architect.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import com.ysh061109.architect.Schem;
import com.ysh061109.architect.Schematics;
import com.ysh061109.architect.Sounds;
import com.ysh061109.architect.net.Network;
import com.ysh061109.architect.net.PreviewPacket;
import com.ysh061109.architect.net.UploadPacket;

import java.util.Comparator;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * A cyanotype-style blueprint sheet. It rolls out between two scroll rods, the drafting grid and frame are
 * inked in, the file list is drawn row by row, and a dimension line measures the file under the cursor.
 * Confirming sends the raw file to the server to build.
 *
 * <p>Animation is driven by {@code age} (client ticks) plus {@code partialTick}, so motion stays smooth
 * at any frame rate. Colours follow real cyanotype prints: a deep Prussian-blue ground with white ink.
 */
public final class BlueprintScreen extends Screen {
	private static final int ROWS = 8;
	private static final int PANEL_W = 240;
	private static final int LIST_TOP = 30;
	private static final int ROW_H = 14;
	private static final int FULL_H = 202;
	private static final int UNROLL_TICKS = 14;
	/** The requirements panel beside the sheet, and the gap between them. */
	private static final int REQ_W = 176, GAP = 10, REQ_ROW_H = 26;
	private static final int GREEN = 0xFF7CFF9A, RED = 0xFFFF8A8A, AMBER = 0xFFFFD27A;

	// cyanotype palette
	private static final int PRUSSIAN_TOP = 0xF21E5E8E, PRUSSIAN_BOTTOM = 0xF20A2A4E;
	private static final int INK = 0xFFEAF6FF, INK_DIM = 0xFFA9D2EE, INK_FAINT = 0xFF6FA8D0;
	private static final int ROLLER_LIGHT = 0xFFD2DCE6, ROLLER_DARK = 0xFF55606C;
	private static final int MINOR_GRID = 0x1C9FD8FF, MAJOR_GRID = 0x4A9FD8FF;

	/** Fibre speckles, generated once so the paper keeps the same texture every frame. */
	private static final float[][] SPECKLES = new float[160][3];
	static {
		Random random = new Random(29);
		for (float[] s : SPECKLES) {
			s[0] = random.nextFloat();
			s[1] = random.nextFloat();
			s[2] = random.nextFloat() < 0.3f ? 1f : 0.5f;
		}
	}

	private final List<Path> files = new ArrayList<>();
	private final List<Long> sizes = new ArrayList<>();
	private int selected;
	private int scroll;
	private int age;
	private BlueprintButton confirmButton, cancelButton;
	private boolean committed;

	/** One mod the selected file needs: its block count, whether it's installed, and a block to show as its icon. */
	private record Need(String namespace, String name, int blocks, boolean installed, ItemStack icon) {}
	private List<Need> needs = new ArrayList<>();
	private int needsFor = -1;
	private boolean needsBroken;

	public BlueprintScreen() {
		super(Component.translatable("architect.picker.title"));
	}

	public static Path folder() {
		return FMLPaths.GAMEDIR.get().resolve("schematics");
	}

	@Override
	protected void init() {
		files.clear();
		sizes.clear();
		Path dir = folder();
		try {
			Files.createDirectories(dir);
			try (Stream<Path> list = Files.list(dir)) {
				list.filter(p -> p.toString().endsWith(".nbt")).sorted().forEach(files::add);
			}
		} catch (IOException ignored) {
			// an empty list is shown below; nothing more to do
		}
		for (Path p : files) {
			long size = 0;
			try {
				size = Files.size(p);
			} catch (IOException ignored) {
				// unknown size shows as 0 KB
			}
			sizes.add(size);
		}
		selected = Math.min(selected, Math.max(0, files.size() - 1));
		int top = finalTop(), bottom = top + FULL_H;
		int left = sheetLeft(), right = left + PANEL_W;
		confirmButton = addRenderableWidget(new BlueprintButton(left + 14, bottom - 26, 100, 20,
			Component.translatable("architect.picker.confirm"), this::confirm));
		confirmButton.active = !files.isEmpty();
		cancelButton = addRenderableWidget(new BlueprintButton(right - 114, bottom - 26, 100, 20,
			Component.translatable("architect.picker.cancel"), this::onClose));
		sendPreview();
		if (minecraft != null && minecraft.player != null)
			minecraft.player.swing(InteractionHand.MAIN_HAND);
		if (minecraft != null)
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(Sounds.UNFURL.get(), 1f));
	}

	private int finalTop() {
		return height / 2 - FULL_H / 2;
	}

	/** The sheet and the requirements panel are centred together, so the sheet's own left edge moves with the width. */
	private int sheetLeft() {
		return width / 2 - (PANEL_W + GAP + REQ_W) / 2;
	}

	/** Works out which mods the selected file needs, once per selection. */
	private void loadNeeds() {
		if (needsFor == selected)
			return;
		needsFor = selected;
		needs = new ArrayList<>();
		needsBroken = false;
		if (files.isEmpty() || selected >= files.size())
			return;
		try {
			Schem schem = Schematics.parse(Files.readAllBytes(files.get(selected)), Integer.MAX_VALUE);
			Map<String, Integer> blocksByMod = new TreeMap<>();
			Map<String, String> bestBlock = new TreeMap<>();
			Map<String, Integer> bestCount = new TreeMap<>();
			for (Map.Entry<String, Integer> e : schem.sources().entrySet()) {
				String id = e.getKey();
				int colon = id.indexOf(':');
				String ns = colon < 0 ? "minecraft" : id.substring(0, colon);
				blocksByMod.merge(ns, e.getValue(), Integer::sum);
				if (e.getValue() > bestCount.getOrDefault(ns, 0)) {
					bestCount.put(ns, e.getValue());
					bestBlock.put(ns, id);
				}
			}
			for (Map.Entry<String, Integer> e : blocksByMod.entrySet()) {
				String ns = e.getKey();
				Item item = BuiltInRegistries.BLOCK.get(new ResourceLocation(bestBlock.get(ns))).asItem();
				if (item == Items.AIR)
					item = Items.BARRIER; // a block with no item form still gets an icon
				boolean installed = ns.equals("minecraft") || ModList.get().isLoaded(ns);
				String name = ModList.get().getModContainerById(ns).map(c -> c.getModInfo().getDisplayName()).orElse(ns);
				needs.add(new Need(ns, name, e.getValue(), installed, new ItemStack(item)));
			}
			// missing mods first, then the ones with the most blocks
			needs.sort(Comparator.comparing(Need::installed).thenComparing(Need::blocks, Comparator.reverseOrder()));
		} catch (IOException | RuntimeException e) {
			needsBroken = true;
		}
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
		playFlip();
		sendPreview();
	}

	/** Tells the server (and so everyone nearby) which schematic is under the cursor; "" means nothing is shown. */
	private void sendPreview() {
		String name = files.isEmpty() || selected >= files.size() ? "" : displayName(selected);
		Network.sendToServer(new PreviewPacket(name));
	}

	private String displayName(int index) {
		String name = files.get(index).getFileName().toString();
		if (name.endsWith(".nbt"))
			name = name.substring(0, name.length() - 4);
		return name.length() > 64 ? name.substring(0, 64) : name;
	}

	private void playFlip() {
		if (minecraft != null)
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(Sounds.FLIP.get(), 1f));
	}

	private void confirm() {
		if (files.isEmpty() || selected >= files.size())
			return;
		try {
			byte[] data = Files.readAllBytes(files.get(selected));
			Network.sendToServer(new UploadPacket(displayName(selected), data));
			committed = true;
			if (minecraft != null && minecraft.player != null)
				minecraft.player.swing(InteractionHand.MAIN_HAND);
			if (minecraft != null)
				minecraft.getSoundManager().play(SimpleSoundInstance.forUI(Sounds.CONFIRM.get(), 1f));
			onClose();
		} catch (IOException ignored) {
			// the file vanished or can't be read; just leave the picker open
		}
	}

	@Override
	public void onClose() {
		// closing without building clears the showcase for everyone; a confirmed build keeps its own
		if (!committed)
			Network.sendToServer(new PreviewPacket(""));
		super.onClose();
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
	public boolean mouseScrolled(double x, double y, double delta) {
		move(delta < 0 ? 1 : -1);
		return true;
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		int top = finalTop();
		int left = sheetLeft() + 10, right = sheetLeft() + PANEL_W - 10;
		if (x >= left && x <= right) {
			int row = (int) ((y - (top + LIST_TOP)) / ROW_H);
			if (y >= top + LIST_TOP && row >= 0 && row < ROWS && scroll + row < files.size()) {
				if (scroll + row == selected)
					confirm();
				else {
					selected = scroll + row;
					playFlip();
					sendPreview();
				}
				return true;
			}
		}
		return super.mouseClicked(x, y, button);
	}

	// ---- easing and helpers -------------------------------------------------------------------------

	private static float clamp01(float v) {
		return Math.max(0f, Math.min(1f, v));
	}

	private static float easeOutCubic(float t) {
		float u = 1f - clamp01(t);
		return 1f - u * u * u;
	}

	private static float easeInOutSine(float t) {
		return (float) (-(Math.cos(Math.PI * clamp01(t)) - 1) / 2);
	}

	/** Scales the alpha byte of an ARGB colour; below ~2% the text renderer would make it opaque, so callers skip it. */
	private static int alpha(int argb, float a) {
		int aa = (int) (((argb >>> 24) & 0xFF) * clamp01(a));
		return (aa << 24) | (argb & 0xFFFFFF);
	}

	private static void outline(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
		g.fill(x1, y1, x2, y1 + 1, color);
		g.fill(x1, y2 - 1, x2, y2, color);
		g.fill(x1, y1, x1 + 1, y2, color);
		g.fill(x2 - 1, y1, x2, y2, color);
	}

	private void text(GuiGraphics g, String s, int x, int y, int color, boolean shadow) {
		g.drawString(font, s, x, y, color, shadow);
	}

	private void centred(GuiGraphics g, String s, int y, int color) {
		text(g, s, width / 2 - font.width(s) / 2, y, color, true);
	}

	private static String sizeLabel(long bytes) {
		return bytes < 1024 ? bytes + " B" : String.format("%.1f KB", bytes / 1024.0);
	}

	/** Height on the client tick grid, used for hit-testing while the sheet is still rolling out. */
	private int unrollHeight() {
		return Math.round(FULL_H * easeOutCubic(age / (float) UNROLL_TICKS));
	}

	// ---- rendering ----------------------------------------------------------------------------------

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		renderBackground(g);
		float t = age + partialTick;
		float p = easeOutCubic(t / UNROLL_TICKS);
		int h = Math.max(4, Math.round(FULL_H * p));
		int left = sheetLeft(), right = left + PANEL_W;
		int top = height / 2 - h / 2, bottom = top + h;

		// soft shadow and a faint cyan halo while the sheet is open
		g.fill(left + 5, top + 6, right + 5, bottom + 6, 0x77000000);
		g.fill(left - 2, top - 2, right + 2, bottom + 2, 0x1A4FC3F7);

		// the sheet: Prussian-blue gradient with fibre speckles
		g.fillGradient(left, top, right, bottom, PRUSSIAN_TOP, PRUSSIAN_BOTTOM);
		for (float[] s : SPECKLES) {
			int sy = top + (int) (s[1] * h);
			if (sy >= bottom - 1)
				continue;
			int sx = left + (int) (s[0] * PANEL_W);
			g.fill(sx, sy, sx + 1, sy + 1, s[2] > 0.9f ? 0x14FFFFFF : 0x0AFFFFFF);
		}

		// drafting grid, swept in from the left: minor every 8px, major every 40px
		float sweep = easeInOutSine(clamp01((t - 5f) / 12f));
		int revealX = left + Math.round(PANEL_W * sweep);
		for (int x = left + 8; x < revealX && x < right; x += 8)
			g.fill(x, top, x + 1, bottom, (x - left) % 40 == 8 ? MAJOR_GRID : MINOR_GRID);
		for (int y = top + 8; y < bottom; y += 8)
			g.fill(left, y, Math.min(revealX, right), y + 1, (y - top) % 40 == 8 ? MAJOR_GRID : MINOR_GRID);

		// inked frame: a double rule with corner marks, drawn in once the grid is down
		float frameA = clamp01((t - 9f) / 8f);
		if (frameA > 0.02f) {
			outline(g, left + 4, top + 4, right - 4, bottom - 4, alpha(0x88EAF6FF, frameA));
			outline(g, left + 7, top + 7, right - 7, bottom - 7, alpha(0x44A9D2EE, frameA));
			int c = alpha(INK, frameA);
			for (int[] corner : new int[][] {{left + 4, top + 4, 1, 1}, {right - 5, top + 4, -1, 1},
				{left + 4, bottom - 5, 1, -1}, {right - 5, bottom - 5, -1, -1}}) {
				int cx = corner[0], cy = corner[1], dx = corner[2], dy = corner[3];
				g.fill(cx, cy, cx + dx * 10 + (dx > 0 ? 0 : 1), cy + 2, c);
				g.fill(cx, cy, cx + 2, cy + dy * 10 + (dy > 0 ? 0 : 1), c);
			}
		}

		// scan-line light that sweeps down the sheet once it's open
		if (t > 22f) {
			float sweepY = ((t - 22f) * 1.6f) % (h + 40) - 20;
			int y = top + (int) sweepY;
			if (y > top && y < bottom - 3) {
				g.fill(left + 8, y, right - 8, y + 1, 0x22FFFFFF);
				g.fill(left + 8, y + 1, right - 8, y + 3, 0x0EFFFFFF);
			}
		}

		// scroll rods at the top and bottom edge of the sheet
		for (int rod : new int[] {top - 3, bottom - 3}) {
			g.fill(left - 7, rod + 5, right + 7, rod + 8, 0x66000000);
			g.fillGradient(left - 8, rod, right + 8, rod + 6, ROLLER_LIGHT, ROLLER_DARK);
			g.fill(left - 8, rod, right + 8, rod + 1, 0xAAFFFFFF);
			g.fill(left - 9, rod + 1, left - 7, rod + 5, 0xFF3A434E);
			g.fill(right + 7, rod + 1, right + 9, rod + 5, 0xFF3A434E);
		}

		if (t < 16f)
			return; // still unrolling: nothing readable yet

		loadNeeds();

		// title block, with the rule under it inked left to right
		float titleA = clamp01((t - 16f) / 8f);
		if (titleA > 0.02f) {
			int ty = top + 10;
			String title = this.title.getString();
			text(g, title, sheetLeft() + PANEL_W / 2 - font.width(title) / 2, ty, alpha(INK, titleA), true);
			text(g, "A-01", left + 14, ty, alpha(INK_FAINT, titleA), false);
			int ruleW = Math.round((PANEL_W - 28) * clamp01((t - 18f) / 8f));
			g.fill(left + 14, top + LIST_TOP - 6, left + 14 + ruleW, top + LIST_TOP - 5, alpha(INK_DIM, titleA));
		}

		if (files.isEmpty()) {
			float a = clamp01((t - 22f) / 6f);
			if (a > 0.02f) {
				Component none = Component.translatable("architect.no_schematics").withStyle(ChatFormatting.GRAY);
				g.drawCenteredString(font, none, sheetLeft() + PANEL_W / 2, top + h / 2, alpha(INK_DIM, a));
			}
		} else {
			// file list: rows slide in one after another
			for (int row = 0; row < ROWS && scroll + row < files.size(); row++) {
				int index = scroll + row;
				float ra = clamp01((t - 20f - row * 2f) / 6f);
				if (ra <= 0.02f)
					continue;
				float slide = (1f - easeOutCubic(ra)) * 14f;
				int y = top + LIST_TOP + row * ROW_H;
				int rx = left + 14 + Math.round(slide);
				String name = files.get(index).getFileName().toString();
				if (name.endsWith(".nbt"))
					name = name.substring(0, name.length() - 4);
				if (index == selected) {
					float pulse = 0.5f + 0.5f * (float) Math.sin(t * 0.2);
					g.fill(left + 8, y - 1, right - 8, y + 12, alpha(0x3A9FD8FF, ra * (0.7f + 0.3f * pulse)));
					g.fill(left + 8, y - 1, left + 10, y + 12, alpha(INK, ra));
					text(g, ">", left + 12 + Math.round(slide), y + 2, alpha(INK, ra), false);
					rx += 8;
				}
				text(g, name, rx, y + 2, alpha(index == selected ? INK : INK_DIM, ra), index == selected);
			}

			// dimension line under the list, measuring the selected file
			float da = clamp01((t - 30f) / 8f);
			if (da > 0.02f) {
				int dy = top + 160;
				int x1 = left + 16, x2 = right - 16;
				int c = alpha(INK_FAINT, da);
				g.fill(x1, dy, x2, dy + 1, c);
				g.fill(x1, dy - 3, x1 + 1, dy + 4, c);
				g.fill(x2 - 1, dy - 3, x2, dy + 4, c);
				String label = sizeLabel(sizes.get(selected));
				text(g, label, sheetLeft() + PANEL_W / 2 - font.width(label) / 2, dy - 10, alpha(INK, da), true);
			}
		}

		float hintA = clamp01((t - 32f) / 8f);
		if (hintA > 0.02f) {
			Component hint = Component.translatable("architect.picker.hint").withStyle(ChatFormatting.GRAY);
			g.drawCenteredString(font, hint, sheetLeft() + PANEL_W / 2, top + 165, alpha(0xFFFFFFFF, hintA));
		}

		if (t > 24f)
			renderNeeds(g, t, top, bottom, left + PANEL_W + GAP);

		// the buttons only appear once the sheet is open, and keep their final place
		boolean buttonsOn = t >= UNROLL_TICKS + 4;
		confirmButton.visible = buttonsOn;
		cancelButton.visible = buttonsOn;
		confirmButton.active = buttonsOn && !files.isEmpty();
		super.render(g, mouseX, mouseY, partialTick);
	}

	/** The requirements panel: the mods the selected file needs, with an icon, a block count and whether each is here. */
	private void renderNeeds(GuiGraphics g, float t, int top, int bottom, int reqLeft) {
		float a = clamp01((t - 24f) / 8f);
		int reqRight = reqLeft + REQ_W;
		g.fillGradient(reqLeft, top, reqRight, bottom, PRUSSIAN_TOP, PRUSSIAN_BOTTOM);
		outline(g, reqLeft + 4, top + 4, reqRight - 4, bottom - 4, alpha(0x88EAF6FF, a));
		outline(g, reqLeft + 7, top + 7, reqRight - 7, bottom - 7, alpha(0x44A9D2EE, a));
		String title = Component.translatable("architect.picker.requires").getString();
		text(g, title, reqLeft + REQ_W / 2 - font.width(title) / 2, top + 14, alpha(INK, a), true);

		if (needsBroken) {
			g.drawCenteredString(font, Component.translatable("architect.picker.unreadable"), reqLeft + REQ_W / 2,
				top + 60, alpha(RED, a));
			return;
		}
		int y = top + 32;
		int maxRows = (FULL_H - 32 - 44) / REQ_ROW_H;
		for (int i = 0; i < needs.size() && i < maxRows; i++) {
			Need need = needs.get(i);
			int rowY = y + i * REQ_ROW_H;
			g.renderItem(need.icon(), reqLeft + 12, rowY + 2);
			int tx = reqLeft + 34;
			String name = font.plainSubstrByWidth(need.name(), REQ_W - 44);
			text(g, name, tx, rowY, alpha(INK, a), false);
			String count = Component.translatable("architect.picker.blocks", need.blocks()).getString();
			String status = Component.translatable(need.installed() ? "architect.picker.installed"
				: "architect.picker.missing").getString();
			text(g, count, tx, rowY + 10, alpha(INK_DIM, a), false);
			text(g, status, reqLeft + REQ_W - 12 - font.width(status), rowY + 10,
				alpha(need.installed() ? GREEN : RED, a), false);
		}
		if (needs.size() > maxRows)
			text(g, "+" + (needs.size() - maxRows), reqLeft + 12, y + maxRows * REQ_ROW_H, alpha(INK_DIM, a), false);

		long missing = needs.stream().filter(n -> !n.installed()).count();
		int summaryY = bottom - 36;
		if (missing == 0) {
			text(g, font.plainSubstrByWidth(Component.translatable("architect.picker.all_present").getString(), REQ_W - 24),
				reqLeft + 12, summaryY, alpha(GREEN, a), false);
		} else {
			text(g, Component.translatable("architect.picker.some_missing", missing).getString(), reqLeft + 12, summaryY,
				alpha(AMBER, a), false);
			text(g, font.plainSubstrByWidth(Component.translatable("architect.picker.fallback_note").getString(),
				REQ_W - 24), reqLeft + 12, summaryY + 10, alpha(INK_DIM, a), false);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
