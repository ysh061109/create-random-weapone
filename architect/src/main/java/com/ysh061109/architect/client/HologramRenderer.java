package com.ysh061109.architect.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ysh061109.architect.Architect;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * The hologram: every block still to land is drawn as a translucent cyan volume. Only the faces that touch air are
 * drawn, a bright scan band climbs through the structure, each block flickers a little, the edges are lit, and a
 * projector curtain and rotating ring sit under it. It's drawn in the world, so the builder and everyone around
 * sees the same thing.
 */
@Mod.EventBusSubscriber(modid = Architect.ID, value = Dist.CLIENT)
public final class HologramRenderer {
	private static final int FILL = 0x6FD8FF, EDGE = 0xB8F0FF, CURTAIN = 0x9FE6FF, RING = 0xC8F4FF;

	/** Each face: its neighbour offset, then its four corners (as offsets from the block's min corner). */
	private static final int[][] FACE_NORMALS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
	private static final int[][][] FACE_CORNERS = {
		{{1, 0, 0}, {1, 1, 0}, {1, 1, 1}, {1, 0, 1}},
		{{0, 0, 0}, {0, 0, 1}, {0, 1, 1}, {0, 1, 0}},
		{{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}},
		{{0, 0, 0}, {1, 0, 0}, {1, 0, 1}, {0, 0, 1}},
		{{0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}},
		{{0, 0, 0}, {0, 1, 0}, {1, 1, 0}, {1, 0, 0}},
	};

	private HologramRenderer() {}

	@SubscribeEvent
	public static void onRenderLevel(RenderLevelStageEvent event) {
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES)
			return;
		if (Minecraft.getInstance().level == null || HologramClient.holos().isEmpty())
			return;
		Vec3 cam = event.getCamera().getPosition();
		float t = HologramClient.age() + event.getPartialTick();
		PoseStack poseStack = event.getPoseStack();
		for (HologramClient.Holo holo : HologramClient.holos().values()) {
			poseStack.pushPose();
			poseStack.translate(holo.ox - cam.x, holo.oy - cam.y, holo.oz - cam.z);
			draw(poseStack.last().pose(), holo, t);
			poseStack.popPose();
		}
	}

	private static void draw(Matrix4f m, HologramClient.Holo holo, float t) {
		// the scan band climbs through the structure and wraps around
		float sweep = (t * 0.07f) % (holo.height + 3f) - 1.5f;
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableCull();
		RenderSystem.depthMask(false);
		BufferBuilder b = Tesselator.getInstance().getBuilder();

		// projector curtain: a faint plane across the footprint at the scan height
		b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		float cy = Math.max(0f, Math.min(holo.height, sweep));
		int curtain = (int) (255 * 0.10f) << 24 | CURTAIN;
		quad(b, m, holo.minX, cy, holo.minZ, holo.maxX, cy, holo.maxZ, curtain);
		for (int k = holo.built; k < holo.order.length; k++) {
			int idx = holo.order[k];
			int x = holo.xyz[3 * idx], y = holo.xyz[3 * idx + 1], z = holo.xyz[3 * idx + 2];
			float band = clamp01(1f - Math.abs(y + 0.5f - sweep) / 1.6f);
			float flicker = 0.8f + 0.2f * (float) Math.sin(t * 0.9f + x * 1.7f + y * 2.3f + z * 3.1f);
			int fill = (int) (255 * clamp01((0.16f + 0.42f * band) * flicker)) << 24 | FILL;
			for (int f = 0; f < 6; f++) {
				int[] n = FACE_NORMALS[f];
				if (holo.occupied.contains(HologramClient.Holo.key(x + n[0], y + n[1], z + n[2])))
					continue;
				int[][] c = FACE_CORNERS[f];
				for (int[] corner : c)
					vertex(b, m, x + corner[0], y + corner[1], z + corner[2], fill);
			}
		}
		Tesselator.getInstance().end();

		// edges of every visible block, lit a little brighter than the faces
		RenderSystem.lineWidth(1.0f);
		b.begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR);
		for (int k = holo.built; k < holo.order.length; k++) {
			int idx = holo.order[k];
			int x = holo.xyz[3 * idx], y = holo.xyz[3 * idx + 1], z = holo.xyz[3 * idx + 2];
			float band = clamp01(1f - Math.abs(y + 0.5f - sweep) / 1.6f);
			int edge = (int) (255 * clamp01(0.30f + 0.55f * band)) << 24 | EDGE;
			for (int i = 0; i < 8; i++)
				for (int bit : new int[] {1, 2, 4}) {
					if ((i & bit) != 0)
						continue;
					int j = i | bit;
					vertex(b, m, x + (i & 1), y + (i >> 1 & 1), z + (i >> 2 & 1), edge);
					vertex(b, m, x + (j & 1), y + (j >> 1 & 1), z + (j >> 2 & 1), edge);
				}
		}
		Tesselator.getInstance().end();

		// projector base: a ring just under the structure, with a bright arc that turns slowly
		b.begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR);
		double cx = (holo.minX + holo.maxX) / 2.0, cz = (holo.minZ + holo.maxZ) / 2.0;
		double radius = Math.max(holo.maxX - holo.minX, holo.maxZ - holo.minZ) * 0.7 + 0.6;
		int segments = 32;
		for (int i = 0; i < segments; i++) {
			double a0 = Math.PI * 2 * i / segments, a1 = Math.PI * 2 * (i + 1) / segments;
			double arc = (Math.sin(a0 - t * 0.12) + 1) / 2;
			int col = (int) (255 * (0.25 + 0.6 * arc)) << 24 | RING;
			vertex(b, m, (float) (cx + radius * Math.cos(a0)), -0.02f, (float) (cz + radius * Math.sin(a0)), col);
			vertex(b, m, (float) (cx + radius * Math.cos(a1)), -0.02f, (float) (cz + radius * Math.sin(a1)), col);
		}
		Tesselator.getInstance().end();

		RenderSystem.depthMask(true);
		RenderSystem.enableCull();
		RenderSystem.disableBlend();
	}

	private static void quad(BufferBuilder b, Matrix4f m, float x1, float y, float z1, float x2, float y2, float z2, int argb) {
		vertex(b, m, x1, y, z1, argb);
		vertex(b, m, x1, y2, z2, argb);
		vertex(b, m, x2, y2, z2, argb);
		vertex(b, m, x2, y, z1, argb);
	}

	private static void vertex(BufferBuilder b, Matrix4f m, float x, float y, float z, int argb) {
		Vector4f v = m.transform(new Vector4f(x, y, z, 1f));
		b.vertex(v.x(), v.y(), v.z()).color((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF)
			.endVertex();
	}

	private static float clamp01(float v) {
		return Math.max(0f, Math.min(1f, v));
	}
}
