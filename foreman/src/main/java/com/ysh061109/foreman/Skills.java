package com.ysh061109.foreman;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.level.material.PushReaction;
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
 * "압착기로 납작하게 → 분쇄 휠"가 연계입니다.
 */
public final class Skills {
	private static final String WHEEL = "create:crushing_wheel", HEAD = "foreman:press_head", LID = "foreman:ejector_lid";
	/** 화면에 보이는 회전 속도 128 RPM(틱당 38.4°). */
	private static final float RAD_PER_TICK = (float) Math.toRadians(128 * 0.3);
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

		int hits(LivingEntity target) {
			return hits.getOrDefault(target.getUUID(), 0);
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

	/** 연장 팔: X자 살이 펼쳐지며 뻗습니다. 적을 잡으면 끌어오고, 벽을 잡으면 내가 끌려갑니다. */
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

	/**
	 * Create의 압착기 그대로: 본체는 공중에 고정되고 머리만 본체 한 칸 길이만큼 내려옵니다(사이에 빈 칸 하나).
	 * 내려오는 곡선도 Create(PressingBehaviour)와 같고, 크기만 키웠습니다. 바닥의 먼지 테두리가 경고입니다.
	 */
	private static final class Press extends Run {
		private static final int WARN = 8, CYCLE = 24;
		private static final double S = 4, HALF = 2.0;
		private final Vec3 ground, forward, side;
		private final Ghost casing, shaft, head;
		private final Quaternionf facing;

		Press(Player owner, ServerLevel level) {
			super(owner, level);
			this.ground = ground(16);
			this.forward = flat(owner);
			this.side = new Vec3(-forward.z, 0, forward.x);
			this.facing = aim(forward);
			casing = add("block:create:mechanical_press[facing=south]", ground.add(0, S * 1.5, 0), facing, 0.1f);
			shaft = add("block:create:shaft[axis=z]", ground.add(0, S * 1.5, 0), facing, 0.1f);
			head = add(HEAD, ground.add(0, S, 0), flipped(facing), 0.1f);
			sound(ground, SoundEvents.PISTON_EXTEND, 1.6f, 0.6f);
		}

		/** Create의 getRenderedHeadOffset: 0(위) → 1(바닥). */
		private static double headOffset(int ticks) {
			if (ticks < CYCLE * 2 / 3)
				return Math.min(1, Math.max(0, Math.pow(ticks / (double) CYCLE * 2, 3)));
			return Math.min(1, Math.max(0, (CYCLE - ticks) / (double) CYCLE * 3));
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > WARN + CYCLE + 4)
				return false;
			int run = Math.max(0, Math.min(CYCLE, age - WARN));
			double scale = S * Math.min(1, age / 4.0);
			Vec3 middle = ground.add(0, S * 1.5, 0);
			place(casing, middle, facing, size(scale, scale, scale), 2);
			place(shaft, middle, new Quaternionf(facing).rotateZ(age * RAD_PER_TICK), size(scale, scale, scale), 2);
			part(head, ground.add(0, S * (1 - headOffset(run)), 0), facing, size(scale, scale, scale), 8, 0, 8, 1);
			if (age <= WARN + CYCLE / 2 && age % 2 == 0)
				for (int i = -4; i <= 4; i++) {
					double t = i / 4.0 * HALF;
					for (Vec3 p : new Vec3[] { forward.scale(t).add(side.scale(HALF)), forward.scale(t).add(side.scale(-HALF)),
						side.scale(t).add(forward.scale(HALF)), side.scale(t).add(forward.scale(-HALF)) })
						Fx.burst(level, Registrations.CHIP.get(), ground.add(p).add(0, 0.1, 0), 1, 0, 0);
				}
			if (run == CYCLE / 2)
				slam();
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
			strike(new AABB(ground, ground).inflate(HALF + 1, 2, HALF + 1), target -> {
				Vec3 away = target.position().subtract(ground);
				Vec3 middle = target.getBoundingBox().getCenter();
				double reach = HALF + target.getBbWidth() / 2;
				if (Math.abs(away.dot(forward)) > reach || Math.abs(away.dot(side)) > reach
					|| wall(above, middle).distanceToSqr(middle) > 0.01)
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

	/**
	 * 발밑에서 바라보는 쪽으로 벨트를 깝니다. 움직임은 Create의 BeltMovementHandler를 따릅니다: 속도는 RPM/480칸/틱,
	 * 속도를 덮어쓰지 않고 위치를 밀어 주므로 거슬러 걸을 수 있고, 가만히 있으면 가운데로 모이며, 몹은 느려지고,
	 * 앞이 막히면 줄지어 섭니다. 적·아군을 가리지 않고 실어 나릅니다. 웅크려서 쓰면 반대로 돕니다.
	 */
	private static final class Belt extends Run {
		private static final double HALF_WIDTH = 0.75, HEIGHT = 0.14;
		private final Vec3 origin, forward, side, flow;
		private final int length, life = ForemanConfig.BELT_SECONDS.get() * 20;
		private final double speed = ForemanConfig.BELT_RPM.get() / 480.0;
		private final boolean reverse;
		private final Ghost start, end;
		private final Ghost[] moving;
		private final Quaternionf facing;
		private double phase;

		Belt(Player owner, ServerLevel level) {
			super(owner, level);
			this.forward = Vec3.directionFromRotation(0, owner.getDirection().toYRot());
			this.side = new Vec3(-forward.z, 0, forward.x);
			this.reverse = owner.isShiftKeyDown();
			this.flow = reverse ? forward.scale(-1) : forward;
			this.origin = owner.position().add(forward.scale(1));
			Vec3 knee = origin.add(0, 0.5, 0);
			double open = wall(knee, knee.add(forward.scale(ForemanConfig.BELT_LENGTH.get()))).distanceTo(knee);
			this.length = Math.max(2, (int) Math.round(open));
			this.facing = aim(forward);
			start = add(BELT_START, origin, flipped(facing), 0.01f);
			end = add(BELT_END, origin, flipped(facing), 0.01f);
			moving = new Ghost[length - 1];
			for (int i = 0; i < moving.length; i++)
				moving[i] = add(BELT, origin, flipped(facing), 0.01f);
			sound(origin, SoundEvents.CHAIN_PLACE, 1.4f, 0.7f);
		}

		private void piece(Ghost ghost, double along, double height, boolean laid, int ticks) {
			double s = laid ? 1 : 0.01;
			part(ghost, origin.add(forward.scale(along + 0.5)).add(0, height, 0), facing, size(s, s, s), 8, 11.5f, 8, ticks);
		}

		/** 가운데 칸들을 흐르는 방향으로 밀었다가 한 칸이 차면 되감아, 벨트가 도는 것처럼 보이게 합니다. */
		private void scroll() {
			double travelled = age * speed * (reverse ? -1 : 1), next = travelled - Math.floor(travelled);
			boolean wrapped = reverse ? next > phase : next < phase;
			phase = next;
			for (int i = 0; i < moving.length; i++)
				piece(moving[i], i + phase, HEIGHT - 0.004, age > i, wrapped ? 0 : 1);
		}

		@Override
		boolean step() {
			if (++age > life || !owner.isAlive())
				return false;
			if (age <= length + 2) { // 하나씩 깔립니다
				piece(start, 0, HEIGHT, true, 2);
				piece(end, length - 1, HEIGHT, age >= length, 2);
			}
			scroll();
			for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
				new AABB(origin, origin.add(forward.scale(length))).inflate(1, 1.2, 1),
				e -> e.isAlive() && !e.isSpectator() && !(e instanceof ArmorStand)
					&& !(e instanceof Player p && p.getAbilities().flying))) {
				Vec3 rel = target.position().subtract(origin);
				double along = rel.dot(forward), across = rel.dot(side);
				if (along < 0 || along > length || Math.abs(across) > HALF_WIDTH || rel.y < -0.3 || rel.y > 0.5)
					continue;
				transport(target, across);
			}
			if (age % 8 == 0)
				sound(origin.add(forward.scale(length / 2.0)), SoundEvents.CHAIN_STEP, 1f, 0.7f);
			return true;
		}

		private void transport(LivingEntity target, double across) {
			Vec3 movement = flow.scale(speed);
			Vec3 centering = side.scale(-across * Math.min(speed, 0.1) * 4);
			target.fallDistance = 0;
			if (target instanceof ServerPlayer player) { // 플레이어의 위치는 자기 클라이언트가 정합니다
				Network.belt(player, movement, centering);
				return;
			}
			target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 1, false, false));
			movement = movement.add(centering);
			AABB box = target.getBoundingBox();
			Vec3 ahead = movement.normalize().scale(0.5);
			AABB check = box.move(ahead).inflate(-Math.abs(ahead.x), 0, -Math.abs(ahead.z));
			if (!level.getEntities(target, check, e -> !(e instanceof HangingEntity) && !e.isSpectator()
				&& e.getPistonPushReaction() != PushReaction.IGNORE).isEmpty()) {
				target.setDeltaMovement(0, target.getDeltaMovement().y, 0);
				return;
			}
			float step = target.maxUpStep();
			target.setMaxUpStep(1);
			target.move(MoverType.SELF, movement);
			target.setMaxUpStep(step);
			target.setOnGround(true);
		}
	}

