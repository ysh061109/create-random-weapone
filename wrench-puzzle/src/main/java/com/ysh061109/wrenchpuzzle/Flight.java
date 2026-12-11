package com.ysh061109.wrenchpuzzle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The finished contraption on its way: straight ahead, spinning, until it hits something. */
public final class Flight {
	private static final double SPEED = 1.1, RANGE = 32;
	private static final List<Flight> FLIGHTS = new ArrayList<>();

	private final Player owner;
	private final ServerLevel level;
	private final double damage;
	private final Vec3 origin, direction;
	private final List<Part> parts;
	private final List<Ghost> ghosts = new ArrayList<>();
	private double travelled;
	private int age;

	private Flight(Player owner, double damage, List<Part> parts) {
		this.owner = owner;
		this.level = (ServerLevel) owner.level();
		this.damage = damage;
		this.parts = parts;
		this.direction = owner.getLookAngle().normalize();
		this.origin = owner.getEyePosition().add(direction.scale(1.2));
		for (Part part : parts)
			ghosts.add(Ghost.spawn(level, origin, part.item(), part.offset(), part.rotation(), part.scale()));
	}

	public static void launch(Player owner, double damage, List<Part> parts) {
		FLIGHTS.add(new Flight(owner, damage, parts));
		owner.level().playSound(null, owner.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS,
			1.5f, 0.7f);
	}

	static void tickAll() {
		for (Iterator<Flight> it = FLIGHTS.iterator(); it.hasNext();) {
			Flight flight = it.next();
			if (!flight.tick()) {
				flight.ghosts.forEach(Ghost::remove);
				it.remove();
			}
		}
	}

	static void clear() {
		FLIGHTS.forEach(f -> f.ghosts.forEach(Ghost::remove));
		FLIGHTS.clear();
	}

	public static int inFlight() {
		return FLIGHTS.size();
	}

	private boolean tick() {
		if (++age < 3) // let the clients receive it before it moves
			return true;
		Vec3 from = origin.add(direction.scale(travelled));
		Vec3 to = origin.add(direction.scale(travelled + SPEED));
		HitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
		if (block.getType() != HitResult.Type.MISS)
			to = block.getLocation();

		Vec3 end = to;
		LivingEntity target = level
			.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1.5),
				e -> e != owner && e.isAlive() && !e.isSpectator()
					&& (e.getBoundingBox().inflate(0.6).contains(from) || e.getBoundingBox().inflate(0.6).clip(from, end).isPresent()))
			.stream()
			.min(Comparator.comparingDouble(e -> e.distanceToSqr(from)))
			.orElse(null);
		if (target != null) {
			target.hurt(level.damageSources().playerAttack(owner), (float) damage);
			target.knockback(1.2, -direction.x, -direction.z);
			burst(target.getBoundingBox().getCenter());
			return false;
		}
		if (age % 4 == 0)
			level.playSound(null, from.x, from.y, from.z, SoundEvents.FIREWORK_ROCKET_SHOOT, SoundSource.PLAYERS, 0.5f, 1.3f);
		travelled += SPEED;
		if (block.getType() != HitResult.Type.MISS || travelled >= RANGE) {
			burst(end);
			return false;
		}

		// the entities stay put; the models glide along
		Vector3f shift = direction.scale(travelled).toVector3f();
		Quaternionf spin = new Quaternionf().rotateAxis(age * 0.7f, direction.toVector3f());
		for (int i = 0; i < ghosts.size(); i++) {
			Part part = parts.get(i);
			Vector3f offset = spin.transform(new Vector3f(part.offset())).add(shift);
			ghosts.get(i).move(offset, new Quaternionf(spin).mul(part.rotation()), part.scale(), 1);
		}
		level.sendParticles(ParticleTypes.CRIT, to.x, to.y, to.z, 4, 0.2, 0.2, 0.2, 0.05);
		return true;
	}

	private void burst(Vec3 at) {
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 3, 0.4, 0.4, 0.4, 0);
		for (Part part : parts.subList(0, Math.min(8, parts.size())))
			level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Ghost.item(part.item())), at.x, at.y, at.z, 10,
				0.2, 0.2, 0.2, 0.2);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1f, 1.4f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6f, 1.2f);
	}
}
