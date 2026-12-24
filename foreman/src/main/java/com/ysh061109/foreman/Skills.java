package com.ysh061109.foreman;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.ysh061109.foreman.net.Network;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Create의 공장 기계를 적을 다루는 기술로 바꾼 것입니다. 장치는 모두 Create의 모델입니다. 피해보다 제어가 중심이고,
 * "프레스로 납작하게 → 분쇄 바퀴"가 연계입니다.
 */
public final class Skills {
	private static final String PRESS = "create:mechanical_press", WHEEL = "create:crushing_wheel", PAD = "create:weighted_ejector";
	private static final String GRIP = "foreman:grip_base", BAR = "foreman:grip_bar", HAND = "foreman:grip_hand";
	private static final String BELT_START = "foreman:belt_start", BELT = "foreman:belt_middle", BELT_END = "foreman:belt_end";

	private static final List<Run> ACTIVE = new ArrayList<>();
	private static final Map<UUID, Map<Skill, Long>> READY = new HashMap<>();

	private Skills() {}

	public static int active() {
		return ACTIVE.size();
	}

	/** 스킬을 씁니다. 손에 든 것이 맞지 않거나 대기 중이면 false. */
	public static boolean use(Player player, Skill skill) {
		if (!(player.level() instanceof ServerLevel level) || !player.isAlive() || !Tools.ready(player, skill))
			return false;
		long now = level.getGameTime();
		Map<Skill, Long> ready = READY.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
		long left = ready.getOrDefault(skill, 0L) - now;
		if (left > 0) {
			player.displayClientMessage(Component.translatable("foreman.cooldown", Component.translatable(skill.key()),
				(left + 19) / 20).withStyle(ChatFormatting.RED), true);
			return false;
		}
		int ticks = ForemanConfig.COOLDOWN.get(skill).get() * 20;
		ready.put(skill, now + ticks);
		if (player instanceof ServerPlayer server)
			Network.cooldown(server, skill, ticks);
		ACTIVE.add(switch (skill) {
			case GRIP -> new Grip(player, level);
			case PRESS -> new Press(player, level);
			case BELT -> new Belt(player, level);
			case WHEELS -> new Wheels(player, level);
			case EJECTOR -> new Ejector(player, level);
		});
		return true;
	}

	@SubscribeEvent
	public static void onServerTick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		for (Iterator<Run> it = ACTIVE.iterator(); it.hasNext();) {
			Run run = it.next();
			if (!run.step()) {
				run.ghosts.forEach(Ghost::remove);
				it.remove();
			}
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
		ACTIVE.forEach(r -> r.ghosts.forEach(Ghost::remove));
		ACTIVE.clear();
	}

	public static boolean isSquashed(LivingEntity e) {
		return e.hasEffect(Registrations.SQUASHED.get());
	}

	/** 수평으로 보고 있는 방향. */
	private static Vec3 flat(Player player) {
		return Vec3.directionFromRotation(0, player.getYRot());
	}

	/** 돌아가는 중인 스킬 하나. */
	private abstract static class Run {
		final Player owner;
		final ServerLevel level;
		final List<Ghost> ghosts = new ArrayList<>();
		final Vec3 spawn;
		private final Map<UUID, Integer> hits = new HashMap<>();
		int age;

		Run(Player owner, ServerLevel level) {
			this.owner = owner;
			this.level = level;
			this.spawn = owner.position().add(0, 1, 0);
		}

		abstract boolean step();

		/** 새 가상 블록(또는 머리·날)을 그 자리에 놓습니다. */
		Ghost add(String id, Vec3 at, Quaternionf rotation, Vector3f scale) {
			Ghost ghost = Ghost.spawn(level, spawn, id, at.subtract(spawn).toVector3f(), rotation, scale);
			ghosts.add(ghost);
			return ghost;
		}

		Ghost add(String id, Vec3 at, Quaternionf rotation, float scale) {
			return add(id, at, rotation, new Vector3f(scale, scale, scale));
		}

		void place(Ghost ghost, Vec3 at, Quaternionf rotation, float scale) {
			ghost.move(at.subtract(spawn).toVector3f(), rotation, new Vector3f(scale, scale, scale), 2);
		}

		/** 팀원(아군 공격이 꺼진 팀)과 갑옷 거치대, 관전자·크리에이티브는 맞지도 밀리지도 않습니다. */
		boolean enemy(LivingEntity e) {
			if (e == owner || !e.isAlive() || e.isSpectator() || e instanceof ArmorStand
				|| e instanceof Player p && p.isCreative())
				return false;
			return !owner.isAlliedTo(e) || owner.getTeam() == null || owner.getTeam().isAllowFriendlyFire();
		}

