package com.ysh061109.cola;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import com.ysh061109.cola.item.ColaItem;
import com.ysh061109.cola.net.Network;

/** 콜라병을 흔들어 게이지를 채우고, 놓으면 뚜껑이 날아가며 거품이 뿜어져 나가는 능력. */
public final class Spray {
	public static final float MIN_GAUGE = 0.12f;
	public static final int COOLDOWN = 80;

	private static final class State {
		float gauge;
		float lastYaw, lastPitch;
		boolean seen;
		int sprayLeft, sprayTotal;
		float power;
		float sent = -1;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private Spray() {}

	private static State state(Player player) {
		return STATES.computeIfAbsent(player.getUUID(), id -> new State());
	}

	public static float gauge(Player player) {
		return state(player).gauge;
	}

	public static boolean spraying(Player player) {
		return state(player).sprayLeft > 0;
	}

	/** 흔든 만큼 게이지를 채웁니다. 시험과 시점 회전 양쪽에서 쓰입니다. */
	public static void addShake(Player player, float degrees) {
		State s = state(player);
		s.gauge = Math.min(1f, s.gauge + Math.min(60f, degrees) * 0.0035f);
	}

	public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
		STATES.remove(event.getEntity().getUUID());
	}

	private static boolean usingCola(Player player) {
		return player.isUsingItem() && player.getUseItem().getItem() instanceof ColaItem;
	}

	public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player))
			return;
		tick(player);
	}

	/** 한 틱 처리. 시험에서 직접 부르기도 합니다. */
	public static void tick(ServerPlayer player) {
		State s = state(player);
		float yaw = player.getYRot(), pitch = player.getXRot();
		if (s.seen && usingCola(player) && s.sprayLeft <= 0) {
			float moved = Math.abs(Mth.wrapDegrees(yaw - s.lastYaw)) + Math.abs(pitch - s.lastPitch);
			if (moved > 1.5f)
				addShake(player, moved);
			else
				s.gauge = Math.max(0, s.gauge - 0.002f);
		} else if (s.sprayLeft <= 0 && s.gauge > 0) {
			s.gauge = Math.max(0, s.gauge - 0.004f);
		}
		s.lastYaw = yaw;
		s.lastPitch = pitch;
		s.seen = true;

		if (s.sprayLeft > 0)
			sprayTick(player, s);

		float shown = s.sprayLeft > 0 ? s.power * s.sprayLeft / s.sprayTotal : s.gauge;
		if (Math.abs(shown - s.sent) >= 0.01f || (shown == 0 && s.sent != 0)) {
			s.sent = shown;
			Network.sendGauge(player, shown);
		}
	}

	/** 병을 놓았을 때. 게이지가 모자라면 아무 일도 없습니다. */
	public static boolean release(ServerPlayer player, ItemStack stack) {
		State s = state(player);
		if (s.sprayLeft > 0)
			return false;
		if (s.gauge < MIN_GAUGE) {
			player.displayClientMessage(Component.translatable("cola.shake_more"), true);
			return false;
		}
		s.power = s.gauge;
		s.gauge = 0;
		s.sprayTotal = s.sprayLeft = 20 + Math.round(s.power * 80);
		stack.getOrCreateTag().putBoolean("Open", true);

		ServerLevel level = player.serverLevel();
		Vec3 look = player.getLookAngle();
		Vec3 mouth = player.getEyePosition().add(look.scale(0.9)).add(0, -0.25, 0);
		ColaMod.LOGGER.info("SPRAY look={} pitch={} yaw={}", look, player.getXRot(), player.getYRot());
		level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 1.2f, 1.5f);
		level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.9f, 1.9f); // 푸슉
		// 뚜껑이 팡 하고 날아갑니다
		Fx.fly(level, new ItemStack(Registrations.COLA_CAP.get()), mouth,
			look.scale(0.3).add(0, 0.32, 0), 18, 0.045, 0.5f, 28f);
		Network.near(level, mouth.x, mouth.y, mouth.z, new Network.Column(mouth.x, mouth.y, mouth.z, 0.06f, true));
		return true;
	}

	private static void sprayTick(ServerPlayer player, State s) {
		ServerLevel level = player.serverLevel();
		Vec3 look = player.getLookAngle();
		Vec3 mouth = player.getEyePosition().add(look.scale(0.9)).add(0, -0.25, 0);
		double range = 5.5 + s.power * 3.5;
		double reach = wallReach(level, player, mouth, look, range); // 벽 앞에서 멈춘다
		var random = level.random;
		Network.near(level, mouth.x, mouth.y, mouth.z, new Network.Jet(mouth.x, mouth.y, mouth.z,
			(float) look.x, (float) look.y, (float) look.z, s.power * (0.4f + 0.6f * s.sprayLeft / s.sprayTotal)));
		if (s.sprayLeft % 2 == 0)
			level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8f, 1.9f);

		if (s.sprayLeft % 3 == 0) {
			float damage = 1.5f + s.power * 3.5f;
			AABB box = new AABB(mouth, mouth.add(look.scale(range))).inflate(1.5);
			DamageSource source = level.damageSources().playerAttack(player);
			for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
				if (target == player)
					continue;
				// 일자로 뻗는 줄기: 시선 위에서 멀어질수록 조금 굵어지는 통로 안에 있으면 맞는다
				Vec3 to = target.getBoundingBox().getCenter().subtract(mouth);
				double along = to.dot(look);
				if (along < 0 || along > reach)
					continue;
				double off = to.subtract(look.scale(along)).length();
				if (off > 0.55 + target.getBbWidth() * 0.5 + 0.06 * along)
					continue;
				target.hurt(source, damage);
				target.push(look.x * 0.35, 0.05, look.z * 0.35);
				target.hurtMarked = true;
				target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1));
			}
		}

		if (--s.sprayLeft <= 0) {
			s.power = 0;
			player.getCooldowns().addCooldown(Registrations.COLA.get(), COOLDOWN);
			clearOpen(player);
		}
	}

	/** 시선 방향으로 가다가 처음 막히는 벽까지의 거리. 막힌 곳이 없으면 최대 사거리. 클라이언트도 같은 계산을 쓴다. */
	public static double wallReach(Level level, Entity who, Vec3 from, Vec3 look, double range) {
		HitResult hit = level.clip(new ClipContext(from, from.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
		return hit.getType() == HitResult.Type.MISS ? range : hit.getLocation().distanceTo(from);
	}

	private static void clearOpen(Player player) {
		for (ItemStack stack : player.getInventory().items)
			unopen(stack);
		for (ItemStack stack : player.getInventory().offhand)
			unopen(stack);
	}

	private static void unopen(ItemStack stack) {
		if (stack.getItem() instanceof ColaItem && stack.hasTag())
			stack.getTag().remove("Open");
	}
}
