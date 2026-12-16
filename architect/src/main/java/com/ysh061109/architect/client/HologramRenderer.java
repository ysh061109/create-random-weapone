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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * The hologram: every block still to land is drawn as its real outline. Each box of a block's shape (a stair's
 * steps, a slab's half) gets a translucent face and lit edges, tinted by its kind of block. A scan band climbs
 * through the structure, each block flickers a little, a projector curtain sits at the scan height, and a rotating
 * ring sits under it. It's drawn in the world, so the builder and everyone around sees the same thing.
 */
@Mod.EventBusSubscriber(modid = Architect.ID, value = Dist.CLIENT)
public final class HologramRenderer {
	private static final int FILL = 0x6FD8FF, EDGE = 0xB8F0FF, CURTAIN = 0x9FE6FF, RING = 0xC8F4FF;

	/** 이 거리(블록)보다 멀리 있는 칸은 그리지 않고, 가장자리 선은 더 가까운 칸에만 그립니다. 큰 설계도에서 프레임이 떨어지는 걸 막습니다. */
	private static final float FILL_RANGE_SQ = 96f * 96f, EDGE_RANGE_SQ = 40f * 40f;
	/** 지금 그리는 홀로그램 원점에서 카메라까지의 상대 위치(칸의 위치에 더하면 카메라와의 거리). */
	private static float relX, relY, relZ;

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
			relX = (float) (holo.ox - cam.x);
			relY = (float) (holo.oy - cam.y);
			relZ = (float) (holo.oz - cam.z);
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

		// faces of every box of every block still to land
		for (int k = holo.built; k < holo.order.length; k++) {
			int idx = holo.order[k];
			int x = holo.xyz[3 * idx], y = holo.xyz[3 * idx + 1], z = holo.xyz[3 * idx + 2];
			if (distSq(x, y, z) > FILL_RANGE_SQ)
				continue;
			float band = clamp01(1f - Math.abs(y + 0.5f - sweep) / 1.6f);
			float flicker = 0.8f + 0.2f * (float) Math.sin(t * 0.9f + x * 1.7f + y * 2.3f + z * 3.1f);
			int fill = (int) (255 * clamp01((0.12f + 0.30f * band) * flicker)) << 24 | mix(FILL, holo.tints[idx], 0.5f);
			for (AABB box : holo.boxes[idx])
				faces(b, m, x, y, z, box, fill);
		}
		Tesselator.getInstance().end();