		/** 벽 뒤의 대상은 맞지 않습니다. */
		boolean sees(LivingEntity target) {
			Vec3 from = owner.getEyePosition();
			return open(from, target.getBoundingBox().getCenter()) || open(from, target.getEyePosition());
		}

		private boolean open(Vec3 from, Vec3 to) {
			return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner))
				.getType() == HitResult.Type.MISS;
		}

		void strike(AABB area, Consumer<LivingEntity> action) {
			level.getEntitiesOfClass(LivingEntity.class, area, this::enemy).forEach(action);
		}

		boolean hurt(LivingEntity target, double amount) {
			target.invulnerableTime = 0;
			if (amount <= 0 || !target.hurt(level.damageSources().playerAttack(owner), (float) amount))
				return false;
			if (owner instanceof ServerPlayer server && server.connection != null) // 쏜 사람만 듣는 적중음
				server.playNotifySound(SoundEvents.ARROW_HIT_PLAYER, SoundSource.PLAYERS, 0.5f, 1.2f);
			return true;
		}

		/** 여러 번 맞히는 스킬: 한 번 쓸 때 한 대상에게 정해진 횟수까지만. */
		boolean count(LivingEntity target, int max) {
			return hits.merge(target.getUUID(), 1, Integer::sum) <= max;
		}

		void push(LivingEntity target, Vec3 motion) {
			double keep = 1 - Math.min(1, target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			target.setDeltaMovement(target.getDeltaMovement().add(motion.scale(keep)));
			target.hurtMarked = true;
		}

		void place(Ghost ghost, Vec3 at, Quaternionf rotation, Vector3f scale, int ticks) {
			ghost.move(at.subtract(spawn).toVector3f(), rotation, scale, ticks);
		}

		/** 블록에 막히는 지점(없으면 to). */
		Vec3 wall(Vec3 from, Vec3 to) {
			return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner)).getLocation();
		}

		/** 속도를 그대로 정합니다(끌기·나르기). 넉백 저항만큼은 덜 끌립니다. */
		void drag(LivingEntity target, Vec3 motion) {
			double keep = 1 - Math.min(1, target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			Vec3 now = target.getDeltaMovement();
			target.setDeltaMovement(now.add(motion.subtract(now).scale(keep)));
			target.hurtMarked = true;
		}

		/** 조준한 곳 아래의 지면. */
		Vec3 ground(double range) {
			Vec3 point = owner.pick(range, 1f, false).getLocation().subtract(owner.getLookAngle().scale(0.05));
			BlockPos pos = BlockPos.containing(point);
			for (int i = 0; i < 12 && level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty(); i++)
				pos = pos.below();
			for (int i = 0; i < 4 && !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty(); i++)
				pos = pos.above();
			return Vec3.atBottomCenterOf(pos);
		}

		/** 아이템 모델의 pixel(16분의 1 칸) 지점이 at에 오도록 놓을 자리와 회전. */
		void part(Ghost ghost, Vec3 at, Quaternionf facing, Vector3f scale, float px, float py, float pz, int ticks) {
			Quaternionf q = flipped(facing);
			Vector3f off = new Vector3f(px / 16 - 0.5f, py / 16 - 0.5f, pz / 16 - 0.5f).mul(scale).rotate(facing);
			place(ghost, at.subtract(off.x, off.y, off.z), q, scale, ticks);
		}

		void sound(Vec3 at, SoundEvent event, float volume, float pitch) {
			level.playSound(null, at.x, at.y, at.z, event, SoundSource.PLAYERS, volume, pitch);
		}
	}

	/** +z(남쪽)를 보는 모델을 d 방향으로 돌립니다(기울기 포함, 옆구르기 없음). */
	private static Quaternionf aim(Vec3 d) {
		Vec3 n = d.normalize();
		return new Quaternionf().rotationY((float) Math.atan2(n.x, n.z)).rotateX((float) -Math.asin(n.y));
	}

	/** 아이템 모델은 반 바퀴 돌아간 채 그려지므로 반 바퀴를 더해 줍니다. */
	private static Quaternionf flipped(Quaternionf facing) {
		return new Quaternionf(facing).rotateY((float) Math.PI);
	}

	private static Vector3f size(double x, double y, double z) {
		return new Vector3f((float) x, (float) y, (float) z);
	}

	/** 늘어나는 집게: X자 살이 펼쳐지며 뻗습니다. 적을 잡으면 끌어오고, 벽을 잡으면 내가 끌려갑니다. */
	private static final class Grip extends Run {
		private static final int LINKS = 26, OUT = 5, BACK = 8;
		private static final float S = 0.75f;
		private static final double LINK = S * 11 / 16.0;
		private final Ghost base, hand;
		private final Ghost[] bars = new Ghost[LINKS * 2];
		private final Vec3 direction, anchor;
		private final LivingEntity caught;
		private final double reach;
		private final boolean grapple;

		Grip(Player owner, ServerLevel level) {
			super(owner, level);
			this.direction = owner.getLookAngle();
			Vec3 eye = owner.getEyePosition();
			int range = ForemanConfig.GRIP_RANGE.get();
			Vec3 wall = wall(eye, eye.add(direction.scale(range)));
			this.caught = level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, wall).inflate(1), this::enemy).stream()
				.filter(e -> e.getBoundingBox().inflate(0.45).clip(eye, wall).isPresent())
				.min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(eye))).orElse(null);
			this.anchor = caught != null ? caught.getBoundingBox().getCenter() : wall;
			this.reach = Math.max(1, anchor.distanceTo(start()) - (caught != null ? 0.3 : 0.2));
			this.grapple = caught == null && wall.distanceTo(eye) < range - 0.05;
			Vec3 from = start();
			base = add(GRIP, from, flipped(aim(direction)), 0.7f);
			for (int i = 0; i < bars.length; i++)
				bars[i] = add(BAR, from, flipped(aim(direction)), size(0.01, 0.01, 0.01));
			hand = add(HAND, from, flipped(aim(direction)), 0.7f);
			sound(from, SoundEvents.PISTON_EXTEND, 1.1f, 1.8f);
		}

		private Vec3 start() {
			Vec3 right = direction.cross(new Vec3(0, 1, 0)).normalize();
			return owner.getEyePosition().add(direction.scale(1.1)).add(right.scale(0.55)).add(0, -0.65, 0);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > OUT + BACK)
				return false;
			Vec3 from = start();
			Vec3 tip = caught != null && caught.isAlive() && age > OUT ? caught.getBoundingBox().getCenter()
				: grapple || age <= OUT ? anchor : from.add(direction.scale(reach * (1 - (age - OUT) / (double) BACK)));
			Vec3 line = tip.subtract(from);
			double length = Math.max(0.5, Math.min(LINKS * LINK, line.length()) * (age <= OUT ? age / (double) OUT : 1));
			Vec3 d = line.normalize();
			Quaternionf q = aim(d);
			part(base, from, q, size(0.7, 0.7, 0.7), 8, 8, 8, 1);
			double open = Math.acos(Math.min(1, length / (LINKS * LINK))); // 펼칠수록 살이 눕습니다
			for (int i = 0; i < LINKS; i++) {
				Vec3 middle = from.add(d.scale((i + 0.5) * length / LINKS));
				for (int k = 0; k < 2; k++) {
					Quaternionf tilt = new Quaternionf(q).rotateX((float) (Math.PI / 2 + (k == 0 ? open : -open)));
					part(bars[i * 2 + k], middle, tilt, size(S, S, S), 8, 5.5f, 0, 1);
				}
			}
			part(hand, from.add(d.scale(length)), q, size(0.7, 0.7, 0.7), 8, 8, 14, 1);
			if (age == OUT) {
				if (caught != null && caught.isAlive()) {
					hurt(caught, ForemanConfig.DAMAGE.get(Skill.GRIP).get());
					sound(tip, SoundEvents.CHAIN_PLACE, 1.4f, 0.8f);
				}
				if (caught != null || grapple)
					Fx.burst(level, Registrations.CHIP.get(), tip, 10, 0.2, 0.15);
			}
			if (age >= OUT && caught != null && caught.isAlive()) {
				Vec3 back = owner.position().add(flat(owner).scale(1.8)).subtract(caught.position());
				if (back.horizontalDistance() > 0.6)
					drag(caught, back.scale(Math.min(0.35, 1.4 / back.length())).add(0, 0.08, 0));
			}
			if (age >= OUT && grapple) {
				Vec3 to = anchor.subtract(owner.getEyePosition());
				if (to.length() > 1.5) {
					owner.setDeltaMovement(to.normalize().scale(1.1).add(0, 0.1, 0));
					owner.hurtMarked = true;
				}
				owner.fallDistance = 0;
			}
			if (age == OUT + 1)
				sound(from, SoundEvents.PISTON_CONTRACT, 1f, 1.8f);
			return true;
		}
	}

	/** 조준한 곳 위에 커다란 프레스가 나타나 0.7초 뒤 내려찍습니다. 바닥의 먼지 고리가 경고입니다. */
	private static final class Press extends Run {
		private static final int WARN = 14, FALL = 4, HOLD = 10, RISE = 10;
		private static final double RADIUS = 2.5, TOP = 5, S = 3;
		private final Vec3 ground;
		private final Ghost press;
		private final Quaternionf facing;

		Press(Player owner, ServerLevel level) {
			super(owner, level);
			this.ground = ground(16);
			this.facing = aim(flat(owner));
			press = add(PRESS, ground.add(0, TOP, 0), flipped(facing), 0.1f);
			sound(ground, SoundEvents.PISTON_EXTEND, 1.6f, 0.6f);
		}

		private void at(double height, double scale, int ticks) {
			part(press, ground.add(0, height, 0), facing, size(scale, scale, scale), 8, 0, 8, ticks);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > WARN + FALL + HOLD + RISE)
				return false;
			if (age <= WARN) {
				at(TOP, S * Math.min(1, age / 4.0), 2);
				if (age % 2 == 0)
					for (int i = 0; i < 20; i++) {
						double a = i * Math.PI / 10 + age * 0.1;
						Fx.burst(level, Registrations.CHIP.get(), ground.add(Math.cos(a) * RADIUS, 0.1, Math.sin(a) * RADIUS), 1, 0, 0);
					}
			} else if (age <= WARN + FALL) {
				double t = (age - WARN) / (double) FALL;
				at(TOP * (1 - t * t), S, 1);
				if (age == WARN + FALL)
					slam();
			} else if (age > WARN + FALL + HOLD)
				at(TOP * (age - WARN - FALL - HOLD) / (double) RISE, S, 2);
			return true;
		}

		private void slam() {
			sound(ground, SoundEvents.ANVIL_LAND, 1.4f, 0.6f);
			sound(ground, SoundEvents.GENERIC_EXPLODE, 0.9f, 1.4f);
			for (int i = 0; i < 24; i++) {
				double a = i * Math.PI / 12;
				level.sendParticles(Registrations.DUST.get(), ground.x + Math.cos(a) * 1.4, ground.y + 0.2,
					ground.z + Math.sin(a) * 1.4, 0, Math.cos(a) * 0.3, 0.02, Math.sin(a) * 0.3, 1);
			}
			Fx.burst(level, Registrations.CHIP.get(), ground.add(0, 0.3, 0), 30, 1.2, 0.3);
			Vec3 above = ground.add(0, 1, 0);
			strike(new AABB(ground, ground).inflate(RADIUS, 2, RADIUS), target -> {
				Vec3 away = target.position().subtract(ground);
				Vec3 middle = target.getBoundingBox().getCenter();
				if (away.horizontalDistance() > RADIUS || wall(above, middle).distanceToSqr(middle) > 0.01)
					return;
				hurt(target, ForemanConfig.DAMAGE.get(Skill.PRESS).get());
				squash(target);
			});
		}

		private void squash(LivingEntity target) {
			int ticks = ForemanConfig.PRESS_STUN.get() * 20;
			if (ticks <= 0 || !target.isAlive())
				return;
			target.addEffect(new MobEffectInstance(Registrations.SQUASHED.get(), ticks, 0, false, false, true), owner);
			target.setDeltaMovement(0, Math.min(0, target.getDeltaMovement().y), 0);
			target.hurtMarked = true;
			if (target instanceof ServerPlayer victim && victim.connection != null)
				victim.displayClientMessage(Component.translatable("foreman.squashed").withStyle(ChatFormatting.GOLD), true);
		}
	}

	/** 발밑에서 바라보는 쪽으로 벨트를 깝니다. 적은 실려 가고(웅크려서 쓰면 내 쪽으로), 아군은 빨라집니다. */
	private static final class Belt extends Run {
		private final Vec3 origin, forward, side, flow;
		private final int length, life = ForemanConfig.BELT_SECONDS.get() * 20;
		private final Ghost[] pieces;
		private final Quaternionf facing;

		Belt(Player owner, ServerLevel level) {
			super(owner, level);
			this.forward = Vec3.directionFromRotation(0, owner.getDirection().toYRot());
			this.side = new Vec3(-forward.z, 0, forward.x);
			this.flow = owner.isShiftKeyDown() ? forward.scale(-1) : forward;
			this.origin = owner.position().add(forward.scale(1));
			Vec3 knee = origin.add(0, 0.5, 0);
			double open = wall(knee, knee.add(forward.scale(ForemanConfig.BELT_LENGTH.get()))).distanceTo(knee);
			this.length = Math.max(2, (int) Math.round(open));
			this.facing = aim(forward);
			pieces = new Ghost[length];
			for (int i = 0; i < length; i++)
				pieces[i] = add(i == 0 ? BELT_START : i == length - 1 ? BELT_END : BELT, origin, flipped(facing), 0.01f);
			sound(origin, SoundEvents.CHAIN_PLACE, 1.4f, 0.7f);
		}

		@Override
		boolean step() {
			if (++age > life || !owner.isAlive())
				return false;
			if (age <= length + 2) // 하나씩 깔립니다
				for (int i = 0; i < Math.min(length, age); i++)
					part(pieces[i], origin.add(forward.scale(i + 0.5)).add(0, 0.14, 0), facing, size(1, 1, 1), 8, 11.5f, 8, 2);
			if (age % 2 == 0)
				for (int i = 0; i < 3; i++) {
					Vec3 p = origin.add(forward.scale(level.random.nextDouble() * length))
						.add(side.scale((level.random.nextDouble() - 0.5) * 0.7)).add(0, 0.3, 0);
					level.sendParticles(Registrations.CHIP.get(), p.x, p.y, p.z, 0, flow.x * 0.25, 0, flow.z * 0.25, 1);
				}
			for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(origin, origin.add(forward.scale(length))).inflate(1, 1.2, 1), e -> e.isAlive() && !e.isSpectator())) {
				Vec3 rel = target.position().subtract(origin);
				double along = rel.dot(forward), across = Math.abs(rel.dot(side));
				if (along < -0.2 || along > length + 0.2 || across > 0.8 || rel.y < -0.6 || rel.y > 0.8)
					continue;
				if (enemy(target))
					drag(target, new Vec3(flow.x * 0.32, target.getDeltaMovement().y, flow.z * 0.32));
				else if (age % 5 == 0 && !(target instanceof ArmorStand))
					target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30, 1, false, false, true));
			}
			if (age % 8 == 0)
				sound(origin.add(forward.scale(length / 2.0)), SoundEvents.CHAIN_STEP, 1f, 0.7f);
			return true;
		}
	}

	/** 조준한 곳에 분쇄 바퀴 두 개. 주변의 적을 빨아들여 갈고, 납작해진 적은 더 아프게 갑니다. */
	private static final class Wheels extends Run {
		private static final int EVERY = 10, MAX_HITS = 6, RISE = 6;
		private static final double PULL = 5, BITE = 1.8, APART = 1.08;
		private final Vec3 ground, forward, side;
		private final Ghost left, right;
		private final int life = ForemanConfig.WHEEL_SECONDS.get() * 20;

		Wheels(Player owner, ServerLevel level) {
			super(owner, level);
			this.ground = ground(14);
			this.forward = flat(owner);
			this.side = new Vec3(-forward.z, 0, forward.x);
			left = add(WHEEL, ground, new Quaternionf(), 0.1f);
			right = add(WHEEL, ground, new Quaternionf(), 0.1f);
			sound(ground, SoundEvents.PISTON_EXTEND, 1.4f, 0.8f);
		}

		/** 바퀴의 축(모델의 y축)은 바라보는 방향, spin은 그 축 둘레. */
		private Quaternionf wheel(float spin) {
			return aim(forward).rotateX((float) (Math.PI / 2)).rotateY(spin);
		}

		@Override
		boolean step() {
			if (++age > life + RISE || !owner.isAlive())
				return false;
			double open = Math.min(1, Math.min(age, life + RISE - age) / (double) RISE);
			Vec3 centre = ground.add(0, 1.05 * open, 0);
			float scale = (float) Math.max(0.05, open);
			place(left, centre.add(side.scale(-APART)), wheel(age * 0.45f), size(scale, scale, scale), 2);
			place(right, centre.add(side.scale(APART)), wheel(-age * 0.45f), size(scale, scale, scale), 2);
			Fx.burst(level, Registrations.CHIP.get(), centre, 4, 0.2, 0.2);
			if (age % 2 == 0) // 빨려 드는 먼지
				for (int i = 0; i < 4; i++) {
					double a = level.random.nextDouble() * Math.PI * 2;
					Vec3 p = ground.add(Math.cos(a) * 3.5, 0.3, Math.sin(a) * 3.5);
					level.sendParticles(Registrations.DUST.get(), p.x, p.y, p.z, 0, -Math.cos(a) * 0.25, 0.01, -Math.sin(a) * 0.25, 1);
				}
			Vec3 eye = ground.add(0, 1, 0);
			strike(new AABB(ground, ground).inflate(PULL, 2.5, PULL), target -> {
				Vec3 to = ground.subtract(target.position()).multiply(1, 0, 1);
				double distance = to.length();
				Vec3 middle = target.getBoundingBox().getCenter();
				if (distance > PULL || wall(eye, middle).distanceToSqr(middle) > 0.01)
					return;
				if (distance > 0.3) // 가운데로 끌어당깁니다(달리면 빠져나갈 수 있는 세기)
					push(target, to.normalize().scale(Math.min(0.11, distance * 0.08)));
				if (distance <= BITE && age % EVERY == 0 && count(target, MAX_HITS)) {
					boolean flattened = isSquashed(target);
					hurt(target, ForemanConfig.DAMAGE.get(Skill.WHEELS).get()
						+ (flattened ? ForemanConfig.SQUASH_BONUS.get() : 0));
					Fx.burst(level, Registrations.CHIP.get(), middle, 12, 0.3, 0.2);
				}
			});
			if (age % 4 == 0)
				sound(centre, SoundEvents.GRINDSTONE_USE, 1.4f, 0.5f);
			return true;
		}
	}

	/** 발밑에 사출기를 놓고 앞으로 높이 튀어 나갑니다. 남은 사출기를 밟은 적은 공중으로 날아갑니다(낙하 피해). */
	private static final class Ejector extends Run {
		private static final int ARM = 10, SAFE = 100;
		private final Vec3 pad;
		private final Ghost plate;
		private final Quaternionf facing;
		private final int life = ForemanConfig.EJECTOR_SECONDS.get() * 20;
		private final Set<UUID> thrown = new HashSet<>();
		private boolean flying = true;
		private int pop;

		Ejector(Player owner, ServerLevel level) {
			super(owner, level);
			this.pad = owner.position();
			this.facing = aim(flat(owner));
			plate = add(PAD, pad, flipped(facing), 1f);
			part(plate, pad, facing, size(1.2, 1, 1.2), 8, 0, 8, 1);
			Vec3 forward = flat(owner);
			owner.setDeltaMovement(forward.x * 1.25, 1.0, forward.z * 1.25);
			owner.hurtMarked = true;
			Fx.burst(level, Registrations.DUST.get(), pad.add(0, 0.3, 0), 14, 0.5, 0.08);
			sound(pad, SoundEvents.PISTON_EXTEND, 1.5f, 1.3f);
		}

		@Override
		boolean step() {
			if (++age > Math.max(life, flying ? SAFE : 0) || !owner.isAlive())
				return false;
			if (flying) {
				owner.fallDistance = 0;
				if (age > ARM && owner.onGround() || age >= SAFE)
					flying = false;
			}
			if (age > life) {
				ghosts.forEach(Ghost::remove);
				ghosts.clear();
				return true;
			}
			if (pop > 0 && --pop == 0)
				part(plate, pad, facing, size(1.2, 1, 1.2), 8, 0, 8, 3);
			if (age % 20 == 0)
				Fx.burst(level, Registrations.STAR.get(), pad.add(0, 0.9, 0), 1, 0.2, 0);
			if (age <= ARM)
				return true;
			strike(new AABB(pad.add(-0.8, -0.2, -0.8), pad.add(0.8, 1.0, 0.8)), target -> {
				if (!thrown.add(target.getUUID()))
					return;
				hurt(target, ForemanConfig.DAMAGE.get(Skill.EJECTOR).get());
				drag(target, new Vec3(0, 1.35, 0));
				pop = 6;
				part(plate, pad, facing, size(1.2, 1.9, 1.2), 8, 0, 8, 1);
				Fx.burst(level, Registrations.DUST.get(), pad.add(0, 0.4, 0), 16, 0.5, 0.1);
				sound(pad, SoundEvents.PISTON_EXTEND, 1.6f, 1.6f);
			});
			return true;
		}
	}
}
