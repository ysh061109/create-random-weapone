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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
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
		level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 1.2f, 1.5f);
		level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.35f, 2.0f);
		// 뚜껑이 팡 하고 날아갑니다
		Fx.fly(level, new ItemStack(Registrations.COLA_CAP.get()), mouth,
			look.scale(0.3).add(0, 0.32, 0), 18, 0.045, 0.5f, 28f);
		level.sendParticles(Registrations.FOAM.get(), mouth.x, mouth.y, mouth.z, 20, 0.1, 0.1, 0.1, 0.12);
		return true;
	}

	private static void sprayTick(ServerPlayer player, State s) {
		ServerLevel level = player.serverLevel();
		Vec3 look = player.getLookAngle();
		Vec3 mouth = player.getEyePosition().add(look.scale(0.9)).add(0, -0.25, 0);
		double speed = 0.55 + s.power * 0.55;
		double range = 5 + s.power * 6;
		var random = level.random;

		for (int i = 0; i < 7; i++) {
			Vec3 d = look.add(gauss(random, 0.07), gauss(random, 0.07), gauss(random, 0.07)).normalize();
			level.sendParticles(Registrations.FOAM.get(), mouth.x, mouth.y, mouth.z, 0, d.x, d.y, d.z, speed * (0.7 + random.nextDouble() * 0.5));
		}
		for (int i = 0; i < 4; i++) {
			Vec3 d = look.add(gauss(random, 0.05), gauss(random, 0.05), gauss(random, 0.05)).normalize();
			level.sendParticles(Registrations.DROP.get(), mouth.x, mouth.y, mouth.z, 0, d.x, d.y, d.z, speed * (0.9 + random.nextDouble() * 0.4));
		}
		if (s.sprayLeft % 5 == 0)
			level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.7f, 1.7f);

		if (s.sprayLeft % 3 == 0) {
			float damage = 1.5f + s.power * 3.5f;
			AABB box = new AABB(mouth, mouth.add(look.scale(range))).inflate(range * 0.3);
			DamageSource source = level.damageSources().playerAttack(player);
			for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
				if (target == player)
					continue;
				Vec3 to = target.getBoundingBox().getCenter().subtract(mouth);
				double dist = to.length();
				if (dist > range || dist < 0.01 || to.normalize().dot(look) < 0.88)
					continue;
				target.hurt(source, damage);
				target.push(look.x * 0.25, 0.06, look.z * 0.25);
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

	private static double gauss(net.minecraft.util.RandomSource random, double scale) {
		return random.nextGaussian() * scale;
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
