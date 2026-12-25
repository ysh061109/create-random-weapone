package com.ysh061109.sapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Quaternionf;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** 지뢰 하나: 날아가고, 장전하고, 기다리다, 발동합니다. */
public final class Mine {
	public enum State { FLYING, ARMING, ARMED, FIRING }

	private static final double S = 1.0;

	final ServerLevel level;
	final Player owner;
	public final Skill type;
	private final Rig rig;
	private final Vec3 from, to, facing;
	private final int flight, arming;
	private final Ghost plate, body, lamp;
	private Ghost blade;
	private Interaction hitbox;
	private State state = State.FLYING;
	private Vec3 at;
	private int age, fuse = -1;
	boolean done;

	// 발동 뒤
	private final List<Shard> shards = new ArrayList<>();
	private final Map<LivingEntity, Ghost[]> bound = new HashMap<>();
	private final Map<LivingEntity, Integer> cuts = new HashMap<>();
	private LivingEntity prey;
	private Vec3 saw;

	private static final class Shard {
		Ghost ghost;
		Vec3 at, velocity;
		float spin;
		int life;
	}

	Mine(ServerLevel level, Player owner, Skill type, boolean bury) {
		this.level = level;
		this.owner = owner;
		this.type = type;
		this.facing = Vec3.directionFromRotation(0, owner.getYRot());
		if (bury) {
			this.from = owner.position();
			this.to = floor(owner.position().add(0, 0.2, 0));
			this.flight = 1;
			this.arming = 10;
		} else {
			this.from = owner.getEyePosition().add(owner.getLookAngle().scale(1.6))
				.add(-facing.z * 0.45, -0.8, facing.x * 0.45);
			this.to = aim(owner);
			this.flight = (int) Math.max(5, to.distanceTo(from) * 0.8);
			this.arming = 20;
		}
		this.at = from;
		this.rig = new Rig(level, owner.position().add(0, 1, 0));
		this.plate = type == Skill.SHRAPNEL ? null : rig.add(part("plate"));
		this.body = rig.add(part(switch (type) {
			case BETTY -> "betty";
			case SAW -> "saw_housing";
			case SHRAPNEL -> "shrapnel";
			default -> "bind";
		}));
		if (type == Skill.SAW)
			blade = rig.add(part("saw_blade"));
		this.lamp = rig.add(part("lamp_off"));
		place(at, 0, bury ? 1 : 0.2, 1);
		sound(from, SoundEvents.SNOWBALL_THROW, 0.8f, 0.6f);
	}

	private static String part(String name) {
		return SapperMod.ID + ":" + name;
	}

