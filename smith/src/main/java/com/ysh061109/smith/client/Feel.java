package com.ysh061109.smith.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ysh061109.smith.SmithMod;
import com.ysh061109.smith.Weapon;
import com.ysh061109.smith.item.BenchItem;
import com.ysh061109.smith.item.ForgedWeapon;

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
