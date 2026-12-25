package com.ysh061109.stoker;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.joml.Quaternionf;

import com.ysh061109.stoker.net.Network;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 화부의 스킬. 화염구와 화염 방사는 등의 기계팔이 든 블레이즈 버너에서 나가고, 던지기와 포탑은 커다란 기계팔이
 * 따로 솟아납니다. 블레이즈 케이크를 먹이면 Create처럼 초가열(푸른 불)이 되어 모두 강해집니다.
 */
public final class Skills {
	private static final List<Run> ACTIVE = new ArrayList<>(), ADDED = new ArrayList<>();
	private static final Map<UUID, Map<Skill, Long>> READY = new HashMap<>();
	private static final Map<UUID, Turret> TURRETS = new HashMap<>();

	private Skills() {}

	public static int active() {
		return ACTIVE.size() + ADDED.size();
	}

	/** 스킬을 씁니다. 손에 든 것이 맞지 않거나, 대기 중이거나, 대상이 없으면 false(대기시간도 없음). */
	public static boolean use(Player player, Skill skill) {
		if (!(player.level() instanceof ServerLevel level) || !player.isAlive() || !Tools.ready(player, skill))
			return false;
		long now = level.getGameTime();
		Map<Skill, Long> ready = READY.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
		long left = ready.getOrDefault(skill, 0L) - now;
		if (left > 0) {
			tell(player, Component.translatable("stoker.cooldown", Component.translatable(skill.key()), (left + 19) / 20));
			return false;
		}
		Pack.update(player);
		boolean done = switch (skill) {
			case VOLLEY -> start(new Volley(player, level));
			case BREATH -> start(new Breath(player, level));
			case THROW -> grab(player, level);
			case TURRET -> place(player, level);
			case CAKE -> feed(player);
			case LEAP -> start(new Leap(player, level));
		};
		if (!done)
			return false;
		int ticks = StokerConfig.COOLDOWN.get(skill).get() * 20;
		ready.put(skill, now + ticks);
		if (player instanceof ServerPlayer server)
			Network.timer(server, skill.ordinal(), ticks);
		return true;
	}

	private static void tell(Player player, Component message) {
		player.displayClientMessage(message.copy().withStyle(ChatFormatting.RED), true);
	}

	private static boolean start(Run run) {
		ADDED.add(run);
		return true;
	}

	private static boolean grab(Player player, ServerLevel level) {
		LivingEntity target = Throw.aimed(player, level);
		if (target == null) {
			tell(player, Component.translatable("stoker.no_target"));
			return false;
		}
		return start(new Throw(player, level, target));
	}

	private static boolean place(Player player, ServerLevel level) {
		Turret old = TURRETS.remove(player.getUUID());
		if (old != null)
			old.done = true;
		Turret turret = new Turret(player, level);
		TURRETS.put(player.getUUID(), turret);
		return start(turret);
	}

	private static boolean feed(Player player) {
		Pack pack = Pack.of(player);
		if (pack == null || pack.seething())
			return false;
		pack.feed();
		return true;
	}

