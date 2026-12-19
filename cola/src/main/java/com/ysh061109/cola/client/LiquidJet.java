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
 * 병 입에서 나가는 콜라 액체를 입체 관(튜브)으로 그린다.
 * <ul>
 * <li>몸통: 단면이 8각형인 관. 반지름이 출렁이고, 중력에 따라 아래로 휘며, 끝으로 갈수록 가늘어진다.
 * 법선을 단면 방향으로 주어서 조명에 따라 어두운 몸통 위에 빛 반사가 생긴다.</li>
 * <li>거품 껍질: 몸통보다 굵은 반투명 관. 크림색이고 기포처럼 출렁인다.</li>
 * </ul>
 * 매 틱 서버 분사마다 관 하나가 생기고, 겹쳐 이어지면 한 줄기가 된다. 벽 앞에서 멈춘다.
 */
@Mod.EventBusSubscriber(modid = ColaMod.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LiquidJet {
	private static final int LIFE = 12;
	private static final int SEGMENTS = 20;
	private static final int SIDES = 8;
	/** 액체에 작용하는 중력(틱당 가속도). */
	private static final double G = 0.045;
	private static final ResourceLocation WHITE = new ResourceLocation("minecraft", "textures/misc/white.png");
	private static final List<LiquidJet> LIVE = new ArrayList<>();
	/** 빛이 오는 방향(위쪽 약간 앞). 반사 계산에 쓴다. */
	private static final Vec3 LIGHT = new Vec3(0.3, 1.0, 0.2).normalize();

	private final Vec3 origin;
	private final Vec3 dir;
	private final double speed;
	private final float power;
	private final long born;
	private final double reach;

	private LiquidJet(Vec3 origin, Vec3 dir, double speed, float power, long born, double reach) {
		this.origin = origin;
		this.dir = dir;
		this.speed = speed;
		this.power = power;
		this.born = born;
		this.reach = reach;
	}

	/** 서버가 보낸 분사 한 틱분을 관으로 등록한다. 클라이언트 메인 스레드에서만 부른다. */
	public static void spawn(Vec3 origin, Vec3 dir, double speed, float power, long born, double reach) {
		LIVE.add(new LiquidJet(origin, safeNormal(dir), speed, power, born, reach));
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

		for (Iterator<LiquidJet> it = LIVE.iterator(); it.hasNext();) {
			LiquidJet j = it.next();
			double age = now - j.born + partial;
			if (age >= LIFE) {
				it.remove();
				continue;
			}
			double len = Math.min(j.speed * age, j.reach);
			double fade = 1.0 - age / LIFE;
			double radius = 0.07 + j.power * 0.05;
			// 바깥 거품 껍질 (반투명, 굵고 크림색)
			j.tube(vc, m, nm, cam, len, radius * 1.45, age, 1.0, 0.93, 0.80, (float) (0.28 * fade), 0.22);
			// 검은 갈색 몸통 (불투명에 가깝고 빛 반사가 생긴다)
			j.tube(vc, m, nm, cam, len, radius, age, 0.09, 0.045, 0.02, (float) (0.96 * fade), 0.0);
		}

		buffers.endBatch(type);
		ps.popPose();
	}

	/**
	 * 관 하나를 그린다. wobbleScale이 클수록 거품 껍질처럼 표면이 크게 출렁인다.
	 * 색은 단면 법선과 빛 방향으로 명암을 준다. 빛을 받는 쪽은 밝은 반사가 생긴다.
	 */
	private void tube(VertexConsumer vc, Matrix4f m, Matrix3f nm, Vec3 cam, double len, double radius, double age,
			double red, double green, double blue, float alpha, double wobbleScale) {
		if (alpha <= 0.001f || len <= 0.01)
			return;
		Vec3[] c = new Vec3[SEGMENTS + 1];
		double[] rad = new double[SEGMENTS + 1];
		for (int i = 0; i <= SEGMENTS; i++) {
			double t = i / (double) SEGMENTS;
			double ticks = len * t / speed;
			double sag = 0.5 * G * ticks * ticks; // 중력에 의해 아래로 휜다
			double sway = Math.sin(t * 6.0 + age * 0.7) * 0.03 * t;
			c[i] = origin.add(dir.scale(len * t)).add(sway, -sag, 0);
			// 끝으로 갈수록 가늘어지고, 반지름이 출렁인다 (기포가 섞인 표면)
			double ripple = 1.0 + wobbleScale * 0.18 * Math.sin(t * 11.0 - age * 1.1) + 0.10 * Math.sin(t * 23.0 + age * 1.9);
			rad[i] = radius * (1.0 - 0.55 * t) * ripple;
		}

		Vec3[][] ring = new Vec3[SEGMENTS + 1][SIDES];
		Vec3[][] normal = new Vec3[SEGMENTS + 1][SIDES];
		for (int i = 0; i <= SEGMENTS; i++) {
			Vec3 tangent = i < SEGMENTS ? c[i + 1].subtract(c[i]) : c[i].subtract(c[i - 1]);
			tangent = safeNormal(tangent);
			Vec3 n0 = safeNormal(tangent.cross(new Vec3(0, 1, 0)));
			if (n0.length() < 0.5) // 진행 방향이 위아래일 때
				n0 = safeNormal(tangent.cross(new Vec3(1, 0, 0)));
			Vec3 b = safeNormal(tangent.cross(n0));
			for (int j = 0; j < SIDES; j++) {
				double a = Math.PI * 2 * j / SIDES;
				Vec3 dirN = n0.scale(Math.cos(a)).add(b.scale(Math.sin(a)));
				ring[i][j] = c[i].add(dirN.scale(rad[i]));
				normal[i][j] = dirN;
			}
		}

		for (int i = 0; i < SEGMENTS; i++) {
			for (int j = 0; j < SIDES; j++) {
				int jn = (j + 1) % SIDES;
				quadShaded(vc, m, nm, cam, ring[i][j], ring[i][jn], ring[i + 1][jn], ring[i + 1][j],
					normal[i][j], normal[i][jn], normal[i + 1][jn], normal[i + 1][j], red, green, blue, alpha);
			}
		}
	}

	/** 법선 방향 명암 + 빛 반사. 어두운 몸통에도 젖은 표면의 번들거림이 나온다. */
	private static void quadShaded(VertexConsumer vc, Matrix4f m, Matrix3f nm, Vec3 cam,
			Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 na, Vec3 nb, Vec3 nc, Vec3 nd,
			double red, double green, double blue, float alpha) {
		vertexShaded(vc, m, nm, cam, a, na, red, green, blue, alpha);
		vertexShaded(vc, m, nm, cam, b, nb, red, green, blue, alpha);
		vertexShaded(vc, m, nm, cam, c, nc, red, green, blue, alpha);
		vertexShaded(vc, m, nm, cam, d, nd, red, green, blue, alpha);
	}

	private static void vertexShaded(VertexConsumer vc, Matrix4f m, Matrix3f nm, Vec3 cam, Vec3 v, Vec3 n,
			double red, double green, double blue, float alpha) {
		double diffuse = 0.35 + 0.65 * Math.max(0, n.dot(LIGHT));
		Vec3 view = safeNormal(cam.subtract(v));
		Vec3 half = safeNormal(LIGHT.add(view));
		double spec = Math.pow(Math.max(0, n.dot(half)), 28) * 0.9;
		float r = clamp((float) (red * diffuse + spec));
		float g = clamp((float) (green * diffuse + spec * 0.95));
		float b = clamp((float) (blue * diffuse + spec * 0.9));
		vc.vertex(m, (float) v.x, (float) v.y, (float) v.z)
			.color(r, g, b, alpha)
			.uv(0.0F, 0.0F)
			.overlayCoords(OverlayTexture.NO_OVERLAY)
			.uv2(LightTexture.FULL_BRIGHT)
			.normal(nm, (float) n.x, (float) n.y, (float) n.z)
			.endVertex();
	}

	private static float clamp(float v) {
		return v < 0 ? 0 : (v > 1 ? 1 : v);
	}

	private static Vec3 safeNormal(Vec3 v) {
		double len = v.length();
		return len < 1e-6 ? new Vec3(0, 1, 0) : v.scale(1.0 / len);
	}
}