	/** 조준한 곳(적을 겨누면 그 발밑)의 바닥. */
	private Vec3 aim(Player owner) {
		double range = SapperConfig.THROW_RANGE.get();
		Vec3 eye = owner.getEyePosition();
		Vec3 end = level.clip(new ClipContext(eye, eye.add(owner.getLookAngle().scale(range)), ClipContext.Block.COLLIDER,
			ClipContext.Fluid.NONE, owner)).getLocation();
		var direct = level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1), this::enemy).stream()
			.filter(e -> e.getBoundingBox().inflate(0.3).clip(eye, end).isPresent())
			.min(Comparator.comparingDouble(e -> e.distanceToSqr(eye)));
		if (direct.isPresent())
			return floor(direct.get().position().add(0, 0.2, 0));
		return floor(end.subtract(owner.getLookAngle().scale(0.35)));
	}

	private Vec3 floor(Vec3 point) {
		BlockPos pos = BlockPos.containing(point);
		for (int i = 0; i < 3 && !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty(); i++)
			pos = pos.above();
		for (int i = 0; i < 24 && level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty(); i++)
			pos = pos.below();
		var shape = level.getBlockState(pos.below()).getCollisionShape(level, pos.below());
		double top = shape.isEmpty() ? pos.getY() : pos.getY() - 1 + shape.max(net.minecraft.core.Direction.Axis.Y);
		return new Vec3(point.x, top, point.z);
	}

	public boolean armed() {
		return state == State.ARMED && !done && fuse < 0;
	}

	public State state() {
		return state;
	}

	public Vec3 position() {
		return at;
	}

	Interaction hitbox() {
		return hitbox;
	}

	/** ticks 뒤에 발동시킵니다(기폭, 연쇄, 맞음). */
	void fuse(int ticks) {
		if (state != State.FIRING && (fuse < 0 || ticks < fuse))
			fuse = ticks;
	}

	void defuse() {
		Fx.burst(level, Registrations.SMOKE.get(), at.add(0, 0.2, 0), 6, 0.2, 0.02);
		sound(at, SoundEvents.ITEM_BREAK, 0.8f, 1.2f);
		discard();
	}

	void discard() {
		done = true;
		remove();
	}

	void remove() {
		rig.remove();
		if (hitbox != null)
			hitbox.discard();
	}

	/** 주인과 팀원(아군 공격 꺼짐), 갑옷 거치대, 관전자·크리에이티브에는 반응하지 않습니다. */
	boolean enemy(LivingEntity e) {
		if (e == owner || !e.isAlive() || Field.bystander(e))
			return false;
		return !owner.isAlliedTo(e) || owner.getTeam() == null || owner.getTeam().isAllowFriendlyFire();
	}

	private boolean sees(Vec3 source, LivingEntity e) {
		return open(source, e.getBoundingBox().getCenter()) || open(source, e.getEyePosition());
	}

	private boolean open(Vec3 a, Vec3 b) {
		return level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner)).getType()
			== HitResult.Type.MISS;
	}

	private void sound(Vec3 where, SoundEvent event, float volume, float pitch) {
		level.playSound(null, where.x, where.y, where.z, event, SoundSource.PLAYERS, volume, pitch);
	}

	private Quaternionf yaw(double extra) {
		return new Quaternionf().rotationY((float) (Math.atan2(facing.x, facing.z) + extra));
	}

	/** 지뢰의 부품을 바닥 점 foot 위에 놓습니다. */
	private void place(Vec3 foot, double spin, double S, int ticks) {
		Quaternionf q = yaw(spin);
		Vec3 centre = foot.add(0, 0.5 * S, 0);
		if (plate != null)
			rig.put(plate, centre, q, S, ticks);
		rig.put(body, centre, q, S, ticks);
		if (blade != null)
			rig.put(blade, foot.add(0, 4.4 / 16 * S, 0), q, S * 0.6, ticks);
		double up = type == Skill.SHRAPNEL ? 3.0 / 16 : type == Skill.BIND ? -1.5 / 16 : 0;
		rig.put(lamp, centre.add(0, up, 0), q, S, ticks);
	}

	void tick() {
		age++;
		if (!owner.isAlive() || owner.level() != level || !level.isLoaded(BlockPos.containing(at))
			|| !body.entity().isAlive() && state != State.FIRING) {
			done = true;
			return;
		}
		if (fuse > 0 && --fuse == 0) {
			fire();
			fuse = -1;
		}
		switch (state) {
			case FLYING -> fly();
			case ARMING -> arm();
			case ARMED -> watch();
			case FIRING -> run();
		}
	}

	private void fly() {
		double t = Math.min(1, age / (double) flight);
		double arc = flight <= 1 ? 0 : Math.min(2.5, to.distanceTo(from) * 0.16);
		at = from.lerp(to, t).add(0, arc * 4 * t * (1 - t), 0);
		place(at, t < 1 ? age * 0.8 : 0, Math.min(1, 0.2 + t * 1.6), 1);
		if (t >= 1) {
			state = State.ARMING;
			age = 0;
			sound(at, SoundEvents.ANVIL_PLACE, 0.35f, 1.9f);
			Fx.burst(level, Registrations.SMOKE.get(), at.add(0, 0.1, 0), 5, 0.25, 0.01);
		}
	}

	private void arm() {
		lamp.show(part(age % 6 < 3 ? "lamp_on" : "lamp_off"));
		if (age < arming)
			return;
		state = State.ARMED;
		age = 0;
		sound(at, SoundEvents.LEVER_CLICK, 0.7f, 1.8f);
		hitbox = new Interaction(EntityType.INTERACTION, level);
		CompoundTag tag = hitbox.saveWithoutId(new CompoundTag());
		tag.putFloat("width", 0.9f);
		tag.putFloat("height", type == Skill.SHRAPNEL ? 0.8f : 0.55f);
		hitbox.load(tag);
		hitbox.setPos(at);
		hitbox.getPersistentData().putBoolean(Ghost.TAG, true);
		level.addFreshEntity(hitbox);
	}

	private void watch() {
		lamp.show(part(age % 40 < 4 ? "lamp_on" : "lamp_off"));
		if (age > SapperConfig.LIFE_SECONDS.get() * 20) {
			done = true;
			return;
		}
		// 주인에게만 보이는 표시
		if (age % 15 == 1 && owner instanceof ServerPlayer server && server.connection != null)
			level.sendParticles(server, Registrations.MARK.get(), true, at.x, at.y + 1.1, at.z, 1, 0, 0, 0, 0);
		if (age % 2 == 0 && victim() != null)
			fire();
	}

	/** 지뢰를 밟은(감지 범위에 든) 적. */
	private LivingEntity victim() {
		Vec3 eye = at.add(0, 0.4, 0);
		double reach = switch (type) {
			case SAW -> 4.5;
			case SHRAPNEL -> 6;
			default -> 1.8;
		};
		return level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(reach, 2, reach), this::enemy).stream()
			.filter(e -> e.getBoundingBox().distanceToSqr(eye) <= reach * reach && sees(eye, e))
			.filter(e -> type != Skill.SHRAPNEL || inCone(e, 0.75))
			.min(Comparator.comparingDouble(e -> e.distanceToSqr(at))).orElse(null);
	}

	private boolean inCone(LivingEntity e, double cos) {
		Vec3 to = e.position().subtract(at).multiply(1, 0, 1);
		return to.length() < 0.8 || to.normalize().dot(facing) >= cos;
	}

	private void fire() {
		if (state == State.FIRING)
			return;
		state = State.FIRING;
		age = 0;
		if (hitbox != null) {
			hitbox.discard();
			hitbox = null;
		}
		lamp.show(part("lamp_on"));
		sound(at, SoundEvents.PISTON_EXTEND, 1.4f, 1.6f);
		Fx.burst(level, Registrations.SPARK.get(), at.add(0, 0.3, 0), 10, 0.15, 0.2);
		if (type == Skill.SAW) {
			saw = at.add(0, 4.4 / 16, 0);
			prey = victim();
		}
	}

	private double amplify(LivingEntity target, double damage) {
		return target.hasEffect(Registrations.BOUND.get()) ? damage * 1.5 : damage;
	}

	private boolean hurt(LivingEntity target, double amount) {
		target.invulnerableTime = 0;
		var source = type == Skill.SAW ? level.damageSources().playerAttack(owner) : level.damageSources().explosion(null, owner);
		if (amount <= 0)
			return false;
		// 폭발 피해는 플레이어에게만 난이도 배율이 붙으므로, 설정값 그대로 들어가게 미리 되돌립니다
		if (target instanceof Player && source.scalesWithDifficulty())
			amount = switch (level.getDifficulty()) {
				case EASY -> Math.max(amount, 2 * (amount - 1));
				case HARD -> amount / 1.5;
				default -> amount;
			};
		if (!target.hurt(source, (float) amount))
			return false;
		if (owner instanceof ServerPlayer server && server.connection != null)
			server.playNotifySound(SoundEvents.ARROW_HIT_PLAYER, SoundSource.PLAYERS, 0.5f, 1.2f);
		return true;
	}

	private void push(LivingEntity target, Vec3 motion) {
		double keep = 1 - Math.min(1, target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
		target.setDeltaMovement(target.getDeltaMovement().add(motion.scale(keep)));
		target.hurtMarked = true;
	}

	private void run() {
		switch (type) {
			case BETTY -> betty();
			case SHRAPNEL -> shrapnel();
			case BIND -> bind();
			default -> saw();
		}
		shards.removeIf(s -> {
			s.velocity = s.velocity.add(0, -0.06, 0);
			Vec3 next = s.at.add(s.velocity);
			if (!open(s.at, next))
				s.velocity = Vec3.ZERO;
			else
				s.at = next;
			rig.put(s.ghost, s.at, new Quaternionf().rotationXYZ(s.spin * s.life, s.spin * s.life * 0.7f, 0.4f), 0.32, 1);
			if (++s.life < 16)
				return false;
			s.ghost.remove();
			return true;
		});
	}

	private void shard(Vec3 start, Vec3 velocity) {
		Shard s = new Shard();
		s.ghost = rig.add(part("shard"));
		s.at = start;
		s.velocity = velocity;
		s.spin = 0.5f + level.random.nextFloat();
		rig.put(s.ghost, start, new Quaternionf(), 0.32, 0);
		shards.add(s);
	}

	private void boom(Vec3 where, float pitch) {
		Fx.burst(level, Registrations.FLASH.get(), where, 30, 0.3, 0.3);
		Fx.burst(level, Registrations.SPARK.get(), where, 40, 0.2, 0.6);
		Fx.burst(level, Registrations.SMOKE.get(), where, 24, 0.8, 0.08);
		sound(where, SoundEvents.GENERIC_EXPLODE, 1.6f, pitch);
	}

	private void hideBody() {
		if (plate != null)
			plate.remove();
		body.remove();
		lamp.remove();
	}

	/** 도약 지뢰: 0.4초 동안 튀어 올라 돌다가 허리 높이에서 터집니다. */
	private void betty() {
		if (age <= 8) {
			Vec3 up = at.add(0, 1.6 * Math.sin(age / 8.0 * Math.PI / 2), 0);
			rig.put(body, up.add(0, 0.5 * S, 0), yaw(age * 0.9), S, 1);
			rig.put(lamp, up.add(0, 0.5 * S, 0), yaw(age * 0.9), S, 1);
			Fx.burst(level, Registrations.SPARK.get(), up, 3, 0.1, 0.05);
		}
		if (age == 9) {
			Vec3 centre = at.add(0, 1.9, 0);
			boom(centre, 1.1f);
			double radius = 4, damage = SapperConfig.DAMAGE.get(type).get();
			for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(radius), this::enemy)) {
				double distance = Math.sqrt(target.getBoundingBox().distanceToSqr(centre));
				if (distance > radius || !sees(centre, target))
					continue;
				if (hurt(target, amplify(target, damage * (1 - 0.4 * distance / radius))))
					push(target, target.position().subtract(at).multiply(1, 0, 1).normalize().scale(0.5).add(0, 0.55, 0));
			}
			for (int i = 0; i < 12; i++) {
				double a = i * Math.PI / 6;
				shard(centre, new Vec3(Math.cos(a) * 0.55, 0.15 + level.random.nextDouble() * 0.2, Math.sin(a) * 0.55));
			}
			chain(centre, 4.5, false);
			hideBody();
		}
		if (age > 9 && shards.isEmpty())
			done = true;
	}

	/** 파편 지뢰: 바라보던 쪽으로 톱니를 부채꼴로 쏟아 냅니다. */
	private void shrapnel() {
		if (age == 3) {
			Vec3 muzzle = at.add(facing.scale(0.4)).add(0, 0.5, 0);
			Fx.burst(level, Registrations.FLASH.get(), muzzle.add(facing), 24, 0.4, 0.2);
			Fx.burst(level, Registrations.SMOKE.get(), muzzle.subtract(facing.scale(0.4)), 14, 0.4, 0.05);
			sound(muzzle, SoundEvents.GENERIC_EXPLODE, 1.4f, 1.6f);
			Vec3 side = new Vec3(-facing.z, 0, facing.x);
			for (int i = 0; i < 16; i++) {
				double spread = (i / 15.0 - 0.5) * 1.4;
				Vec3 way = facing.add(side.scale(spread)).normalize();
				shard(muzzle, way.scale(0.75 + level.random.nextDouble() * 0.3).add(0, level.random.nextDouble() * 0.22, 0));
				for (int k = 1; k <= 3; k++)
					Fx.drift(level, Registrations.SPARK.get(), muzzle.add(way.scale(k)), way.scale(0.5));
			}
			double range = 8, damage = SapperConfig.DAMAGE.get(type).get();
			for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(range, 3, range), this::enemy)) {
				double distance = target.position().distanceTo(at);
				if (distance > range || !inCone(target, 0.72) || !sees(muzzle, target))
					continue;
				if (hurt(target, amplify(target, damage * (1 - 0.3 * distance / range))))
					push(target, facing.scale(0.9).add(0, 0.25, 0));
			}
			chain(at.add(facing.scale(3)), 3, true);
			// 반동으로 판이 뒤로 젖혀집니다
			rig.put(body, at.subtract(facing.scale(0.35)).add(0, 0.5 * S, 0), yaw(0).rotateX(-0.6f), S, 2);
			lamp.remove();
		}
		if (age == 12)
			body.remove();
		if (age > 12 && shards.isEmpty())
			done = true;
	}

	/** 속박 지뢰: 주변의 적을 사슬로 감아 세웁니다. */
	private void bind() {
		int ticks = SapperConfig.BIND_SECONDS.get() * 20;
		if (age == 2) {
			Vec3 eye = at.add(0, 0.5, 0);
			for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(3, 2, 3), this::enemy)) {
				if (target.getBoundingBox().distanceToSqr(eye) > 9 || !sees(eye, target))
					continue;
				hurt(target, SapperConfig.DAMAGE.get(type).get());
				target.addEffect(new MobEffectInstance(Registrations.BOUND.get(), ticks, 0, false, false, true), owner);
				target.setDeltaMovement(0, Math.min(0, target.getDeltaMovement().y), 0);
				target.hurtMarked = true;
				if (target instanceof Player victim)
					victim.displayClientMessage(Component.translatable("sapper.bound"), true);
				bound.put(target, new Ghost[] {rig.add(part("chain_ring")), rig.add(part("chain_ring"))});
				sound(target.position(), SoundEvents.CHAIN_PLACE, 1.6f, 0.6f);
			}
			sound(at, SoundEvents.CHAIN_BREAK, 1.4f, 0.7f);
		}
		if (age >= 2)
			bound.forEach((target, rings) -> {
				double squeeze = Math.max(0, 1 - (age - 2) / 7.0);
				double size = (target.getBbWidth() + 0.35) * (1.15 + squeeze * 2);
				for (int i = 0; i < 2; i++) {
					Vec3 where = target.position().add(0, target.getBbHeight() * (0.22 + i * 0.36), 0);
					Quaternionf q = new Quaternionf().rotationY((i == 0 ? 1 : -1) * (age * 0.12f + (float) squeeze * 2))
						.rotateX(i == 0 ? 0.16f : -0.16f);
					if (target.isAlive())
						rig.put(rings[i], where, q, size, 2);
					else
						rig.put(rings[i], where, q, 0.001, 1);
				}
				if (age % 10 == 0 && target.isAlive())
					sound(target.position(), SoundEvents.CHAIN_STEP, 0.7f, 0.8f);
			});
		rig.put(body, at.add(0, 0.5 * S, 0), yaw(Math.min(age, 12) * 0.6), S, 1);
		if (age > (bound.isEmpty() ? 16 : ticks + 2))
			done = true;
	}

	/** 톱날 지뢰: 톱날이 튀어나와 적을 쫓으며 벱니다(3초, 다섯 번까지). */
	private void saw() {
		if (prey == null || !prey.isAlive() || cuts.getOrDefault(prey, 0) >= 5)
			prey = level.getEntitiesOfClass(LivingEntity.class, new AABB(saw, saw).inflate(7, 3, 7), this::enemy).stream()
				.filter(e -> cuts.getOrDefault(e, 0) < 5 && sees(saw.add(0, 0.3, 0), e))
				.min(Comparator.comparingDouble(e -> e.distanceToSqr(saw))).orElse(null);
		if (age > 4 && prey != null) {
			Vec3 to = prey.position().subtract(saw).multiply(1, 0, 1);
			Vec3 next = saw.add(to.normalize().scale(Math.min(0.42, to.length())));
			Vec3 ground = floor(next.add(0, 0.9, 0));
			if (ground.y - saw.y < 1.2)
				saw = new Vec3(next.x, saw.y + (ground.y + 0.55 - saw.y) * 0.45, next.z);
		} else if (age <= 4)
			saw = saw.add(0, 0.14, 0);
		rig.put(blade, saw, new Quaternionf().rotationY(age * 1.3f).rotateX((float) Math.sin(age * 0.7) * 0.08f), 1.35, 2);
		if (age % 2 == 0)
			Fx.burst(level, Registrations.SPARK.get(), saw.add(0, -0.35, 0), 3, 0.2, 0.12);
		if (age % 5 == 1)
			sound(saw, SoundEvents.GRINDSTONE_USE, 0.9f, 1.8f);
		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(saw, saw).inflate(1), this::enemy)) {
			if (target.getBoundingBox().distanceToSqr(saw) > 0.8 || cuts.getOrDefault(target, 0) >= 5
				|| (age + target.getId()) % 8 != 0)
				continue;
			if (hurt(target, amplify(target, SapperConfig.DAMAGE.get(type).get()))) {
				cuts.merge(target, 1, Integer::sum);
				target.setDeltaMovement(target.getDeltaMovement().multiply(0.4, 1, 0.4));
				target.hurtMarked = true;
				Fx.burst(level, Registrations.SPARK.get(), target.getBoundingBox().getCenter(), 14, 0.2, 0.35);
				sound(saw, SoundEvents.ANVIL_PLACE, 0.4f, 2f);
			}
		}
		if (age > 70) {
			Fx.burst(level, Registrations.SMOKE.get(), saw, 10, 0.3, 0.03);
			done = true;
		}
	}

	/** 폭발에 휘말린 내 지뢰가 이어서 터집니다. */
	private void chain(Vec3 centre, double radius, boolean coneOnly) {
		for (Mine other : Field.mines())
			if (other != this && other.owner == owner && other.armed() && other.at.distanceTo(centre) <= radius
				&& (!coneOnly || inConeOf(other.at)))
				other.fuse(4);
	}

	private boolean inConeOf(Vec3 point) {
		Vec3 to = point.subtract(at).multiply(1, 0, 1);
		return to.length() > 0.2 && to.normalize().dot(facing) >= 0.6;
	}
}