		// edges of every box, brighter where the scan band is
		RenderSystem.lineWidth(1.0f);
		b.begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR);
		for (int k = holo.built; k < holo.order.length; k++) {
			int idx = holo.order[k];
			int x = holo.xyz[3 * idx], y = holo.xyz[3 * idx + 1], z = holo.xyz[3 * idx + 2];
			if (distSq(x, y, z) > EDGE_RANGE_SQ)
				continue;
			float band = clamp01(1f - Math.abs(y + 0.5f - sweep) / 1.6f);
			int edge = (int) (255 * clamp01(0.35f + 0.55f * band)) << 24 | mix(EDGE, holo.tints[idx], 0.35f);
			for (AABB box : holo.boxes[idx])
				edges(b, m, x, y, z, box, edge);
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

	/** The six faces of one box, offset to its cell. */
	private static void faces(BufferBuilder b, Matrix4f m, int x, int y, int z, AABB box, int argb) {
		double x1 = x + box.minX, x2 = x + box.maxX, y1 = y + box.minY, y2 = y + box.maxY, z1 = z + box.minZ, z2 = z + box.maxZ;
		quadXY(b, m, x1, y1, z1, x2, y2, z1, argb);
		quadXY(b, m, x1, y1, z2, x2, y2, z2, argb);
		quadYZ(b, m, x1, y1, z1, x1, y2, z2, argb);
		quadYZ(b, m, x2, y1, z1, x2, y2, z2, argb);
		quadXZ(b, m, x1, y1, z1, x2, y1, z2, argb);
		quadXZ(b, m, x1, y2, z1, x2, y2, z2, argb);
	}

	/** The twelve edges of one box, offset to its cell. */
	private static void edges(BufferBuilder b, Matrix4f m, int x, int y, int z, AABB box, int argb) {
		float x1 = (float) (x + box.minX), x2 = (float) (x + box.maxX);
		float y1 = (float) (y + box.minY), y2 = (float) (y + box.maxY);
		float z1 = (float) (z + box.minZ), z2 = (float) (z + box.maxZ);
		line(b, m, x1, y1, z1, x2, y1, z1, argb);
		line(b, m, x1, y2, z1, x2, y2, z1, argb);
		line(b, m, x1, y1, z2, x2, y1, z2, argb);
		line(b, m, x1, y2, z2, x2, y2, z2, argb);
		line(b, m, x1, y1, z1, x1, y2, z1, argb);
		line(b, m, x2, y1, z1, x2, y2, z1, argb);
		line(b, m, x1, y1, z2, x1, y2, z2, argb);
		line(b, m, x2, y1, z2, x2, y2, z2, argb);
		line(b, m, x1, y1, z1, x1, y1, z2, argb);
		line(b, m, x2, y1, z1, x2, y1, z2, argb);
		line(b, m, x1, y2, z1, x1, y2, z2, argb);
		line(b, m, x2, y2, z1, x2, y2, z2, argb);
	}

	private static void quadXY(BufferBuilder b, Matrix4f m, double x1, double y1, double z1, double x2, double y2, double z2, int argb) {
		quadAt(b, m, (float) x1, (float) y1, (float) z1, (float) x2, (float) y2, (float) z2, argb);
	}

	private static void quadYZ(BufferBuilder b, Matrix4f m, double x1, double y1, double z1, double x2, double y2, double z2, int argb) {
		quadAt(b, m, (float) x1, (float) y1, (float) z1, (float) x1, (float) y2, (float) z2, argb);
	}

	private static void quadXZ(BufferBuilder b, Matrix4f m, double x1, double y1, double z1, double x2, double y2, double z2, int argb) {
		quadAt(b, m, (float) x1, (float) y1, (float) z1, (float) x2, (float) y1, (float) z2, argb);
	}

	/** A flat quad from the corner (x1,y1,z1) to the opposite corner (x2,y2,z2), whichever plane it lies in. */
	private static void quadAt(BufferBuilder b, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
		if (x1 == x2) {
			vertex(b, m, x1, y1, z1, argb);
			vertex(b, m, x1, y2, z1, argb);
			vertex(b, m, x2, y2, z2, argb);
			vertex(b, m, x2, y1, z2, argb);
		} else if (y1 == y2) {
			vertex(b, m, x1, y1, z1, argb);
			vertex(b, m, x1, y1, z2, argb);
			vertex(b, m, x2, y2, z2, argb);
			vertex(b, m, x2, y2, z1, argb);
		} else {
			vertex(b, m, x1, y1, z1, argb);
			vertex(b, m, x1, y2, z1, argb);
			vertex(b, m, x2, y2, z2, argb);
			vertex(b, m, x2, y1, z2, argb);
		}
	}

	private static void line(BufferBuilder b, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
		vertex(b, m, x1, y1, z1, argb);
		vertex(b, m, x2, y2, z2, argb);
	}

	private static void quad(BufferBuilder b, Matrix4f m, float x1, float y, float z1, float x2, float y2, float z2, int argb) {
		vertex(b, m, x1, y, z1, argb);
		vertex(b, m, x1, y2, z2, argb);
		vertex(b, m, x2, y2, z2, argb);
		vertex(b, m, x2, y, z1, argb);
	}

	private static float distSq(int x, int y, int z) {
		float dx = relX + x + 0.5f, dy = relY + y + 0.5f, dz = relZ + z + 0.5f;
		return dx * dx + dy * dy + dz * dz;
	}

	/** 꼭짓점 하나마다 새 객체를 만들지 않고 행렬을 직접 곱합니다(한 프레임에 수만 번 불립니다). */
	private static void vertex(BufferBuilder b, Matrix4f m, float x, float y, float z, int argb) {
		float tx = m.m00() * x + m.m10() * y + m.m20() * z + m.m30();
		float ty = m.m01() * x + m.m11() * y + m.m21() * z + m.m31();
		float tz = m.m02() * x + m.m12() * y + m.m22() * z + m.m32();
		b.vertex(tx, ty, tz).color((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF)
			.endVertex();
	}

	/** Blends two RGB colours; {@code t} = 0 gives {@code a}, 1 gives {@code b}. */
	private static int mix(int a, int b, float t) {
		int r = (int) ((a >> 16 & 0xFF) + ((b >> 16 & 0xFF) - (a >> 16 & 0xFF)) * t);
		int g = (int) ((a >> 8 & 0xFF) + ((b >> 8 & 0xFF) - (a >> 8 & 0xFF)) * t);
		int bl = (int) ((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
		return r << 16 | g << 8 | bl;
	}

	private static float clamp01(float v) {
		return Math.max(0f, Math.min(1f, v));
	}
}