	@SubscribeEvent
	public static void onServerTick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		ACTIVE.addAll(ADDED); // 도는 중에 새로 생긴 것(화염구)은 다음 틱부터
		ADDED.clear();
		ACTIVE.removeIf(run -> {
			if (!run.done && run.step())
				return false;
			run.end();
			return true;
		});
	}

	private static Turret turretOf(Entity hitbox) {
		for (Turret turret : TURRETS.values())
			if (!turret.done && turret.hitbox == hitbox)
				return turret;
		return null;
	}

	/** 포탑을 때립니다. 주인과 팀원의 주먹은 통하지 않습니다. */
	@SubscribeEvent
	public static void onPunch(AttackEntityEvent event) {
		Turret turret = turretOf(event.getTarget());
		if (turret == null)
			return;
		event.setCanceled(true);
		Player attacker = event.getEntity();
		if (!attacker.level().isClientSide && turret.enemy(attacker)) {
			float strength = attacker.getAttackStrengthScale(0.5f);
			turret.damage(attacker.getAttributeValue(Attributes.ATTACK_DAMAGE) * (0.2 + 0.8 * strength * strength));
			attacker.resetAttackStrengthTicker();
		}
	}

	/** 화살 같은 투사체로도 부술 수 있고, 내 편의 것은 그냥 지나갑니다. */
	@SubscribeEvent
	public static void onImpact(ProjectileImpactEvent event) {
		if (!(event.getRayTraceResult() instanceof EntityHitResult hit))
			return;
		Turret turret = turretOf(hit.getEntity());
		if (turret == null)
			return;
		event.setCanceled(true);
		if (event.getProjectile().getOwner() instanceof LivingEntity shooter && turret.enemy(shooter)) {
			turret.damage(Math.max(2, event.getProjectile().getDeltaMovement().length() * 2.5));
			event.getProjectile().discard();
		}
	}

	@SubscribeEvent
	public static void onStopping(ServerStoppingEvent event) {
		stopAll();
		READY.clear();
	}

	/** 대기시간을 지웁니다(화면 촬영용). */
	public static void resetCooldowns() {
		READY.clear();
	}

	/** 돌고 있는 장치를 모두 치웁니다(서버 종료, 시험). */
	public static void stopAll() {
		ACTIVE.forEach(Run::end);
		ADDED.forEach(Run::end);
		ACTIVE.clear();
		ADDED.clear();
		TURRETS.clear();
	}

	/** 돌아가는 중인 것 하나. */
	private abstract static class Run {
		final Player owner;
		final ServerLevel level;
		final Rig rig;
		boolean done;
		int age;

		Run(Player owner, ServerLevel level) {
			this.owner = owner;
			this.level = level;
			this.rig = new Rig(level, owner.position().add(0, 1, 0));
		}

		abstract boolean step();

		/** 끝날 때 치우기. */
		void end() {
			rig.remove();
		}

		/** 팀원(아군 공격이 꺼진 팀)과 갑옷 거치대, 관전자·크리에이티브는 맞지 않습니다. */
		boolean enemy(LivingEntity e) {
			if (e == owner || !e.isAlive() || e.isSpectator() || e instanceof ArmorStand
				|| e instanceof Player p && p.isCreative())
				return false;
			return !owner.isAlliedTo(e) || owner.getTeam() == null || owner.getTeam().isAllowFriendlyFire();
		}

		boolean open(Vec3 from, Vec3 to) {
			return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner))
				.getType() == HitResult.Type.MISS;
		}

		/** from에서 벽에 가리지 않는 적. */
		boolean visible(Vec3 from, LivingEntity e) {
			return open(from, e.getBoundingBox().getCenter()) || open(from, e.getEyePosition());
		}

		boolean hurt(LivingEntity target, double amount) {
			target.invulnerableTime = 0;
			if (amount <= 0 || !target.hurt(level.damageSources().playerAttack(owner), (float) amount))
				return false;
			if (owner instanceof ServerPlayer server && server.connection != null) // 쏜 사람만 듣는 적중음
				server.playNotifySound(SoundEvents.ARROW_HIT_PLAYER, SoundSource.PLAYERS, 0.5f, 1.2f);
			return true;
		}

		void scorch(LivingEntity target) {
			int ticks = StokerConfig.SCORCH_SECONDS.get() * 20;
			if (ticks > 0 && target.isAlive())
				target.addEffect(new MobEffectInstance(Registrations.SCORCHED.get(), ticks, 0, false, false, true), owner);
		}

		void push(LivingEntity target, Vec3 motion) {
			double keep = 1 - Math.min(1, target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			target.setDeltaMovement(target.getDeltaMovement().add(motion.scale(keep)));
			target.hurtMarked = true;
		}

		/** 화염구가 터집니다. 벽 뒤는 맞지 않습니다. */
		void explode(Vec3 at, Vec3 from, double radius, double damage, boolean seething) {
			Fx.burst(level, seething ? Registrations.BLUE.get() : Registrations.FLAME.get(), at, 24, 0.15, radius * 0.09);
			Fx.burst(level, Registrations.SPARK.get(), at, 12, 0.1, 0.35);
			Fx.burst(level, Registrations.SMOKE.get(), at, 8, radius * 0.3, 0.03);
			sound(at, SoundEvents.GENERIC_EXPLODE, 0.7f, seething ? 1.3f : 1.7f);
			for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius), this::enemy)) {
				Vec3 middle = target.getBoundingBox().getCenter();
				if (target.getBoundingBox().distanceToSqr(at) > radius * radius || !visible(from, target))
					continue;
				if (hurt(target, damage)) {
					scorch(target);
					push(target, middle.subtract(at).normalize().scale(0.25).add(0, 0.1, 0));
				}
			}
		}

		void sound(Vec3 at, SoundEvent event, float volume, float pitch) {
			level.playSound(null, at.x, at.y, at.z, event, SoundSource.PLAYERS, volume, pitch);
		}

		/** 조준한 점(적을 겨누면 그 적). */
		Vec3 aimPoint(double range) {
			Vec3 eye = owner.getEyePosition();
			Vec3 end = owner.pick(range, 1f, false).getLocation();
			Vec3 to = end;
			return level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, to).inflate(1), this::enemy).stream()
				.map(e -> e.getBoundingBox().inflate(0.3).clip(eye, to).orElse(null)).filter(java.util.Objects::nonNull)
				.min(Comparator.comparingDouble(eye::distanceToSqr)).orElse(end);
		}

		/** 등의 버너 입구. 장비가 없으면 눈앞. */
		Vec3 mouth() {
			Pack pack = Pack.of(owner);
			Vec3 at = pack == null ? null : pack.burnerMouth();
			if (at == null || at.distanceToSqr(owner.getEyePosition()) > 9 || !open(owner.getEyePosition(), at))
				return owner.getEyePosition().add(owner.getLookAngle().scale(0.6)).add(0, -0.15, 0);
			return at;
		}
	}

	/** 버너가 화염구를 연달아 뱉습니다(초가열이면 다섯 발, 더 크게 터짐). */
	private static final class Volley extends Run {
		private final boolean seething;
		private final int shots, gap;

		Volley(Player owner, ServerLevel level) {
			super(owner, level);
			this.seething = Pack.seething(owner);
			this.shots = seething ? 5 : 3;
			this.gap = seething ? 3 : 4;
			aimBurner(shots * gap + 12);
		}

		private void aimBurner(int ticks) {
			Pack pack = Pack.of(owner);
			if (pack != null)
				pack.aim(owner.getLookAngle(), ticks);
		}

		@Override
		boolean step() {
			if (!owner.isAlive())
				return false;
			aimBurner((shots * gap - age) + 8);
			// 팔이 버너를 앞으로 내미는 동안 3틱 기다립니다
			if (age >= 3 && (age - 3) % gap == 0) {
				Vec3 from = mouth();
				Vec3 direction = aimPoint(40).subtract(from).normalize();
				ADDED.add(new Fireball(owner, level, from, direction, StokerConfig.DAMAGE.get(Skill.VOLLEY).get(), seething));
				sound(from, SoundEvents.BLAZE_SHOOT, 0.8f, seething ? 0.8f : 1.2f);
			}
			return ++age <= 3 + (shots - 1) * gap;
		}
	}

	/** 직선으로 나는 화염구(모드 고유 모델과 불꼬리). */
	private static final class Fireball extends Run {
		private static final double SPEED = 1.4;
		private final Ghost core;
		private final Vec3 velocity;
		private final double damage;
		private final boolean seething;
		private Vec3 at;

		Fireball(Player owner, ServerLevel level, Vec3 from, Vec3 direction, double damage, boolean seething) {
			super(owner, level);
			this.at = from;
			this.velocity = direction.scale(SPEED);
			this.damage = damage;
			this.seething = seething;
			core = rig.add(Parts.id(seething ? "blue_fireball" : "fireball"));
			place(0.4);
		}

		private void place(double scale) {
			rig.put(core, at, new Quaternionf().rotationXYZ(age * 0.7f, age * 0.9f, age * 0.3f), scale, 1);
		}

		@Override
		boolean step() {
			Vec3 next = at.add(velocity);
			var block = level.clip(new ClipContext(at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, owner));
			Vec3 end = block.getType() == HitResult.Type.MISS ? next : block.getLocation();
			Vec3 from = at;
			Vec3 hit = level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1), this::enemy).stream()
				.map(e -> {
					AABB box = e.getBoundingBox().inflate(0.35);
					return box.contains(from) ? from : box.clip(from, end).orElse(null);
				}).filter(java.util.Objects::nonNull).min(Comparator.comparingDouble(from::distanceToSqr)).orElse(null);
			if (hit == null && block.getType() != HitResult.Type.MISS)
				hit = end;
			if (hit != null) {
				// 벽에 터지면 벽에서 살짝 떨어진 곳에서 봅니다
				Vec3 back = hit.subtract(velocity.normalize().scale(0.2));
				explode(back, back, seething ? 2.6 : 1.7, damage, seething);
				return false;
			}
			for (int i = 0; i < 3; i++)
				Fx.drift(level, seething ? Registrations.BLUE.get() : Registrations.FLAME.get(),
					at.add(velocity.scale(i / 3.0)), velocity.scale(0.05));
			at = next;
			place(seething ? 0.75 : 0.55);
			return ++age < 36;
		}
	}

	/** 화염 방사: 1.5초 동안 보는 쪽으로 불을 뿜습니다(초가열이면 더 멀리, 푸른 불). */
	private static final class Breath extends Run {
		private static final int DURATION = 30, EVERY = 5;
		private final boolean seething;
		private final double range;

		Breath(Player owner, ServerLevel level) {
			super(owner, level);
			this.seething = Pack.seething(owner);
			this.range = StokerConfig.BREATH_RANGE.get() + (seething ? 2 : 0);
			Pack pack = Pack.of(owner);
			if (pack != null)
				pack.aim(owner.getLookAngle(), 8);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > DURATION + 3)
				return false;
			Pack pack = Pack.of(owner);
			Vec3 look = owner.getLookAngle();
			if (pack != null)
				pack.aim(look, 5);
			if (age <= 3)
				return true;
			Vec3 from = mouth();
			Vec3 direction = aimPoint(range).subtract(from).normalize();
			var random = level.random;
			for (int i = 0; i < 9; i++) {
				Vec3 spread = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(0.075);
				Fx.drift(level, seething ? Registrations.BLUE.get() : Registrations.FLAME.get(), from,
					direction.add(spread).scale(range * 0.1 * (0.8 + random.nextDouble() * 0.4)));
			}
			if (age % 3 == 0)
				Fx.drift(level, Registrations.SPARK.get(), from, direction.scale(0.7));
			if (age % 6 == 1)
				sound(from, SoundEvents.BLAZE_SHOOT, 0.6f, 0.55f);
			if (age % EVERY == 0) {
				Vec3 eye = owner.getEyePosition();
				for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, eye).inflate(range), this::enemy)) {
					Vec3 to = target.getBoundingBox().getCenter().subtract(eye);
					if (to.length() > range || to.normalize().dot(look) < 0.86 && to.length() > 2 || !visible(eye, target))
						continue;
					if (hurt(target, StokerConfig.DAMAGE.get(Skill.BREATH).get()))
						scorch(target);
				}
			}
			return true;
		}
	}

	/**
	 * 겨눈 적 곁의 땅에서 커다란 기계팔이 솟아 적을 집게로 잡아 들어 올린 뒤, 그때 내가 보고 있는 곳으로
	 * 내던집니다. 떨어진 곳에 충격이 퍼집니다.
	 */
	private static final class Throw extends Run {
		private static final double S = 2.8;
		private static final int RISE = 6, GRAB = 11, LIFT = 21, SWING = 31, GONE = 44;
		private final LivingEntity target;
		private final Vec3 centre, start;
		private final Arm arm;
		private Arm.Pose pose;
		private Vec3 landing;
		private boolean holding, thrown, ablaze;

		static LivingEntity aimed(Player player, ServerLevel level) {
			Vec3 eye = player.getEyePosition();
			Vec3 end = level.clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(StokerConfig.THROW_RANGE.get())),
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
			return level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1.5),
					e -> e != player && e.isAlive() && !e.isSpectator() && !(e instanceof ArmorStand)
						&& !(e instanceof Player p && p.isCreative())
						&& (!player.isAlliedTo(e) || player.getTeam() == null || player.getTeam().isAllowFriendlyFire())).stream()
				.filter(e -> e.getBoundingBox().inflate(0.6).clip(eye, end).isPresent())
				.min(Comparator.comparingDouble(e -> e.distanceToSqr(eye))).orElse(null);
		}

		Throw(Player owner, ServerLevel level, LivingEntity target) {
			super(owner, level);
			this.target = target;
			// 적의 옆(쓰는 사람에게 잘 보이는 쪽)에 받침을 놓습니다
			Vec3 to = target.position().subtract(owner.position()).multiply(1, 0, 1).normalize();
			Vec3 foot = floor(target.position().add(-to.z * 2.6, 0.5, to.x * 2.6));
			if (!open(target.getBoundingBox().getCenter(), foot.add(0, 2, 0)))
				foot = floor(target.position().add(to.z * 2.6, 0.5, -to.x * 2.6));
			this.centre = foot.add(0, 0.5 * S, 0);
			this.start = target.position();
			this.arm = new Arm(rig);
			sound(centre, SoundEvents.PISTON_EXTEND, 1.6f, 0.6f);
			Fx.burst(level, Registrations.SPARK.get(), foot.add(0, 0.2, 0), 16, 0.8, 0.2);
		}

		private Vec3 floor(Vec3 from) {
			BlockPos pos = BlockPos.containing(from);
			for (int i = 0; i < 8 && level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty(); i++)
				pos = pos.below();
			return new Vec3(from.x, pos.getY(), from.z);
		}

		private Vec3 around(double yawAngle, double horizontal, double height) {
			return centre.add(Math.sin(yawAngle) * horizontal, height, Math.cos(yawAngle) * horizontal);
		}

		@Override
		boolean step() {
			age++;
			if (!owner.isAlive())
				return false;
			if (age <= GONE)
				animate();
			else if (age == GONE + 1)
				rig.remove();
			if (thrown) {
				target.fallDistance = 0;
				if (age > SWING + 3 && (target.onGround() || target.isInWater()) || age > SWING + 30 || !target.isAlive()) {
					impact();
					thrown = false;
				}
			}
			return age <= GONE || thrown;
		}

		private void animate() {
			Vec3 body = target.getBoundingBox().getCenter();
			Vec3 to = start.subtract(centre);
			double yaw = Math.atan2(to.x, to.z);
			double grip = 1, scale = S;
			Vec3 tip;
			double pitch = -Math.PI / 2;
			if (age <= RISE) {
				scale = 0.4 + (S - 0.4) * age / RISE;
				tip = body.add(0, 1.8, 0);
			} else if (age <= GRAB) {
				tip = body.add(0, Math.max(0, (GRAB - age) * 0.3), 0);
				if (age == GRAB) {
					grip = 0;
					holding = target.isAlive() && Arm.tip(centre, pose, S).distanceTo(body) < 2.5;
					sound(body, holding ? SoundEvents.ANVIL_PLACE : SoundEvents.PISTON_CONTRACT, 0.8f, 1.6f);
					if (!holding)
						age = SWING + 2; // 놓쳤습니다
					else {
						ablaze = target.hasEffect(Registrations.SCORCHED.get()); // 그을린 적은 불덩이가 됩니다
						if (target instanceof Player victim)
							tell(victim, Component.translatable("stoker.grabbed"));
					}
				}
			} else if (age <= LIFT) {
				grip = 0;
				tip = around(yaw, 2.6, 4.2);
				pitch = -Math.PI / 5;
			} else if (age <= SWING) {
				grip = 0;
				if (age == LIFT + 1) {
					Vec3 point = owner.pick(30, 1f, false).getLocation();
					Vec3 flat = point.subtract(centre).multiply(1, 0, 1);
					if (flat.length() > 9)
						flat = flat.normalize().scale(9);
					landing = centre.add(flat).add(0, point.y - centre.y, 0);
				}
				Vec3 aim = landing.subtract(centre);
				tip = around(Math.atan2(aim.x, aim.z), 3.6, 3.2);
				pitch = -Math.PI / 8;
			} else {
				tip = landing == null ? body.add(0, 1.5, 0) : around(Math.atan2(landing.x - centre.x, landing.z - centre.z), 4.2, 0.8);
				pitch = -Math.PI / 4;
				if (age > GONE - 6)
					scale = 0.3 + (S - 0.3) * (GONE - age) / 6.0;
			}
			Arm.Pose goal = Arm.reach(centre, tip, pitch, S);
			pose = pose == null ? goal : pose.mix(goal, age <= GRAB ? 0.7 : 0.4);
			arm.pose(centre, pose, scale, grip, age * 0.4, 2);

			if ((holding || thrown) && ablaze)
				Fx.burst(level, Registrations.FLAME.get(), body, 4, 0.35, 0.02);
			if (holding && target.isAlive()) {
				Vec3 pull = Arm.tip(centre, pose, S).subtract(body);
				if (pull.length() > 1.4)
					pull = pull.normalize().scale(1.4);
				double keep = 1 - Math.min(0.6, target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
				target.setDeltaMovement(pull.scale(keep));
				target.hurtMarked = true;
				target.fallDistance = 0;
				if (age == SWING) {
					holding = false;
					thrown = true;
					Vec3 flat = landing.subtract(target.position()).multiply(1, 0, 1);
					Vec3 toss = flat.length() < 0.1 ? Vec3.ZERO : flat.normalize().scale(Math.min(1.5, flat.length() * 0.16));
					target.setDeltaMovement(toss.scale(keep).add(0, -0.1, 0));
					target.hurtMarked = true;
					sound(body, SoundEvents.PISTON_CONTRACT, 1.4f, 1.4f);
				}
			}
		}

		private void impact() {
			Vec3 at = target.position();
			Fx.burst(level, Registrations.SMOKE.get(), at.add(0, 0.2, 0), 18, 0.9, 0.08);
			Fx.burst(level, Registrations.SPARK.get(), at.add(0, 0.2, 0), 30, 0.4, 0.4);
			Fx.burst(level, Registrations.FLAME.get(), at.add(0, 0.3, 0), 24, 0.6, 0.1);
			sound(at, SoundEvents.ANVIL_LAND, 1.2f, 0.7f);
			sound(at, SoundEvents.GENERIC_EXPLODE, 0.9f, 1.2f);
			double damage = StokerConfig.DAMAGE.get(Skill.THROW).get() * (ablaze ? 1.5 : 1);
			double radius = ablaze ? 4 : 2.5;
			if (ablaze) {
				Fx.burst(level, Registrations.FLAME.get(), at.add(0, 0.5, 0), 70, 0.4, 0.35);
				Fx.burst(level, Registrations.SMOKE.get(), at.add(0, 0.8, 0), 20, 1.2, 0.1);
				sound(at, SoundEvents.GENERIC_EXPLODE, 1.3f, 0.8f);
			}
			if (target.isAlive() && hurt(target, damage))
				scorch(target);
			Vec3 above = at.add(0, 0.8, 0);
			for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius, 1.5, radius), this::enemy)) {
				if (other == target || !visible(above, other))
					continue;
				if (ablaze)
					scorch(other);
				if (hurt(other, damage / 2))
					push(other, other.position().subtract(at).normalize().scale(0.6).add(0, 0.35, 0));
			}
		}
	}

	/** 버너 포탑: 받침 위 기계팔이 버너를 치켜들고, 보이는 적 가운데 가장 가까운 적에게 화염구를 쏩니다. */
	private static final class Turret extends Run {
		private static final double S = 1.5, B = 0.95;
		private final Vec3 centre;
		private final Ghost stand;
		private final Arm arm;
		private final Burner burner;
		private final int life = StokerConfig.TURRET_SECONDS.get() * 20;
		private final Interaction hitbox;
		private double health = StokerConfig.TURRET_HEALTH.get();
		private Vec3 look;
		private Arm.Pose pose;
		private int reload = 20;
		private boolean ready;

		Turret(Player owner, ServerLevel level) {
			super(owner, level);
			Vec3 point = owner.pick(10, 1f, false).getLocation().subtract(owner.getLookAngle().scale(0.05));
			BlockPos pos = BlockPos.containing(point);
			for (int i = 0; i < 8 && level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty(); i++)
				pos = pos.below();
			for (int i = 0; i < 3 && !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty(); i++)
				pos = pos.above();
			this.centre = Vec3.atBottomCenterOf(pos).add(0, 0.5 * S, 0);
			this.look = Vec3.directionFromRotation(0, owner.getYRot());
			stand = rig.add(Parts.id("arm_stand"));
			arm = new Arm(rig);
			burner = new Burner(rig);
			hitbox = hitbox(centre.add(0, -0.5 * S, 0));
			sound(centre, SoundEvents.PISTON_EXTEND, 1.4f, 0.8f);
			Fx.burst(level, Registrations.SPARK.get(), centre.add(0, -0.5 * S, 0), 14, 0.5, 0.15);
		}

		/** 맞을 수 있는 보이지 않는 몸통. 때리거나 쏘면 포탑이 깎입니다. */
		private Interaction hitbox(Vec3 foot) {
			Interaction box = new Interaction(EntityType.INTERACTION, level);
			CompoundTag tag = box.saveWithoutId(new CompoundTag());
			tag.putFloat("width", 1.5f);
			tag.putFloat("height", 2.8f);
			box.load(tag);
			box.setPos(foot);
			box.getPersistentData().putBoolean(Ghost.TAG, true);
			level.addFreshEntity(box);
			return box;
		}

		private void damage(double amount) {
			health -= amount;
			Fx.burst(level, Registrations.SPARK.get(), centre.add(0, 0.6, 0), 12, 0.4, 0.25);
			sound(centre, SoundEvents.ANVIL_PLACE, 0.6f, 1.7f);
			if (health > 0)
				return;
			done = true;
			Fx.burst(level, Registrations.SMOKE.get(), centre.add(0, 0.6, 0), 24, 0.6, 0.08);
			Fx.burst(level, Registrations.FLAME.get(), centre.add(0, 1.2, 0), 30, 0.3, 0.2);
			sound(centre, SoundEvents.GENERIC_EXPLODE, 0.9f, 1.3f);
			tell(owner, Component.translatable("stoker.turret_broken"));
		}

		@Override
		void end() {
			hitbox.discard();
			super.end();
		}

		@Override
		boolean step() {
			if (++age > life || !owner.isAlive() || owner.level() != level)
				return false;
			double grow = Math.min(1, Math.min(age / 8.0, (life - age + 1) / 8.0));
			boolean seething = Pack.seething(owner);
			Vec3 muzzle = centre.add(0, 2.2, 0);
			LivingEntity target = level.getEntitiesOfClass(LivingEntity.class,
					new AABB(centre, centre).inflate(StokerConfig.TURRET_RANGE.get()), this::enemy).stream()
				.filter(e -> e.distanceToSqr(centre) <= Math.pow(StokerConfig.TURRET_RANGE.get(), 2) && visible(muzzle, e))
				.min(Comparator.comparingDouble(e -> e.distanceToSqr(centre))).orElse(null);
			if (target != null)
				look = target.getBoundingBox().getCenter().subtract(muzzle).normalize();
			else
				look = Vec3.directionFromRotation(0, age * 4f); // 적을 찾아 둘러봅니다
			Vec3 flat = look.multiply(1, 0, 1).normalize();
			Arm.Pose goal = Arm.reach(centre, centre.add(flat.scale(0.65 * S)).add(0, 1.05 * S, 0), Math.PI / 2.4, S);
			pose = pose == null ? goal : pose.mix(goal, 0.35);
			rig.put(stand, centre, new Quaternionf(), S * grow, 2);
			arm.pose(centre, pose, S * grow, 0, age * 0.3, 2);
			Vec3 burnerCentre = Arm.tip(centre, pose, S * grow).add(0, 0.4 * B * grow, 0);
			boolean active = target != null && reload < 8;
			burner.pose(burnerCentre, look, B * grow, active, seething, level.getGameTime(), 2);
			burner.flicker(level, burnerCentre, B, seething);
			ready = target != null;
			if (reload > 0)
				reload--;
			if (ready && reload == 0 && grow >= 1) {
				Vec3 from = burnerCentre.add(look.scale(0.55));
				Vec3 direction = target.getBoundingBox().getCenter().subtract(from).normalize();
				ADDED.add(new Fireball(owner, level, from, direction, StokerConfig.DAMAGE.get(Skill.TURRET).get(), seething));
				sound(from, SoundEvents.BLAZE_SHOOT, 0.7f, 1.5f);
				reload = seething ? 10 : 20;
			}
			return true;
		}
	}

	/** 화염 도약: 버너를 뒤로 분사해 보는 쪽으로 튀어 나갑니다. 뛰어오른 자리에 불이 터지고, 낙하 피해는 없습니다. */
	private static final class Leap extends Run {
		private final Vec3 direction;

		Leap(Player owner, ServerLevel level) {
			super(owner, level);
			boolean seething = Pack.seething(owner);
			Vec3 look = owner.getLookAngle();
			Vec3 flat = Vec3.directionFromRotation(0, owner.getYRot());
			double speed = seething ? 1.9 : 1.5;
			double forward = speed * Math.max(0.35, Math.sqrt(1 - Math.min(1, look.y * look.y)));
			double up = Math.max(0.55, Math.min(1.25, look.y * speed + 0.45));
			Vec3 velocity = flat.scale(forward).add(0, up, 0);
			this.direction = velocity.normalize();
			owner.setDeltaMovement(velocity);
			owner.hurtMarked = true;
			owner.fallDistance = 0;
			Vec3 feet = owner.position().add(0, 0.3, 0);
			explode(feet, feet.add(0, 0.5, 0), 2.8, StokerConfig.DAMAGE.get(Skill.LEAP).get(), seething);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > 100)
				return false;
			owner.fallDistance = 0;
			if (age <= 10) { // 뒤로 뿜는 불줄기
				Pack pack = Pack.of(owner);
				if (pack != null)
					pack.aim(direction.scale(-1), 3);
				var particle = Pack.seething(owner) ? Registrations.BLUE.get() : Registrations.FLAME.get();
				Vec3 tail = owner.position().add(0, 0.7, 0).subtract(direction.scale(0.6));
				for (int i = 0; i < 5; i++)
					Fx.drift(level, particle, tail, direction.scale(-0.35 - level.random.nextDouble() * 0.2)
						.add(level.random.nextGaussian() * 0.05, level.random.nextGaussian() * 0.05, level.random.nextGaussian() * 0.05));
				Fx.drift(level, Registrations.SMOKE.get(), tail, Vec3.ZERO);
				if (age % 4 == 1)
					sound(owner.position(), SoundEvents.BLAZE_SHOOT, 0.7f, 0.7f);
			}
			return age < 12 || !owner.onGround() && !owner.isInWater();
		}
	}
}
