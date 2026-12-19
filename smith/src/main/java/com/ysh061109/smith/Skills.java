package com.ysh061109.smith;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** 무기마다 다른 우클릭 스킬과, 플레이어를 쓰러뜨렸을 때 철을 주는 보상. */
public final class Skills {
	private static final List<Bleed> BLEEDS = new ArrayList<>();

	private static final class Bleed {
		final LivingEntity target;
		final ServerPlayer source;
		int age;

		Bleed(LivingEntity target, ServerPlayer source) {
			this.target = target;
			this.source = source;
		}
	}

	private Skills() {}

	public static int cooldown(Weapon weapon) {
		return switch (weapon) {
			case SWORD -> 100;
			case AXE -> 160;
			case SPEAR -> 120;
			case HAMMER -> 200;
		};
	}

	public static void cast(ServerPlayer player, Weapon weapon) {
		switch (weapon) {
			case SWORD -> lunge(player, weapon);
			case AXE -> bleedSweep(player, weapon);
			case SPEAR -> pierce(player, weapon);
			case HAMMER -> slam(player, weapon);
		}
		player.getCooldowns().addCooldown(Registrations.WEAPONS.get(weapon).get(), cooldown(weapon));
	}

	private static Vec3 flat(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		Vec3 f = new Vec3(look.x, 0, look.z);
		return f.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : f.normalize();
	}

	private static void hit(ServerPlayer p, LivingEntity target, double amount) {
		target.hurt(p.damageSources().playerAttack(p), (float) amount);
	}

	/** 앞쪽(dir 방향 기준 minDot 이상)에 있는 살아 있는 대상들. */
	private static List<LivingEntity> inCone(ServerPlayer p, Vec3 dir, double range, double minDot) {
		Vec3 c = p.position();
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(range + 1), x -> x != p && x.isAlive())) {
			Vec3 d = t.position().subtract(c);
			double dist = Math.sqrt(d.x * d.x + d.z * d.z);
			if (dist > range)
				continue;
			if (dist > 0.01 && (d.x * dir.x + d.z * dir.z) / dist < minDot)
				continue;
			out.add(t);
		}
		return out;
	}

	private static void push(LivingEntity t, Vec3 velocity) {
		t.setDeltaMovement(velocity);
		if (t.level() instanceof ServerLevel level)
			level.getChunkSource().broadcast(t, new ClientboundSetEntityMotionPacket(t));
	}

	/** 검 - 돌진 베기: 앞으로 튀어 나가며 앞쪽의 적을 1.5배로 벱니다. */
	private static void lunge(ServerPlayer p, Weapon w) {
		Vec3 dir = flat(p);
		Vec3 v = new Vec3(dir.x * 1.1, p.onGround() ? 0.25 : p.getDeltaMovement().y, dir.z * 1.1);
		p.setDeltaMovement(v);
		p.connection.send(new ClientboundSetEntityMotionPacket(p));
		for (LivingEntity t : inCone(p, dir, 3.0, 0.3))
			hit(p, t, w.damage * 1.5);
		p.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX() + dir.x * 1.5, p.getY() + 1, p.getZ() + dir.z * 1.5, 1, 0, 0, 0, 0);
		p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 0.8f);
	}

	/** 도끼 - 출혈 베기: 주변을 크게 베고, 맞은 적에게 3번에 걸쳐 출혈을 남깁니다. */
	private static void bleedSweep(ServerPlayer p, Weapon w) {
		Vec3 dir = flat(p);
		for (LivingEntity t : inCone(p, dir, 3.0, -1)) {
			hit(p, t, w.damage);
			BLEEDS.add(new Bleed(t, p));
		}
		p.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX(), p.getY() + 1, p.getZ(), 2, 1.5, 0.3, 1.5, 0);
		p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 0.9f);
	}

	/** 창 - 관통 찌르기: 앞으로 6칸짜리 선 위의 모든 적을 1.2배로 찌릅니다. */
	private static void pierce(ServerPlayer p, Weapon w) {
		Vec3 look = p.getLookAngle();
		Vec3 eye = p.getEyePosition();
		AABB box = new AABB(eye, eye.add(look.scale(6))).inflate(1.0);
		for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, box, x -> x != p && x.isAlive())) {
			Vec3 rel = t.getBoundingBox().getCenter().subtract(eye);
			double along = rel.dot(look);
			if (along < 0.5 || along > 6)
				continue;
			double perp = rel.subtract(look.scale(along)).length();
			if (perp > 0.9 + t.getBbWidth() / 2)
				continue;
			hit(p, t, w.damage * 1.2);
		}
		for (int i = 1; i <= 6; i++) {
			Vec3 at = eye.add(look.scale(i));
			p.serverLevel().sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		}
		p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.8f, 1.4f);
	}

	/** 망치 - 내려찍기: 3칸 앞을 내리쳐 주변의 적을 1.4배로 때리고 띄웁니다. */
	private static void slam(ServerPlayer p, Weapon w) {
		Vec3 dir = flat(p);
		Vec3 c = p.position().add(dir.scale(3));
		AABB box = new AABB(c.x - 3, c.y - 2, c.z - 3, c.x + 3, c.y + 3, c.z + 3);
		for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, box, x -> x != p && x.isAlive())) {
			Vec3 d = t.position().subtract(c);
			if (Math.sqrt(d.x * d.x + d.z * d.z) > 3)
				continue;
			hit(p, t, w.damage * 1.4);
			if (t.isAlive() && !t.isRemoved())
				push(t, new Vec3(t.getDeltaMovement().x, 0.6, t.getDeltaMovement().z));
		}
		p.serverLevel().sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.2, c.z, 1, 0, 0, 0, 0);
		p.serverLevel().playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.0f, 0.6f);
	}

	/** 출혈: 10틱마다 1씩 3번 아픕니다. */
	@SubscribeEvent
	public static void tick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || BLEEDS.isEmpty())
			return;
		for (Iterator<Bleed> it = BLEEDS.iterator(); it.hasNext();) {
			Bleed b = it.next();
			b.age++;
			if (!b.target.isAlive() || b.target.isRemoved() || b.age > 30 || b.source.hasDisconnected()) {
				it.remove();
				continue;
			}
			if (b.age % 10 == 0) {
				hit(b.source, b.target, 1.0);
				if (b.target.level() instanceof ServerLevel level)
					level.sendParticles(ParticleTypes.CRIT, b.target.getX(), b.target.getY() + b.target.getBbHeight() / 2, b.target.getZ(), 4, 0.2, 0.2, 0.2, 0.1);
			}
		}
	}

	/** 플레이어를 쓰러뜨리면 철 2개를 받습니다. */
	@SubscribeEvent
	public static void onDeath(LivingDeathEvent event) {
		SmithMod.LOGGER.info("KILLDEBUG handler {} src={}", event.getEntity(), event.getSource().getEntity());
		if (!(event.getEntity() instanceof ServerPlayer victim))
			return;
		if (!(event.getSource().getEntity() instanceof ServerPlayer killer) || killer == victim)
			return;
		Forge.give(killer, new ItemStack(Items.IRON_INGOT, 2));
		killer.displayClientMessage(Component.translatable("smith.kill", victim.getDisplayName()).withStyle(ChatFormatting.GOLD), true);
	}
}
