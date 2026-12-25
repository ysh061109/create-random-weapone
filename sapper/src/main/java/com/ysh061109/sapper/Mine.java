package com.ysh061109.sapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Quaternionf;
import org.joml.Vector3f;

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

	final ServerLevel level;
	final Player owner;
	public final Skill type;
	private final Rig rig;
	private final Vec3 from, to, facing;
	private final int flight, arming;
	// 조립한 기계: 각 부품의 자리는 바닥 점 기준(+z가 앞)이고, 바닥 아래 부분은 땅에 묻혀 보이지 않습니다
	private final List<Part> parts = new ArrayList<>();
	private Part body, lamp, top;
	private final List<Ghost> blades = new ArrayList<>(), poles = new ArrayList<>(), ammo = new ArrayList<>();
	private Interaction hitbox;
	private State state = State.FLYING;
	private Vec3 at;
	private int age, fuse = -1;
	boolean done;

	// 발동 뒤
	private final List<Shard> shards = new ArrayList<>();
	private final Map<LivingEntity, Ghost[][]> bound = new HashMap<>();
	private final Map<LivingEntity, Integer> cuts = new HashMap<>();
	private LivingEntity prey;
	private Vec3 saw;

	private record Part(Ghost ghost, Vector3f offset, Quaternionf turn, float scale) {}

	private Part add(String name, double x, double y, double z, double scale, Quaternionf turn) {
		Part part = new Part(rig.add(part(name)), new Vector3f((float) x, (float) y, (float) z), turn, (float) scale);
		parts.add(part);
		return part;
	}

	private void build() {
		float quarter = (float) Math.PI / 2;
		Quaternionf up = new Quaternionf();
		switch (type) {
			case BETTY -> { // 땅에 묻은 기계식 피스톤이 맷돌을 쏘아 올립니다
				body = add("piston", 0, -0.15, 0, 0.7, up);
				top = add("millstone", 0, 0.42, 0, 0.45, up);
				lamp = add("lamp_off", 0, 0.7, 0, 0.14, up);
			}
			case SAW -> { // 기계 톱: 날을 세운 채 묻혀 있습니다
				body = add("saw", 0, -0.025, 0, 0.75, up);
				top = add("blade", 0, -0.025, 0, 0.75, new Quaternionf().rotationX(-quarter));
				lamp = add("lamp_off", 0.27, 0.26, 0.27, 0.13, up);
			}
			case SHRAPNEL -> { // 앞을 보는 케이스 선풍기에 톱니바퀴를 먹여 둡니다
				body = add("fan", 0, 0.15, 0, 0.7, new Quaternionf().rotationX(quarter));
				top = add("propeller", 0, 0.15, 0, 0.7, new Quaternionf().rotationY((float) Math.PI));
				for (int side = -1; side <= 1; side += 2)
					ammo.add(add("shard", side * 0.24, 0.08, 0.4, 0.3, new Quaternionf().rotationX(quarter)).ghost());
				lamp = add("lamp_off", 0, 0.57, 0, 0.14, up);
			}
			default -> { // 밧줄 도르래
				body = add("pulley", 0, 0.05, 0, 0.7, up);
				top = add("coil", 0, 0.05, 0, 0.7, up);
				lamp = add("lamp_off", 0, 0.47, 0, 0.14, up);
			}
		}
	}

	/** 부품 하나를 바닥 점 foot 기준 자리에 놓습니다. */
	private void put(Part part, Vec3 foot, Quaternionf q, double lift, Quaternionf turn, double k, int ticks) {
		Vector3f o = new Vector3f(part.offset()).mul((float) k).rotate(q);
		rig.put(part.ghost(), foot.add(o.x, o.y + lift, o.z), new Quaternionf(q).mul(turn), part.scale() * k, ticks);
	}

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
		build();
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

	/** 조립한 기계를 통째로 바닥 점 foot 위에 놓습니다. */
	private void place(Vec3 foot, double spin, double k, int ticks) {
		Quaternionf q = yaw(spin);
		for (Part part : parts)
			put(part, foot, q, 0, part.turn(), k, ticks);
	}

	void tick() {
		age++;
		if (!owner.isAlive() || owner.level() != level || !level.isLoaded(BlockPos.containing(at))
			|| !body.ghost().entity().isAlive() && state != State.FIRING) {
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
		lamp.ghost().show(part(age % 6 < 3 ? "lamp_on" : "lamp_off"));
		if (age < arming)
			return;
		state = State.ARMED;
		age = 0;
		sound(at, SoundEvents.LEVER_CLICK, 0.7f, 1.8f);
		hitbox = new Interaction(EntityType.INTERACTION, level);
		CompoundTag tag = hitbox.saveWithoutId(new CompoundTag());
		tag.putFloat("width", 0.9f);
		tag.putFloat("height", type == Skill.BETTY ? 0.75f : type == Skill.SHRAPNEL ? 0.65f : 0.5f);
		hitbox.load(tag);
		hitbox.setPos(at);
		hitbox.getPersistentData().putBoolean(Ghost.TAG, true);
		level.addFreshEntity(hitbox);
	}

	private void watch() {
		lamp.ghost().show(part(age % 40 < 4 ? "lamp_on" : "lamp_off"));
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
		lamp.ghost().show(part("lamp_on"));
		sound(at, SoundEvents.PISTON_EXTEND, 1.4f, 1.6f);
		Fx.burst(level, Registrations.SPARK.get(), at.add(0, 0.3, 0), 10, 0.15, 0.2);
		if (type == Skill.SAW) {
			saw = at.add(0, 0.3, 0);
			prey = victim();
			// 세워 둔 날이 눕고 반쪽 둘이 모여 둥근 톱날이 되어 튀어나갑니다
			top.ghost().remove();
			for (int i = 0; i < 2; i++)
				blades.add(rig.add(part("blade")));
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
		parts.forEach(part -> part.ghost().remove());
		poles.forEach(Ghost::remove);
	}

	/** 도약 지뢰: 피스톤이 맷돌을 밀어 올려 허리 높이에서 터뜨립니다. */
	private void betty() {
		if (age <= 8) {
			if (age == 1)
				for (int i = 0; i < 2; i++)
					poles.add(rig.add(part("pole")));
			double rise = 1.6 * Math.sin(age / 8.0 * Math.PI / 2);
			Quaternionf q = yaw(0);
			put(top, at, q, rise, new Quaternionf().rotationY(age * 0.9f), 1, 1);
			put(lamp, at, q, rise, lamp.turn(), 1, 1);
			for (int i = 0; i < poles.size(); i++) // 늘어나는 연장 막대(땅속 부분은 가려집니다)
				rig.put(poles.get(i), at.add(0, rise + 0.2 - 0.35 - i * 0.7, 0), q, 0.7, 1);
			Fx.burst(level, Registrations.SPARK.get(), at.add(0, rise + 0.2, 0), 3, 0.1, 0.05);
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
		if (age < 12) {
			Quaternionf q = yaw(0);
			Vec3 foot = age < 3 ? at : at.subtract(facing.scale(0.2));
			put(top, foot, q, 0, new Quaternionf(top.turn()).rotateZ(age * 1.4f), 1, 1);
			if (age >= 3) {
				put(body, foot, q, 0, body.turn(), 1, 2);
				put(lamp, foot, q, 0, lamp.turn(), 1, 2);
			}
		}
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
			ammo.forEach(Ghost::remove);
		}
		if (age == 12)
			hideBody();
		if (age > 12 && shards.isEmpty())
			done = true;
	}

	/** 속박 지뢰: 도르래의 밧줄로 주변의 적을 감아 세웁니다. */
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
				Ghost[][] rings = new Ghost[2][8];
				for (Ghost[] ring : rings)
					for (int i = 0; i < ring.length; i++)
						ring[i] = rig.add(part("rope"));
				bound.put(target, rings);
				sound(target.position(), SoundEvents.CHAIN_PLACE, 1.6f, 0.6f);
			}
			sound(at, SoundEvents.CHAIN_BREAK, 1.4f, 0.7f);
		}
		if (age >= 2)
			bound.forEach((target, rings) -> {
				double squeeze = Math.max(0, 1 - (age - 2) / 7.0);
				double size = (target.getBbWidth() + 0.35) * (1.15 + squeeze * 2);
				// 두 겹의 밧줄 고리: 밧줄 토막 여덟 개씩이 서로 반대로 돕니다
				for (int i = 0; i < 2; i++) {
					Vec3 centre = target.position().add(0, target.getBbHeight() * (0.22 + i * 0.36), 0);
					Quaternionf tilt = new Quaternionf().rotationX(i == 0 ? 0.16f : -0.16f);
					float turn = (i == 0 ? 1 : -1) * (age * 0.12f + (float) squeeze * 2);
					double radius = size / 2;
					for (int k = 0; k < rings[i].length; k++) {
						float angle = turn + k * (float) Math.PI / 4;
						Vector3f o = new Vector3f((float) (Math.cos(angle) * radius), 0, (float) (Math.sin(angle) * radius)).rotate(tilt);
						Quaternionf along = new Quaternionf(tilt).mul(new Quaternionf().rotationTo(0, 1, 0,
							(float) -Math.sin(angle), 0, (float) Math.cos(angle)));
						rig.put(rings[i][k], centre.add(o.x, o.y, o.z), along, target.isAlive() ? radius * 0.85 : 0.001, 2);
					}
				}
				if (age % 10 == 0 && target.isAlive())
					sound(target.position(), SoundEvents.CHAIN_STEP, 0.7f, 0.8f);
			});
		put(top, at, yaw(0), 0, new Quaternionf().rotationZ(Math.min(age, 14) * 0.7f), 1, 1); // 감개가 돌며 밧줄을 풉니다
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
		for (int i = 0; i < blades.size(); i++) {
			Quaternionf q = new Quaternionf().rotationY(age * 1.3f + i * (float) Math.PI).rotateX((float) Math.sin(age * 0.7) * 0.08f);
			// 반쪽 날의 지름 쪽(z=11)이 톱날 한가운데에 오게
			Vector3f o = new Vector3f(0, 0, -3f / 16 * 1.3f).rotate(q);
			rig.put(blades.get(i), saw.add(o.x, o.y, o.z), q, 1.3, 2);
		}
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
