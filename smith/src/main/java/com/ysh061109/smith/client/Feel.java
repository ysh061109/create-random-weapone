package com.ysh061109.smith.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ysh061109.smith.SmithMod;
import com.ysh061109.smith.Weapon;
import com.ysh061109.smith.item.BenchItem;
import com.ysh061109.smith.item.ForgedWeapon;
import com.ysh061109.smith.net.Net;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 손맛(타격감) 연출: 무기별 휘두르기 애니메이션, 스킬 동작, 맞힌 순간의 짧은 멈춤(히트스톱),
 * 카메라 흔들림, 시야 튐. 전부 클라이언트에서만 돌고, 서버 판정에는 영향이 없습니다.
 */
@Mod.EventBusSubscriber(modid = SmithMod.ID, value = Dist.CLIENT)
public final class Feel {
	public enum Kind { SLASH, CHOP, THRUST, SMASH, SWEEP, STAB, SLAM, BENCH }

	private static Kind kind;
	private static int startTick, length;
	private static int clock;   // 클라이언트 틱 (히트스톱 중에는 멈춥니다)
	private static int freeze;  // 남은 히트스톱 틱
	private static float shake; // 카메라 흔들림 세기 (점점 줄어듭니다)
	private static float fovKick;

	private Feel() {}

	private static void play(Kind k, int ticks) {
		kind = k;
		startTick = clock;
		length = ticks;
		Net.CHANNEL.sendToServer(new Net.Swing(k.ordinal()));
	}

	private static int lengthOf(Kind k) {
		return switch (k) {
			case SLASH -> 8;
			case CHOP -> 12;
			case THRUST -> 8;
			case SMASH -> 14;
			case SWEEP -> 14;
			case STAB -> 9;
			case SLAM -> 16;
			case BENCH -> 16;
		};
	}

	/** 다른 플레이어가 한 동작을 그 자리에 그리는 중인 것들. */
	private record RemoteSwing(int id, Kind kind, int length, int[] left) {}
	private static final List<RemoteSwing> REMOTE = new ArrayList<>();

	public static Runnable remoteTask(int id, int kindIndex) {
		return () -> {
			Kind[] all = Kind.values();
			Kind k = all[Math.floorMod(kindIndex, all.length)];
			if (k != Kind.BENCH)
				REMOTE.add(new RemoteSwing(id, k, lengthOf(k), new int[] {lengthOf(k)}));
		};
	}

