package com.ysh061109.cola.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ysh061109.cola.ColaMod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 병 입에서 나가는 콜라 줄기를 이어진 리본으로 그린다. 매 틱 서버가 보내는 분사마다 짧은 리본 하나가 생기고,
 * 그 리본들이 겹쳐 이어지면 검은 갈색 기둥이 된다. 가장자리에는 연한 크림색 거품 띠가 살짝 감싼다.
 */
@Mod.EventBusSubscriber(modid = ColaMod.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Ribbon {
	/** 리본 하나가 살아 있는 틱 수. 서버가 매 틱 새로 쏘므로 짧아도 줄기는 끊기지 않는다. */
	private static final int LIFE = 12;
	private static final int SEGMENTS = 14;
	private static final ResourceLocation WHITE = new ResourceLocation("minecraft", "textures/misc/white.png");
	private static final List<Ribbon> LIVE = new ArrayList<>();

	private final Vec3 origin;
	private final Vec3 dir;
	private final double speed;
	private final float power;
	private final long born;
	/** 벽까지 닿는 거리. 이보다 길게 그리지 않는다. */
	private final double reach;

	private Ribbon(Vec3 origin, Vec3 dir, double speed, float power, long born, double reach) {
		this.origin = origin;
		this.dir = dir;
		this.speed = speed;
		this.power = power;
		this.born = born;
		this.reach = reach;
	}

	/** 서버가 보낸 분사 한 틱분을 리본으로 등록한다. 클라이언트 메인 스레드에서만 부른다. */
	public static void spawn(Vec3 origin, Vec3 dir, double speed, float power, long born, double reach) {
		LIVE.add(new Ribbon(origin, safeNormal(dir), speed, power, born, reach));
	}

	@SubscribeEvent
	public static void onRenderLevel(RenderLevelStageEvent event) {
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES)
			return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			LIVE.clear();
			return;
		}
		if (LIVE.isEmpty())
			return;

		long now = mc.level.getGameTime();
		float partial = event.getPartialTick();
		Vec3 cam = event.getCamera().getPosition();
		PoseStack ps = event.getPoseStack();
		MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
		RenderType type = RenderType.entityTranslucent(WHITE);
		VertexConsumer vc = buffers.getBuffer(type);

		ps.pushPose();
		ps.translate(-cam.x, -cam.y, -cam.z);
		Matrix4f m = ps.last().pose();
		Matrix3f nm = ps.last().normal();

		for (Iterator<Ribbon> it = LIVE.iterator(); it.hasNext();) {
			Ribbon r = it.next();
			double age = now - r.born + partial;
			if (age >= LIFE) {
				it.remove();
				continue;
			}
			double len = Math.min(r.speed * age, r.reach);
			double fade = 1.0 - age / LIFE;
			double width = 0.09 + r.power * 0.06;
			// 바깥의 연한 거품 띠 → 검은 갈색 줄기 → 가운데 빛 반사 띠 순서로 겹친다
			r.draw(vc, m, nm, cam, len, width * 2.4, age, 0.93f, 0.85f, 0.72f, (float) (0.22 * fade));
			r.draw(vc, m, nm, cam, len, width, age, 0.07f, 0.035f, 0.02f, (float) (0.92 * fade));
			r.draw(vc, m, nm, cam, len, width * 0.22, age, 1.0f, 0.97f, 0.92f, (float) (0.55 * fade));
		}

		buffers.endBatch(type);
		ps.popPose();
	}

	/** 중심선을 따라 카메라를 향한 띠를 그린다. 끝으로 갈수록 가늘어진다. */
	private void draw(VertexConsumer vc, Matrix4f m, Matrix3f nm, Vec3 cam, double len, double width, double age,
			float red, float green, float blue, float alpha) {
		if (alpha <= 0.001f || len <= 0.01)
			return;
		Vec3[] p = new Vec3[SEGMENTS + 1];
		Vec3[] side = new Vec3[SEGMENTS + 1];
		for (int i = 0; i <= SEGMENTS; i++) {
			double t = i / (double) SEGMENTS;
			// 줄기가 살짝 출렁이고, 끝으로 갈수록 흔들림이 커진다
			double wob = Math.sin(t * 7.0 + age * 0.6) * 0.04 * t;
			p[i] = origin.add(dir.scale(len * t)).add(0, wob, 0);
		}
		for (int i = 0; i <= SEGMENTS; i++) {
			double t = i / (double) SEGMENTS;
			Vec3 view = p[i].subtract(cam);
			Vec3 right = safeNormal(dir.cross(view));
			side[i] = right.scale(width * (1.0 - 0.65 * t) * 0.5);
		}
		for (int i = 0; i < SEGMENTS; i++) {
			vertex(vc, m, nm, p[i].subtract(side[i]), red, green, blue, alpha);
			vertex(vc, m, nm, p[i].add(side[i]), red, green, blue, alpha);
			vertex(vc, m, nm, p[i + 1].add(side[i + 1]), red, green, blue, alpha);
			vertex(vc, m, nm, p[i + 1].subtract(side[i + 1]), red, green, blue, alpha);
		}
	}

	private static void vertex(VertexConsumer vc, Matrix4f m, Matrix3f nm, Vec3 v, float r, float g, float b, float a) {
		vc.vertex(m, (float) v.x, (float) v.y, (float) v.z)
			.color(r, g, b, a)
			.uv(0.0F, 0.0F)
			.overlayCoords(OverlayTexture.NO_OVERLAY)
			.uv2(LightTexture.FULL_BRIGHT)
			.normal(nm, 0.0F, 1.0F, 0.0F)
			.endVertex();
	}

	private static Vec3 safeNormal(Vec3 v) {
		double len = v.length();
		return len < 1e-6 ? new Vec3(0, 1, 0) : v.scale(1.0 / len);
	}
}