	/**
	 * Create처럼 휠 두 개를 사이에 한 칸을 두고 놓고(축 간격 2칸) 서로 반대로, 윗면이 가운데로 말려 들게 돌립니다.
	 * 주변의 적을 끌어당기고, 가운데 물린 적은 붙든 채 갑니다. 납작해진 적은 더 아프게 갑니다.
	 */
	private static final class Wheels extends Run {
		private static final int EVERY = 10, MAX_HITS = 4, RISE = 6;
		private static final double PULL = 5, BITE = 1.8, HOLD = 1.0, APART = 1.0;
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
			place(left, centre.add(side.scale(-APART)), wheel(age * RAD_PER_TICK), size(scale, scale, scale), 2);
			place(right, centre.add(side.scale(APART)), wheel(-age * RAD_PER_TICK), size(scale, scale, scale), 2);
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
				if (distance <= HOLD && hits(target) < MAX_HITS) // 물렸습니다: Create처럼 가운데에 붙듭니다
					drag(target, to.scale(0.5).add(0, Math.min(0, target.getDeltaMovement().y), 0));
				else if (distance > 0.3) // 가운데로 끌어당깁니다(달리면 빠져나갈 수 있는 세기)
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

	/**
	 * Create의 투척기 그대로: 올라선 것은 누구든 투척기가 보는 쪽으로 같은 포물선을 그리며 던져지고, 뚜껑이 젖혀졌다가
	 * 다시 장전됩니다. 웅크리면 발동하지 않습니다. 적은 던져질 때 피해를 입습니다.
	 */
	private static final class Ejector extends Run {
		private static final int ARM = 10, SAFE = 100, RELOAD = 20;
		private static final double S = 1.2;
		private final Vec3 pad, forward;
		private final Ghost base, lid;
		private final Quaternionf facing;
		private final int life = ForemanConfig.EJECTOR_SECONDS.get() * 20;
		private boolean flying = true;
		private int flew, fired = -RELOAD;

