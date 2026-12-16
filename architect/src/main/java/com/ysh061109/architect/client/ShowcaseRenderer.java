package com.ysh061109.architect.client;

import org.joml.Matrix4f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ysh061109.architect.Architect;
import com.ysh061109.architect.net.ShowcasePacket;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Draws each shown blueprint as a 3D sheet above its player's head. The sheet hangs from a scroll roll: while it is
 * closed the roll is fat and the sheet is zero-length; as it opens the roll thins out and the sheet drops down,
 * like paper unrolling from a rod. The whole thing is built in pixel space (x right, y down, origin at the top of
 * the roll) and scaled to world size, so the roll always faces the camera.
 */
@Mod.EventBusSubscriber(modid = Architect.ID, value = Dist.CLIENT)
public final class ShowcaseRenderer {
	private static final int W = 200, H = 150;
	private static final float PIXEL = 0.0125f; // one sheet pixel in blocks
	private static final float ROLL_MAX = 11f, ROLL_MIN = 5f; // roll radius when closed / fully open
	private static final int SEGMENTS = 20;
	private static final String[] CHOICE_KEYS = {"slam", "orbit", "launch"};

	private static final int PRUSSIAN_TOP = 0xE61E5E8E, PRUSSIAN_BOTTOM = 0xE60A2A4E;
	private static final int INK = 0xFFEAF6FF, INK_DIM = 0xFFA9D2EE, INK_FAINT = 0xFF6FA8D0;
	private static final int MINOR = 0x26A8DCFF, MAJOR = 0x5AA8DCFF;
	private static final int FRAME = 0x99EAF6FF, FRAME_IN = 0x44A9D2EE;
	private static final int ROD = 0xFFD2DCE6, HALO = 0x33000000;
	private static final int BOX = 0x881E5E8E, BOX_ON = 0xCC4FC3F7;
	private static final int ROLL_DARK = 0xFF0E3050, ROLL_LIGHT = 0xFFD8EEFF;

	/**
	 * The sway of the blueprint being drawn, in sheet pixels, and the sheet's length. A point at height y on the
	 * hanging sheet moves sideways by {@link #bendAt}: the top stays on the roll and the hem swings the most.
	 */
	private static float bendPx, sheetH;
	/** Whether vertices drawn right now belong to the hanging sheet (and so take the sway) or to the roll. */
	private static boolean bendOn;

	private ShowcaseRenderer() {}

