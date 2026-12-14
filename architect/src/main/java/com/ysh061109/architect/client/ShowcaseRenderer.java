package com.ysh061109.architect.client;

import org.joml.Matrix4f;
import org.joml.Vector4f;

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
 * Draws each shown blueprint as a billboard above its player's head. The sheet is built in pixel space (x right,
 * y down, origin at its top centre) and scaled down to world size, so it always faces the camera.
 */
@Mod.EventBusSubscriber(modid = Architect.ID, value = Dist.CLIENT)
public final class ShowcaseRenderer {
	private static final int W = 200, H = 150;
	private static final float PIXEL = 0.0125f; // one sheet pixel in blocks
	private static final String[] CHOICE_KEYS = {"forward", "orbit", "launch"};

	private static final int PRUSSIAN_TOP = 0xE61E5E8E, PRUSSIAN_BOTTOM = 0xE60A2A4E;
	private static final int INK = 0xFFEAF6FF, INK_DIM = 0xFFA9D2EE, INK_FAINT = 0xFF6FA8D0;
	private static final int MINOR = 0x26A8DCFF, MAJOR = 0x5AA8DCFF;
	private static final int FRAME = 0x99EAF6FF, FRAME_IN = 0x44A9D2EE;
	private static final int ROD = 0xFFD2DCE6, HALO = 0x33000000;
	private static final int BOX = 0x881E5E8E, BOX_ON = 0xCC4FC3F7;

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
			// the sheet hangs from its top edge, so lift the origin by its full height to keep its bottom just above the head
			Vec3 base = living.getPosition(partial).add(0, living.getBbHeight() + 0.7 + H * PIXEL, 0);
			poseStack.pushPose();
			poseStack.translate(base.x - cam.x, base.y - cam.y, base.z - cam.z);
			poseStack.mulPose(camera.rotation());
			poseStack.scale(-PIXEL, -PIXEL, PIXEL);
			Matrix4f m = poseStack.last().pose();
			drawSheet(m, show, now, open, fade);
			drawText(mc, m, show, now, open, fade);
			poseStack.popPose();
		}
	}

	private static void drawSheet(Matrix4f m, ShowcaseClient.Show show, float now, float open, float fade) {
		float h = H * open;
		int l = -W / 2, r = W / 2;
		BufferBuilder b = Tesselator.getInstance().getBuilder();
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableCull();
		b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

		rect(b, m, l - 5, -3, r + 5, h + 5, a(HALO, fade));            // soft shadow behind the sheet
		rect(b, m, l - 8, -6, r + 8, -2, a(ROD, fade));                // scroll rods
		rect(b, m, l - 8, h + 2, r + 8, h + 6, a(ROD, fade));
		gradient(b, m, l, 0, r, h, a(PRUSSIAN_TOP, fade), a(PRUSSIAN_BOTTOM, fade));
		for (int x = l + 10; x < r; x += 10)                           // drafting grid
			rect(b, m, x, 0, x + 1, h, a((x - l) % 50 == 0 ? MAJOR : MINOR, fade));
		for (int y = 10; y < h; y += 10)
			rect(b, m, l, y, r, y + 1, a(y % 50 == 0 ? MAJOR : MINOR, fade));
		outline(b, m, l + 4, 4, r - 4, h - 4, a(FRAME, fade));          // inked frame
		outline(b, m, l + 7, 7, r - 7, h - 7, a(FRAME_IN, fade));

		if (show.phase == ShowcasePacket.BUILDING) {
			int barL = l + 14, barR = r - 14;                           // an indeterminate build bar
			rect(b, m, barL, 92, barR, 98, a(INK_FAINT, fade * 0.35f));
			float sweep = (now * 2.4f) % (barR - barL + 30) - 30;
			rect(b, m, barL + Math.max(0, sweep), 92, barL + Math.min(barR - barL, sweep + 30), 98, a(BOX_ON, fade));
		}
		if (show.phase == ShowcasePacket.CHOOSING || show.phase == ShowcasePacket.CHOSEN) {
			for (int i = 0; i < 3; i++) {
				int cx = (i - 1) * 60;
				boolean on = show.phase == ShowcasePacket.CHOSEN && show.choice == i;
				int fill = show.phase == ShowcasePacket.CHOSEN && !on ? 0x44 : 0;
				rect(b, m, cx - 28, 60, cx + 28, 84, a(on ? BOX_ON : (fill == 0 ? BOX : 0x441E5E8E), fade));
				outline(b, m, cx - 28, 60, cx + 28, 84, a(on ? 0xFFFFFFFF : 0x88EAF6FF, fade));
			}
		}
		Tesselator.getInstance().end();
		RenderSystem.enableCull();
		RenderSystem.disableBlend();
	}

	private static void drawText(Minecraft mc, Matrix4f m, ShowcaseClient.Show show, float now, float open, float fade) {
		if (open < 0.8f || fade < 0.02f)
			return;
		Font font = mc.font;
		MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
		int ink = a(INK, fade), dim = a(INK_DIM, fade);
		text(font, buffers, m, Component.translatable("architect.showcase.title").getString(), 8, ink);
		String name = fit(font, show.name);
		int nameColor = now - show.flashAt < 6f ? a(0xFFFFFFFF, fade) : ink;
		switch (show.phase) {
			case ShowcasePacket.PREVIEW -> {
				text(font, buffers, m, Component.translatable("architect.showcase.preview").getString(), 24, dim);
				text(font, buffers, m, name, 52, nameColor);
			}
			case ShowcasePacket.BUILDING -> {
				text(font, buffers, m, name, 36, nameColor);
				text(font, buffers, m, Component.translatable("architect.showcase.building").getString(), 70, dim);
			}
			case ShowcasePacket.CHOOSING -> {
				text(font, buffers, m, Component.translatable("architect.showcase.choosing").getString(), 24, dim);
				choiceLabels(font, buffers, m, -1, fade);
			}
			case ShowcasePacket.CHOSEN -> {
				text(font, buffers, m, Component.translatable("architect.showcase.chosen").getString(), 24, dim);
				text(font, buffers, m, name, 40, nameColor);
				choiceLabels(font, buffers, m, show.choice, fade);
			}
			default -> { }
		}
		buffers.endBatch();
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
		float x = cx - font.width(s) / 2f;
		font.drawInBatch(s, x, y, color, false, m, buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
	}

	/** Trims a name to the sheet's width. */
	private static String fit(Font font, String name) {
		if (font.width(name) <= W - 24)
			return name;
		return font.plainSubstrByWidth(name, W - 24 - font.width("...")) + "...";
	}

	// ---- quads ---------------------------------------------------------------------------------------

	private static void vertex(BufferBuilder b, Matrix4f m, float x, float y, int argb) {
		Vector4f v = m.transform(new Vector4f(x, y, 0f, 1f));
		b.vertex(v.x(), v.y(), v.z()).color((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF)
			.endVertex();
	}

	private static void rect(BufferBuilder b, Matrix4f m, float x1, float y1, float x2, float y2, int argb) {
		vertex(b, m, x1, y1, argb);
		vertex(b, m, x1, y2, argb);
		vertex(b, m, x2, y2, argb);
		vertex(b, m, x2, y1, argb);
	}

	private static void gradient(BufferBuilder b, Matrix4f m, float x1, float y1, float x2, float y2, int top, int bottom) {
		vertex(b, m, x1, y1, top);
		vertex(b, m, x1, y2, bottom);
		vertex(b, m, x2, y2, bottom);
		vertex(b, m, x2, y1, top);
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

	private static float clamp01(float v) {
		return Math.max(0f, Math.min(1f, v));
	}

	private static float easeOutCubic(float t) {
		float u = 1f - clamp01(t);
		return 1f - u * u * u;
	}
}
