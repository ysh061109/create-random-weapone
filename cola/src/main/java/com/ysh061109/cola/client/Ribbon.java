package com.ysh061109.cola.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ysh061109.cola.ColaMod;
import com.ysh061109.cola.Spray;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 병 입에서 나가는 콜라 액체를 그린다.
 * <ul>
 * <li>줄기: 매 틱 서버가 보내는 분사마다 짧은 액체 조각이 생기고, 이어지면 중력에 따라 포물선을 그리는 기둥이 된다.
 * 단면은 두 방향으로 교차한 띠라서 어느 쪽에서 봐도 두께가 있다. 표면에는 빛 반사가 천천히 흐른다.</li>
 * <li>물방울: 줄기 끝에서 떨어져 나가는 작은 방울들. 둥근 점이 아니라 진행 방향으로 늘어진 줄무늬로 그리고, 중력을 받는다.</li>
 * </ul>
 * 벽은 줄기와 물방울 모두 벽 앞에서 멈춘다.
 */
@Mod.EventBusSubscriber(modid = ColaMod.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Ribbon {
	/** 줄기 조각 하나가 살아 있는 틱 수. 서버가 매 틱 새로 쏘므로 짧아도 줄기는 끊기지 않는다. */
	private static final int LIFE = 12;
	private static final int SEGMENTS = 18;
	private static final int DROP_LIFE = 16;
	/** 액체에 작용하는 중력(틱당 가속도). 바닐라 낙하 가속도보다 조금 약하다. */
	private static final double G = 0.045;
	private static final ResourceLocation WHITE = new ResourceLocation("minecraft", "textures/misc/white.png");
	private static final List<Ribbon> LIVE = new ArrayList<>();
	private static final List<Drop> DROPS = new ArrayList<>();

	private final Vec3 origin;
	private final Vec3 dir;
	private final double speed;
	private final float power;
	private final long born;
	/** 벽까지 닿는 거리. 이보다 길게 그리지 않는다. */
	private final double reach;

	private record Drop(Vec3 origin, Vec3 vel, long born, double size) {}

	private Ribbon(Vec3 origin, Vec3 dir, double speed, float power, long born, double reach) {
		this.origin = origin;
		this.dir = dir;
		this.speed = speed;
		this.power = power;
		this.born = born;
		this.reach = reach;
	}

	/** 서버가 보낸 분사 한 틱분을 액체 조각으로 등록한다. 클라이언트 메인 스레드에서만 부른다. */
	public static void spawn(Vec3 origin, Vec3 dir, double speed, float power, long born, double reach) {
		LIVE.add(new Ribbon(origin, safeNormal(dir), speed, power, born, reach));
	}

	/**
	 * 줄기 끝 근처에서 떨어져 나가는 물방울. 벽 앞에서 떨어질 만큼만 만들고, 벽을 넘을 것 같으면 만들지 않는다.
	 */
	public static void spawnDrops(Level level, Vec3 mouth, Vec3 dir, double speed, double power, long born, double reach, RandomSource r) {
		Vec3 d = safeNormal(dir);
		int n = 3 + (int) (6 * power); // 줄기 끝에서 튀는 방울은 많고 작게 (기포가 터질 때처럼)
		for (int i = 0; i < n; i++) {
			double s = reach * (0.55 + 0.4 * r.nextDouble());
			if (s < 0.3)
				continue;
			Vec3 at = mouth.add(d.scale(s));
			Vec3 vel = d.scale(speed * (0.6 + 0.5 * r.nextDouble()))
				.add(r.nextGaussian() * 0.025, r.nextGaussian() * 0.025 + 0.03, r.nextGaussian() * 0.025);
			double travel = vel.length() * DROP_LIFE;
			if (Spray.wallReach(level, null, at, safeNormal(vel), travel) < travel)
				continue;
			DROPS.add(new Drop(at, vel, born, 0.05 + 0.05 * r.nextDouble()));
		}
	}

	@SubscribeEvent
	public static void onRenderLevel(RenderLevelStageEvent event) {
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES)
			return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			LIVE.clear();
			DROPS.clear();
			return;
		}
		if (LIVE.isEmpty() && DROPS.isEmpty())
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
			double width = 0.13 + r.power * 0.1;
			// 바깥의 연한 거품 띠 → 검은 갈색 액체 → 흐르는 빛 반사 띠 순서로 겹친다
			r.column(vc, m, nm, cam, len, width * 2.6, age, 0.95f, 0.88f, 0.75f, (float) (0.34 * fade), 0, SEGMENTS); // 기체가 섞인 거품 띠
			r.column(vc, m, nm, cam, len, width, age, 0.1f, 0.05f, 0.025f, (float) (0.95 * fade), 0, SEGMENTS);
			int start = (int) ((age * 1.2) % SEGMENTS);
			r.column(vc, m, nm, cam, len, width * 0.35, age, 1.0f, 0.98f, 0.94f, (float) (0.85 * fade), start, Math.min(SEGMENTS, start + 5));
		}

		drawDrops(vc, m, nm, cam, now, partial);

		buffers.endBatch(type);
		ps.popPose();
	}

	/** 위치 = 출발점 + 진행 방향 이동 + 중력에 의한 아래로 휘어짐. 두 방향으로 교차한 띠를 그린다. */
	private void column(VertexConsumer vc, Matrix4f m, Matrix3f nm, Vec3 cam, double len, double width, double age,
			float red, float green, float blue, float alpha, int from, int to) {
		if (alpha <= 0.001f || len <= 0.01)
			return;
		Vec3[] p = new Vec3[SEGMENTS + 1];
		Vec3[] sideA = new Vec3[SEGMENTS + 1];
		Vec3[] sideB = new Vec3[SEGMENTS + 1];
		for (int i = 0; i <= SEGMENTS; i++) {
			double t = i / (double) SEGMENTS;
			double s = len * t;
			double ticks = s / speed;
			double sag = 0.5 * G * ticks * ticks; // 중력에 의해 아래로 휘어진다
			// 표면이 살짝 출렁인다. 끝으로 갈수록 크게.
			double wob = Math.sin(t * 7.0 + age * 0.6) * 0.035 * t;
			p[i] = origin.add(dir.scale(s)).add(wob, -sag, 0);
		}
		for (int i = 0; i <= SEGMENTS; i++) {
			double t = i / (double) SEGMENTS;
			Vec3 right = safeNormal(dir.cross(p[i].subtract(cam)));
			Vec3 up = safeNormal(dir.cross(right));
			double w = width * (1.0 - 0.65 * t) * 0.5;
			sideA[i] = right.scale(w);
			sideB[i] = up.scale(w);
		}
		strip(vc, m, nm, p, sideA, from, to, red, green, blue, alpha);
		strip(vc, m, nm, p, sideB, from, to, red, green, blue, alpha);
	}

	private static void strip(VertexConsumer vc, Matrix4f m, Matrix3f nm, Vec3[] p, Vec3[] side, int from, int to,
			float red, float green, float blue, float alpha) {
		for (int i = from; i < to; i++) {
			vertex(vc, m, nm, p[i].subtract(side[i]), red, green, blue, alpha);
			vertex(vc, m, nm, p[i].add(side[i]), red, green, blue, alpha);
			vertex(vc, m, nm, p[i + 1].add(side[i + 1]), red, green, blue, alpha);
			vertex(vc, m, nm, p[i + 1].subtract(side[i + 1]), red, green, blue, alpha);
		}
	}

	/** 물방울: 카메라를 향한 작은 어두운 방울 조각과 그 위의 작은 빛 반사. 늘어진 줄무늬는 쓰지 않는다. */
	private static void drawDrops(VertexConsumer vc, Matrix4f m, Matrix3f nm, Vec3 cam, long now, float partial) {
		for (Iterator<Drop> it = DROPS.iterator(); it.hasNext();) {
			Drop d = it.next();
			double age = now - d.born + partial;
			if (age >= DROP_LIFE) {
				it.remove();
				continue;
			}
			Vec3 pos = at(d, age);
			Vec3 toCam = safeNormal(cam.subtract(pos));
			Vec3 right = safeNormal(new Vec3(0, 1, 0).cross(toCam));
			Vec3 up = safeNormal(toCam.cross(right));
			double size = d.size * (1.0 - 0.4 * age / DROP_LIFE);
			float alpha = (float) (0.95 * (1.0 - age / DROP_LIFE));
			quad(vc, m, nm, pos, right.scale(size * 0.5), up.scale(size * 0.5), 0.1f, 0.05f, 0.025f, alpha);
			Vec3 glint = pos.add(up.scale(size * 0.25)).subtract(right.scale(size * 0.2));
			quad(vc, m, nm, glint, right.scale(size * 0.15), up.scale(size * 0.15), 1.0f, 0.97f, 0.92f, alpha);
		}
	}

	private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f nm, Vec3 c, Vec3 ra, Vec3 ua,
			float red, float green, float blue, float alpha) {
		vertex(vc, m, nm, c.subtract(ra).subtract(ua), red, green, blue, alpha);
		vertex(vc, m, nm, c.add(ra).subtract(ua), red, green, blue, alpha);
		vertex(vc, m, nm, c.add(ra).add(ua), red, green, blue, alpha);
		vertex(vc, m, nm, c.subtract(ra).add(ua), red, green, blue, alpha);
	}

	private static Vec3 at(Drop d, double age) {
		return d.origin.add(d.vel.scale(age)).add(0, -0.5 * G * age * age, 0);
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