	@SubscribeEvent
	public static void onRenderLevel(RenderLevelStageEvent event) {
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES)
			return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ShowcaseClient.shows().isEmpty())
			return;
		Camera camera = event.getCamera();
		Vec3 cam = camera.getPosition();
		float partial = event.getPartialTick();
		float now = ShowcaseClient.age() + partial;
		PoseStack poseStack = event.getPoseStack();
		for (var entry : ShowcaseClient.shows().entrySet()) {
			if (!(mc.level.getEntity(entry.getKey()) instanceof LivingEntity living))
				continue;
			ShowcaseClient.Show show = entry.getValue();
			float fade = show.closedAt >= 0 ? clamp01(1f - (now - show.closedAt) / ShowcaseClient.CLOSE_TICKS) : 1f;
			if (fade <= 0.02f)
				continue;
			float open = Math.min(fade, easeOutCubic((now - show.openedAt) / ShowcaseClient.UNROLL_TICKS));
			if (open <= 0.01f)
				continue;
			// the sheet hangs from its roll, so lift the origin by the sheet's full height to keep it above the head
			Vec3 base = living.getPosition(partial).add(0, living.getBbHeight() + 0.7 + H * PIXEL, 0);
			poseStack.pushPose();
			poseStack.translate(base.x - cam.x, base.y - cam.y, base.z - cam.z);
			poseStack.mulPose(camera.rotation());
			poseStack.scale(-PIXEL, -PIXEL, PIXEL);
			Matrix4f m = poseStack.last().pose();
			float roll = ROLL_MIN + (ROLL_MAX - ROLL_MIN) * (1f - open);
			drawSheet(m, show, now, open, fade, roll, (float) (show.sway / PIXEL));
			drawText(mc, m, show, now, open, fade, roll);
			poseStack.popPose();
		}
	}

	private static void drawSheet(Matrix4f m, ShowcaseClient.Show show, float now, float open, float fade, float roll,
			float swayPx) {
		float h = H * open; // the sheet's own length: zero when rolled up, H when fully open
		bendPx = swayPx;
		sheetH = h;
		bendOn = false;
		int l = -W / 2, r = W / 2;
		BufferBuilder b = Tesselator.getInstance().getBuilder();
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableCull();
		b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

		// the scroll roll: a cylinder along x, centred at (y = roll, z = 0), shaded by how much it faces the light
		for (int i = 0; i < SEGMENTS; i++) {
			double a0 = Math.PI * 2 * i / SEGMENTS, a1 = Math.PI * 2 * (i + 1) / SEGMENTS;
			float mid = (float) ((a0 + a1) / 2);
			int shade = mix(ROLL_DARK, ROLL_LIGHT, 0.5f + 0.5f * (float) Math.max(-1, Math.cos(mid)));
			int c = a(shade, fade);
			float y0 = (float) (roll + roll * Math.sin(a0)), z0 = (float) (roll * Math.cos(a0));
			float y1 = (float) (roll + roll * Math.sin(a1)), z1 = (float) (roll * Math.cos(a1));
			float shift = bendAt(0); // the roll rocks with the sheet's top
			float x1 = l - 8 + shift, x2 = r + 8 + shift;
			vertex(b, m, x1, y0, z0, c);
			vertex(b, m, x1, y1, z1, c);
			vertex(b, m, x2, y1, z1, c);
			vertex(b, m, x2, y0, z0, c);
		}

		if (h > 0.5f) {
			bendOn = true;
			// the hanging sheet starts at the roll's front tangent (y = roll, z = roll), so it hangs off the roll
			Matrix4f mf = new Matrix4f(m).translate(0, roll, roll + 0.3f);
			gradient(b, mf, l, 0, r, h, a(PRUSSIAN_TOP, fade), a(PRUSSIAN_BOTTOM, fade));
			for (int x = l + 10; x < r; x += 10)                           // drafting grid
				rect(b, mf, x, 0, x + 1, h, a((x - l) % 50 == 0 ? MAJOR : MINOR, fade));
			for (int y = 10; y < h; y += 10)
				rect(b, mf, l, y, r, y + 1, a(y % 50 == 0 ? MAJOR : MINOR, fade));
			outline(b, mf, l + 4, 4, r - 4, h - 4, a(FRAME, fade));        // inked frame
			outline(b, mf, l + 7, 7, r - 7, h - 7, a(FRAME_IN, fade));

			if (show.phase == ShowcasePacket.BUILDING) {
				int barL = l + 14, barR = r - 14;                           // an indeterminate build bar
				rect(b, mf, barL, 92, barR, 98, a(INK_FAINT, fade * 0.35f));
				float sweep = (now * 2.4f) % (barR - barL + 30) - 30;
				rect(b, mf, barL + Math.max(0, sweep), 92, barL + Math.min(barR - barL, sweep + 30), 98, a(BOX_ON, fade));
			}
			if (show.phase == ShowcasePacket.CHOOSING || show.phase == ShowcasePacket.CHOSEN) {
				for (int i = 0; i < 3; i++) {
					int cx = (i - 1) * 60;
					boolean on = show.phase == ShowcasePacket.CHOSEN && show.choice == i;
					boolean dim = show.phase == ShowcasePacket.CHOSEN && !on;
					rect(b, mf, cx - 28, 60, cx + 28, 84, a(on ? BOX_ON : (dim ? 0x441E5E8E : BOX), fade));
					outline(b, mf, cx - 28, 60, cx + 28, 84, a(on ? 0xFFFFFFFF : 0x88EAF6FF, fade));
				}
			}
		}

		// the bottom rod the sheet hangs from; it swings with the hem
		if (h > 0.5f) {
			bendOn = true;
			rect(b, new Matrix4f(m).translate(0, roll, roll + 0.3f), l - 8, h + 2, r + 8, h + 6, a(ROD, fade));
		}
		bendOn = false;
		Tesselator.getInstance().end();
		RenderSystem.enableCull();
		RenderSystem.disableBlend();
	}

	private static void drawText(Minecraft mc, Matrix4f m, ShowcaseClient.Show show, float now, float open, float fade,
			float roll) {
		if (open < 0.8f || fade < 0.02f)
			return;
		Font font = mc.font;
		// the text sits on the sheet, a touch in front of it, and is drawn over the scene so it always reads
		Matrix4f mt = new Matrix4f(m).translate(0, roll, roll + 1f);
		MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
		int ink = a(INK, fade), dim = a(INK_DIM, fade);
		RenderSystem.disableDepthTest();
		text(font, buffers, mt, Component.translatable("architect.showcase.title").getString(), 8, ink);
		String name = fit(font, show.name);
		int nameColor = now - show.flashAt < 6f ? a(0xFFFFFFFF, fade) : ink;
		switch (show.phase) {
			case ShowcasePacket.PREVIEW -> {
				text(font, buffers, mt, Component.translatable("architect.showcase.preview").getString(), 24, dim);
				text(font, buffers, mt, name, 52, nameColor);
			}
			case ShowcasePacket.BUILDING -> {
				text(font, buffers, mt, name, 36, nameColor);
				text(font, buffers, mt, Component.translatable("architect.showcase.building").getString(), 70, dim);
			}
			case ShowcasePacket.CHOOSING -> {
				text(font, buffers, mt, Component.translatable("architect.showcase.choosing").getString(), 24, dim);
				choiceLabels(font, buffers, mt, -1, fade);
			}
			case ShowcasePacket.CHOSEN -> {
				text(font, buffers, mt, Component.translatable("architect.showcase.chosen").getString(), 24, dim);
				text(font, buffers, mt, name, 40, nameColor);
				choiceLabels(font, buffers, mt, show.choice, fade);
			}
			default -> { }
		}
		buffers.endBatch();
		RenderSystem.enableDepthTest();
	}

	private static void choiceLabels(Font font, MultiBufferSource buffers, Matrix4f m, int chosen, float fade) {
		for (int i = 0; i < 3; i++) {
			String label = Component.translatable("architect.choice." + CHOICE_KEYS[i]).getString();
			int color = chosen < 0 || chosen == i ? a(INK, fade) : a(INK_FAINT, fade);
			text(font, buffers, m, label, 69, color, (i - 1) * 60);
		}
	}

	private static void text(Font font, MultiBufferSource buffers, Matrix4f m, String s, float y, int color) {
		text(font, buffers, m, s, y, color, 0);
	}

	private static void text(Font font, MultiBufferSource buffers, Matrix4f m, String s, float y, int color, float cx) {
		float x = cx - font.width(s) / 2f + bendAt(y);
		// SEE_THROUGH skips the depth test: the sheet's own quads sit in front of the text in the depth buffer,
		// so with the normal mode the text never got past them and no one could read it
		font.drawInBatch(s, x, y, color, false, m, buffers, Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
	}

	/** Trims a name to the sheet's width. */
	private static String fit(Font font, String name) {
		if (font.width(name) <= W - 24)
			return name;
		return font.plainSubstrByWidth(name, W - 24 - font.width("...")) + "...";
	}

	/**
	 * How far sideways the hanging sheet is at height {@code y} (sheet pixels, top of the roll at 0): a point at the top
	 * moves 30% of the sway, the hem all of it, and the curve between them is a parabola, as a hanging cloth bends.
	 */
	private static float bendAt(float y) {
		float k = sheetH > 0 ? Math.min(1.2f, y / sheetH) : 0f;
		return bendPx * (0.3f + 0.7f * k * k);
	}

	// ---- quads ---------------------------------------------------------------------------------------

	private static void vertex(BufferBuilder b, Matrix4f m, float x, float y, float z, int argb) {
		if (bendOn)
			x += bendAt(y);
		float tx = m.m00() * x + m.m10() * y + m.m20() * z + m.m30();
		float ty = m.m01() * x + m.m11() * y + m.m21() * z + m.m31();
		float tz = m.m02() * x + m.m12() * y + m.m22() * z + m.m32();
		b.vertex(tx, ty, tz).color((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF)
			.endVertex();
	}

	private static void rect(BufferBuilder b, Matrix4f m, float x1, float y1, float x2, float y2, int argb) {
		vertex(b, m, x1, y1, 0, argb);
		vertex(b, m, x1, y2, 0, argb);
		vertex(b, m, x2, y2, 0, argb);
		vertex(b, m, x2, y1, 0, argb);
	}

	private static void gradient(BufferBuilder b, Matrix4f m, float x1, float y1, float x2, float y2, int top, int bottom) {
		vertex(b, m, x1, y1, 0, top);
		vertex(b, m, x1, y2, 0, bottom);
		vertex(b, m, x2, y2, 0, bottom);
		vertex(b, m, x2, y1, 0, top);
	}

	private static void outline(BufferBuilder b, Matrix4f m, float x1, float y1, float x2, float y2, int argb) {
		rect(b, m, x1, y1, x2, y1 + 1, argb);
		rect(b, m, x1, y2 - 1, x2, y2, argb);
		rect(b, m, x1, y1, x1 + 1, y2, argb);
		rect(b, m, x2 - 1, y1, x2, y2, argb);
	}

	// ---- colour and easing -----------------------------------------------------------------------------

	/** Scales a colour's alpha by {@code fade} (0..1). Text needs a non-zero alpha, so callers skip near-zero fades. */
	private static int a(int argb, float fade) {
		int alpha = (int) (((argb >>> 24) & 0xFF) * clamp01(fade));
		return (alpha << 24) | (argb & 0xFFFFFF);
	}

	/** Blends two opaque colours; {@code t} = 0 gives {@code from}, 1 gives {@code to}. */
	private static int mix(int from, int to, float t) {
		float k = clamp01(t);
		int r = (int) ((from >> 16 & 0xFF) + ((to >> 16 & 0xFF) - (from >> 16 & 0xFF)) * k);
		int g = (int) ((from >> 8 & 0xFF) + ((to >> 8 & 0xFF) - (from >> 8 & 0xFF)) * k);
		int bl = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * k);
		return 0xFF000000 | r << 16 | g << 8 | bl;
	}

	private static float clamp01(float v) {
		return Math.max(0f, Math.min(1f, v));
	}

	private static float easeOutCubic(float t) {
		float u = 1f - clamp01(t);
		return 1f - u * u * u;
	}
}
