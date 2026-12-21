package com.ysh061109.wrenchpuzzle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The finished contraption on its way: straight ahead, spinning, until it hits something. */
public final class Flight {
	private static final double SPEED = 1.1, RANGE = 32, HOMING_RANGE = 20;
	private static final List<Flight> FLIGHTS = new ArrayList<>();

	private final Player owner;
	private final ServerLevel level;
	private final double damage;
	private final Vec3 origin;
	private Vec3 direction, pos;
	private final PuzzleType type;
	private final int rpm;
	private final List<Part> parts;
	private final List<Ghost> ghosts = new ArrayList<>();
	private double travelled;
	private int age;

	private Flight(Player owner, double damage, List<Part> parts, Vec3 origin, Vec3 direction, PuzzleType type, int rpm) {
		this.type = type;
		this.rpm = rpm;
		this.pos = origin;
		this.owner = owner;
		this.level = (ServerLevel) owner.level();
		this.damage = damage;
		float scale = Config.FLIGHT_SCALE_PERCENT.get() / 100f;
		List<Part> scaled = new ArrayList<>();
		for (Part part : parts)
			scaled.add(new Part(part.item(), new Vector3f(part.offset()).mul(scale), part.rotation(),
				new Vector3f(part.scale()).mul(scale)));
		this.parts = scaled;
		this.direction = direction.normalize();
		this.origin = origin;
		for (Part part : scaled)
			ghosts.add(Ghost.spawn(level, origin, part.item(), part.offset(), part.rotation(), part.scale()));
	}

	/** The parts start where they were built and keep their size; they go {@code direction}, whatever the player does. */
	public static void launch(Player owner, double damage, List<Part> parts, Vec3 origin, Vec3 direction) {
		launch(owner, damage, parts, origin, direction, PuzzleType.PIPES, 0);
	}

	public static void launch(Player owner, double damage, List<Part> parts, Vec3 origin, Vec3 direction, PuzzleType type, int rpm) {
		FLIGHTS.add(new Flight(owner, damage, parts, origin, direction, type, rpm));
		owner.level().playSound(null, owner.blockPosition(), Sounds.LAUNCH.get(), SoundSource.PLAYERS, 1.2f, 1f);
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
		steer();
		Vec3 from = pos;
		Vec3 to = pos.add(direction.scale(SPEED));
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
			Aftermath.hit(owner, target, type, rpm, direction);
			return false;
		}
		if (age % 4 == 0)
			level.playSound(null, from.x, from.y, from.z, Sounds.WHOOSH.get(), SoundSource.PLAYERS, 0.5f, 0.9f + (age % 8) * 0.02f);
		travelled += SPEED;
		pos = end;
		if (block.getType() != HitResult.Type.MISS || travelled >= RANGE) {
			burst(end);
			Aftermath.missed(owner, type, rpm);
			return false;
		}

		// the entities stay put; the models glide along
		Vector3f shift = pos.subtract(origin).toVector3f();
		Quaternionf spin = new Quaternionf().rotateAxis(age * 0.7f, direction.toVector3f());
		for (int i = 0; i < ghosts.size(); i++) {
			Part part = parts.get(i);
			Vector3f offset = spin.transform(new Vector3f(part.offset())).add(shift);
			ghosts.get(i).move(offset, new Quaternionf(spin).mul(part.rotation()), part.scale(), 1);
		}
		Particles.burst(level, Particles.SPARK.get(), to, 3, 0.25, 0.02);
		Particles.burst(level, Particles.SMOKE.get(), from, 1, 0.1, 0.01);
		return true;
	}

	/** A gentle pull toward the living thing closest to the line of flight: it nudges, it does not chase. */
	private void steer() {
		LivingEntity best = null;
		double bestDot = 0.9; // about 25 degrees either side
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(HOMING_RANGE),
			e -> e != owner && e.isAlive() && !e.isSpectator())) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(pos);
			double len = to.length();
			if (len < 1.0 || len > HOMING_RANGE)
				continue;
			double dot = to.scale(1.0 / len).dot(direction);
			if (dot > bestDot) {
				bestDot = dot;
				best = e;
			}
		}
		double homing = Config.HOMING_PERCENT.get() / 100.0;
		if (best == null || homing <= 0)
			return;
		Vec3 want = best.getBoundingBox().getCenter().subtract(pos).normalize();
		direction = direction.scale(1 - homing).add(want.scale(homing)).normalize();
	}

	private void burst(Vec3 at) {
		Particles.burst(level, Particles.WARN.get(), at, 1, 0, 0);
		Particles.burst(level, Particles.SPARK.get(), at, 36, 0.3, 0.35);
		Particles.burst(level, Particles.SMOKE.get(), at, 10, 0.4, 0.05);
		level.playSound(null, at.x, at.y, at.z, Sounds.IMPACT.get(), SoundSource.PLAYERS, 1.3f, 1f);
	}
}