		Ejector(Player owner, ServerLevel level) {
			super(owner, level);
			this.pad = owner.position();
			this.forward = flat(owner);
			this.facing = aim(forward);
			base = add("block:create:weighted_ejector[facing=south]", pad.add(0, S / 2, 0), facing, (float) S);
			lid = add(LID, pad, flipped(facing), (float) S);
			lid(0, 1);
			launch(owner);
			Fx.burst(level, Registrations.DUST.get(), pad.add(0, 0.3, 0), 14, 0.5, 0.08);
			sound(pad, SoundEvents.PISTON_EXTEND, 1.5f, 1.3f);
		}

		/** Create의 applyLidAngle: 앞쪽 경첩(모델 픽셀 y 11.25, z 0.75)을 축으로 뒤쪽이 들립니다. */
		private void lid(double degrees, int ticks) {
			Quaternionf model = flipped(facing);
			Vector3f hinge = new Vector3f(0, 11.25f / 16, 0.75f / 16 - 0.5f).mul((float) S).rotate(model);
			part(lid, pad.add(hinge.x, hinge.y, hinge.z), model.rotateX((float) Math.toRadians(-degrees)),
				size(S, S, S), 8, 11.25f, 0.75f, ticks);
		}

		private void launch(LivingEntity target) {
			target.setDeltaMovement(forward.x * 1.25, 1.0, forward.z * 1.25);
			target.setOnGround(false);
			target.hurtMarked = true;
		}

		@Override
		boolean step() {
			if (++age > Math.max(life, flying ? flew + SAFE : 0) || !owner.isAlive())
				return false;
			if (flying) {
				owner.fallDistance = 0;
				if (age - flew > ARM && owner.onGround() || age - flew >= SAFE)
					flying = false;
			}
			if (age > life) {
				ghosts.forEach(Ghost::remove);
				ghosts.clear();
				return true;
			}
			if (age - fired == 4)
				lid(0, 10);
			if (age % 20 == 0)
				Fx.burst(level, Registrations.STAR.get(), pad.add(0, 0.9, 0), 1, 0.2, 0);
			if (age <= ARM || age - fired < RELOAD)
				return true;
			List<LivingEntity> riders = level.getEntitiesOfClass(LivingEntity.class,
				new AABB(pad.add(-0.6, -0.2, -0.6), pad.add(0.6, 1.0, 0.6)),
				e -> e.isAlive() && !e.isSpectator() && !(e instanceof ArmorStand) && !e.isShiftKeyDown());
			if (riders.isEmpty())
				return true;
			fired = age;
			for (LivingEntity rider : riders) {
				if (enemy(rider) && count(rider, 1))
					hurt(rider, ForemanConfig.DAMAGE.get(Skill.EJECTOR).get());
				if (!(rider instanceof Player))
					rider.setPos(pad.x, rider.getY() + 0.1, pad.z);
				launch(rider);
				if (rider == owner) {
					flying = true;
					flew = age;
				}
			}
			lid(70, 2);
			Fx.burst(level, Registrations.DUST.get(), pad.add(0, 0.4, 0), 16, 0.5, 0.1);
			sound(pad, SoundEvents.PISTON_EXTEND, 1.6f, 1.6f);
			return true;
		}
	}
}
