package com.ysh061109.wrenchpuzzle;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What each kind of puzzle does when its contraption lands: a short stun for the power puzzle, a broken guard and a
 * hard shove for the demolition, and a speed change tied to the RPM for the speed puzzle (which also helps the owner
 * when the shot misses). Everything is announced to the victim so it cannot be missed.
 */
public final class Aftermath {
	public static final int STUN_TICKS = 30, ARMOR_TICKS = 160, SPEED_TICKS = 160;
	private static final UUID ARMOR = UUID.fromString("5d1c7a52-0a4c-4f0c-8e55-5e0d2a1c0001");
	private static final UUID SLOW = UUID.fromString("5d1c7a52-0a4c-4f0c-8e55-5e0d2a1c0002");
	private static final UUID RUSH = UUID.fromString("5d1c7a52-0a4c-4f0c-8e55-5e0d2a1c0003");

	private record Timed(LivingEntity entity, Attribute attribute, UUID id, int[] left) {}

	private record Stun(LivingEntity entity, int[] left) {}

	private static final List<Timed> TIMED = new ArrayList<>();
	private static final List<Stun> STUNS = new ArrayList<>();

	private Aftermath() {}

	/** How strong a speed change is for this RPM: 6% at the lowest up to 60% at 256 RPM. */
	public static double speedFraction(int rpm) {
		return Math.min(0.6, Math.max(0.05, rpm / 256.0 * 0.6));
	}

	/** The contraption hit something living. */
	public static void hit(Player owner, LivingEntity target, PuzzleType type, int rpm, Vec3 direction) {
		if (!(target.level() instanceof ServerLevel level))
			return;
		Vec3 at = target.getBoundingBox().getCenter();
		switch (type) {
			case PIPES -> {
				stun(target);
				Particles.burst(level, Particles.SPARK.get(), at, 40, 0.5, 0.25);
				notify(target, Component.translatable("wrenchpuzzle.hit.stun").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
				notify(owner, Component.translatable("wrenchpuzzle.hit.stun.owner").withStyle(ChatFormatting.YELLOW));
			}
			case DEMOLISH -> {
				timed(target, Attributes.ARMOR, ARMOR, new AttributeModifier(ARMOR, "wrenchpuzzle_armor_break", -12.0,
					AttributeModifier.Operation.ADDITION), ARMOR_TICKS);
				target.knockback(1.6, -direction.x, -direction.z);
				target.setDeltaMovement(target.getDeltaMovement().add(0, 0.45, 0));
				target.hurtMarked = true;
				Particles.burst(level, Particles.WARN.get(), at, 1, 0, 0);
				Particles.burst(level, Particles.SMOKE.get(), at, 24, 0.5, 0.08);
				Particles.burst(level, Particles.SPARK.get(), at, 30, 0.4, 0.4);
				notify(target, Component.translatable("wrenchpuzzle.hit.armor", ARMOR_TICKS / 20).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
				notify(owner, Component.translatable("wrenchpuzzle.hit.armor.owner").withStyle(ChatFormatting.RED));
			}
			case SPEED -> {
				int pct = (int) Math.round(speedFraction(rpm) * 100);
				timed(target, Attributes.MOVEMENT_SPEED, SLOW, new AttributeModifier(SLOW, "wrenchpuzzle_slow", -speedFraction(rpm),
					AttributeModifier.Operation.MULTIPLY_TOTAL), SPEED_TICKS);
				Particles.burst(level, Particles.SMOKE.get(), at, 20, 0.5, 0.03);
				Particles.burst(level, Particles.SPARK.get(), at, 16, 0.4, 0.15);
				notify(target, Component.translatable("wrenchpuzzle.hit.speed", rpm, pct).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
				notify(owner, Component.translatable("wrenchpuzzle.hit.speed.owner", rpm, pct).withStyle(ChatFormatting.AQUA));
			}
		}
		level.playSound(null, at.x, at.y, at.z, Sounds.SHAKE.get(), SoundSource.PLAYERS, 1.2f, 0.8f);
	}

	/** The contraption flew off without hitting anyone: a speed-puzzle owner keeps the RPM as a burst of speed. */
	public static void missed(Player owner, PuzzleType type, int rpm) {
		if (type != PuzzleType.SPEED || rpm <= 0)
			return;
		int pct = (int) Math.round(speedFraction(rpm) * 100);
		timed(owner, Attributes.MOVEMENT_SPEED, RUSH, new AttributeModifier(RUSH, "wrenchpuzzle_rush", speedFraction(rpm),
			AttributeModifier.Operation.MULTIPLY_TOTAL), SPEED_TICKS);
		notify(owner, Component.translatable("wrenchpuzzle.miss.speed", rpm, pct).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
		if (owner.level() instanceof ServerLevel level)
			Particles.burst(level, Particles.SPARK.get(), owner.position().add(0, 1.0, 0), 20, 0.4, 0.2);
	}

	private static void notify(LivingEntity who, Component message) {
		if (who instanceof Player player)
			player.displayClientMessage(message, true);
	}

	private static void stun(LivingEntity target) {
		target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STUN_TICKS, 6, false, false, true));
		target.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, STUN_TICKS, 4, false, false, false));
		target.setDeltaMovement(0, Math.min(0, target.getDeltaMovement().y), 0);
		target.hurtMarked = true;
		if (target instanceof Player player)
			player.stopUsingItem();
		STUNS.removeIf(s -> s.entity == target);
		STUNS.add(new Stun(target, new int[] {STUN_TICKS}));
	}

	private static void timed(LivingEntity target, Attribute attribute, UUID id, AttributeModifier modifier, int ticks) {
		AttributeInstance instance = target.getAttribute(attribute);
		if (instance == null)
			return;
		TIMED.removeIf(t -> {
			boolean same = t.entity == target && t.id.equals(id);
			if (same) {
				AttributeInstance old = t.entity.getAttribute(t.attribute);
				if (old != null)
					old.removeModifier(t.id);
			}
			return same;
		});
		instance.removeModifier(id);
		instance.addTransientModifier(modifier);
		TIMED.add(new Timed(target, attribute, id, new int[] {ticks}));
	}

	static void tickAll() {
		for (Iterator<Timed> it = TIMED.iterator(); it.hasNext();) {
			Timed t = it.next();
			if (--t.left[0] <= 0 || !t.entity.isAlive()) {
				AttributeInstance instance = t.entity.getAttribute(t.attribute);
				if (instance != null)
					instance.removeModifier(t.id);
				it.remove();
			}
		}
		for (Iterator<Stun> it = STUNS.iterator(); it.hasNext();) {
			Stun s = it.next();
			if (--s.left[0] <= 0 || !s.entity.isAlive()) {
				it.remove();
				continue;
			}
			if (s.entity.level() instanceof ServerLevel level) {
				Vec3 head = s.entity.position().add(0, s.entity.getBbHeight() + 0.3, 0);
				if (s.left[0] % 2 == 0)
					Particles.burst(level, Particles.SPARK.get(), head, 4, 0.35, 0.05);
				if (s.left[0] % 10 == 0)
					Particles.burst(level, Particles.WARN.get(), head, 1, 0, 0);
			}
		}
	}

	static void clear() {
		for (Timed t : TIMED) {
			AttributeInstance instance = t.entity.getAttribute(t.attribute);
			if (instance != null)
				instance.removeModifier(t.id);
		}
		TIMED.clear();
		STUNS.clear();
	}
}