	private static void tickRemote() {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			REMOTE.clear();
			return;
		}
		for (Iterator<RemoteSwing> it = REMOTE.iterator(); it.hasNext();) {
			RemoteSwing r = it.next();
			if (--r.left()[0] < 0) {
				it.remove();
				continue;
			}
			Entity e = level.getEntity(r.id());
			if (e == null) {
				it.remove();
				continue;
			}
			float p = 1f - (float) r.left()[0] / r.length();
			remoteParticles(level, e, r.kind(), p);
		}
	}

	/** 다른 플레이어의 휘두르기 궤적을 파티클로 그립니다(내 화면의 1인칭 움직임과 같은 모양). */
	private static void remoteParticles(ClientLevel level, Entity e, Kind k, float p) {
		Vec3 eye = e.getEyePosition();
		Vec3 hand = eye.add(0, -0.5, 0);
		double yaw = Math.toRadians(e.getYRot());
		Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
		Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
		Vec3 at;
		switch (k) {
			case SLASH -> {
				double a = Math.toRadians(Mth.lerp(p, -70f, 70f));
				at = hand.add(fwd.scale(Math.cos(a) * 1.7)).add(right.scale(Math.sin(a) * 1.7));
				level.addParticle(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 0, 0, 0);
			}
			case SWEEP -> {
				double a = p * Math.PI * 2;
				Vec3 c = e.position().add(0, 0.9, 0);
				at = c.add(fwd.scale(Math.cos(a) * 2.2)).add(right.scale(Math.sin(a) * 2.2));
				level.addParticle(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 0, 0, 0);
			}
			case CHOP, SMASH -> {
				double a = Math.toRadians(Mth.lerp(p, -120f, 40f));
				double r = k == Kind.SMASH ? 1.6 : 1.2;
				at = hand.add(fwd.scale(Math.cos(a) * r)).add(0, Math.sin(a) * r, 0);
				level.addParticle(ParticleTypes.CRIT, at.x, at.y, at.z, 0, 0, 0);
			}
			case THRUST -> {
				at = hand.add(fwd.scale(0.8 + 1.8 * p));
				level.addParticle(ParticleTypes.CRIT, at.x, at.y, at.z, 0, 0, 0);
			}
			case STAB -> {
				at = hand.add(fwd.scale(0.5 + 3.5 * p));
				level.addParticle(ParticleTypes.CRIT, at.x, at.y, at.z, 0, 0, 0);
			}
			case SLAM -> {
				Vec3 c = e.position().add(fwd.scale(3));
				double a = Math.random() * Math.PI * 2;
				double r = 3 * p;
				at = c.add(Math.cos(a) * r, 0.1, Math.sin(a) * r);
				level.addParticle(ParticleTypes.CLOUD, at.x, at.y, at.z, 0, 0.02, 0);
				if (p > 0.85f)
					level.addParticle(ParticleTypes.EXPLOSION, c.x, c.y + 0.2, c.z, 0, 0, 0);
			}
			default -> {}
		}
	}

	/** 근접 공격: 휘두르기 동작. hit이면 짧게 멈추고 카메라를 흔듭니다. */
	public static void attack(Weapon w, boolean hit) {
		switch (w) {
			case SWORD -> play(Kind.SLASH, 8);
			case AXE -> play(Kind.CHOP, 12);
			case SPEAR -> play(Kind.THRUST, 8);
			case HAMMER -> play(Kind.SMASH, 14);
		}
		if (hit) {
			freeze = Math.max(freeze, w == Weapon.HAMMER ? 4 : 2);
			shake = Math.max(shake, w == Weapon.HAMMER ? 0.25f : 0.12f);
		}
	}

	/** 우클릭 스킬: 무기마다 다른 동작과 큰 흔들림, 시야 튐. */
	public static void skill(Weapon w) {
		switch (w) {
			case SWORD -> play(Kind.THRUST, 9);
			case AXE -> play(Kind.SWEEP, 14);
			case SPEAR -> play(Kind.STAB, 9);
			case HAMMER -> play(Kind.SLAM, 16);
		}
		freeze = Math.max(freeze, 2);
		shake = Math.max(shake, 0.18f);
		fovKick = 0.1f;
	}

	/** 서버 쪽 코드에서 클라이언트 연출을 안전하게 부르기 위한 작업 묶음. */
	public static Runnable skillTask(Weapon w) {
		return () -> skill(w);
	}

	public static Runnable benchTask() {
		return Feel::bench;
	}

	/** 제작대 두드리기. */
	public static void bench() {
		play(Kind.BENCH, 16);
	}

	/** 구간별 각도: 준비(0~0.3) → 내리치기(0.3~0.55) → 원래 자리(0.55~1). */
	private static float piece(float p, float a0, float a1) {
		if (p < 0.3f)
			return a0 * (p / 0.3f);
		if (p < 0.55f)
			return a0 + (a1 - a0) * ((p - 0.3f) / 0.25f);
		return a1 * (1f - (p - 0.55f) / 0.45f);
	}

	private static float progress(float partial) {
		float t = (clock - startTick) + (freeze > 0 ? 0f : partial);
		return Mth.clamp(t / length, 0f, 1f);
	}

	@SubscribeEvent
	public static void tick(TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		if (freeze > 0)
			freeze--;
		else
			clock++;
		shake *= 0.75f;
		fovKick *= 0.8f;
		if (shake < 0.002f)
			shake = 0;
		if (fovKick < 0.002f)
			fovKick = 0;
		if (kind != null && clock - startTick >= length)
			kind = null;
		tickRemote();
	}

	@SubscribeEvent
	public static void hand(RenderHandEvent event) {
		if (kind == null || event.getHand() != InteractionHand.MAIN_HAND)
			return;
		Player player = Minecraft.getInstance().player;
		var stack = event.getItemStack();
		if (player == null || !(stack.getItem() instanceof ForgedWeapon || stack.getItem() instanceof BenchItem))
			return;
		float p = progress(event.getPartialTick());
		float side = player.getMainArm() == HumanoidArm.RIGHT ? 1f : -1f;
		PoseStack pose = event.getPoseStack();
		switch (kind) {
			case SLASH -> pose.mulPose(Axis.ZP.rotationDegrees(side * piece(p, 60f, -75f)));
			case CHOP -> pose.mulPose(Axis.XP.rotationDegrees(piece(p, -110f, 50f)));
			case THRUST -> pose.translate(0, 0, -0.5f * piece(p, -0.1f, 1.0f));
			case STAB -> pose.translate(0, 0, -0.6f * piece(p, -0.2f, 1.2f));
			case SMASH -> pose.mulPose(Axis.XP.rotationDegrees(piece(p, -130f, 70f)));
			case SWEEP -> pose.mulPose(Axis.ZP.rotationDegrees(side * piece(p, 90f, -90f)));
			case SLAM -> {
				pose.mulPose(Axis.XP.rotationDegrees(piece(p, -150f, 80f)));
				pose.translate(0, -0.12f * Mth.sin(p * Mth.PI), 0);
			}
			case BENCH -> pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(p * Mth.PI * 3f) * 35f - 10f));
		}
	}

	@SubscribeEvent
	public static void camera(ViewportEvent.ComputeCameraAngles event) {
		if (shake <= 0)
			return;
		float s = shake * 12f;
		event.setRoll(event.getRoll() + (float) (Math.random() - 0.5) * s);
		event.setPitch(event.getPitch() + (float) (Math.random() - 0.5) * s * 0.5f);
	}

	@SubscribeEvent
	public static void fov(ComputeFovModifierEvent event) {
		if (fovKick <= 0)
			return;
		event.setNewFovModifier(event.getNewFovModifier() * (1f - fovKick));
	}

	@SubscribeEvent
	public static void attacked(AttackEntityEvent event) {
		Player me = Minecraft.getInstance().player;
		if (me == null || event.getEntity() != me)
			return;
		if (me.getMainHandItem().getItem() instanceof ForgedWeapon f)
			attack(f.weapon(), true);
	}

	@SubscribeEvent
	public static void swung(PlayerInteractEvent.LeftClickEmpty event) {
		Player me = Minecraft.getInstance().player;
		if (me == null || event.getEntity() != me)
			return;
		if (me.getMainHandItem().getItem() instanceof ForgedWeapon f)
			attack(f.weapon(), false);
	}
}
