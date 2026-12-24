package com.ysh061109.plumber;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.ysh061109.plumber.net.Network;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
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
 * Create의 펌프·파이프·블레이즈 버너·유체 탱크를 공격 기술로 바꾼 것입니다. 장치는 모두 Create의 모델입니다.
 * 열린 파이프 끝에서 물은 불을 끄고 용암은 불을 붙이는 Create의 동작을 그대로 따르고, 여기에
 * "물에 젖은 적에게 불이 닿으면 증기 폭발"을 더했습니다.
 */
public final class Skills {
	/* 파이프·펌프의 블록 모델은 가운데 조각뿐이라(이음새는 블록 엔티티가 그림) 양끝까지 있는 아이템 모델을 씁니다. */
	private static final String PUMP = "create:mechanical_pump";
	private static final String PIPE = "create:fluid_pipe";
	private static final String TANK = "block:create:fluid_tank[bottom=true,shape=window,top=true]";
	private static final String BURNER = "block:create:blaze_burner[blaze=kindled]";
	private static final String WATER = "plumber:water_blob", LAVA = "plumber:lava_blob";
	private static final String HEAD = "plumber:blaze_head", RODS = "plumber:blaze_rods";

	private static final List<Run> ACTIVE = new ArrayList<>();
	private static final Map<UUID, Map<Skill, Long>> READY = new HashMap<>();
	private static final Map<UUID, Burn> BURNS = new HashMap<>();

	private record Burn(LivingEntity target, Player owner, long until) {}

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
			player.displayClientMessage(Component.translatable("plumber.cooldown", Component.translatable(skill.key()),
				(left + 19) / 20).withStyle(ChatFormatting.RED), true);
			return false;
		}
		int ticks = PlumberConfig.COOLDOWN.get(skill).get() * 20;
		ready.put(skill, now + ticks);
		if (player instanceof ServerPlayer server)
			Network.cooldown(server, skill, ticks, switch (skill) {
				case HOSE -> PlumberConfig.HOSE_TICKS.get();
				case LAVA -> PlumberConfig.LAVA_TICKS.get();
				default -> 0;
			});
		ACTIVE.add(switch (skill) {
			case HOSE -> new Hose(player, level);
			case LEAP -> new Leap(player, level);
			case LAVA -> new LavaJet(player, level);
			case TURRET -> new Turret(player, level);
			case TANK -> new Tank(player, level);
		});
		return true;
	}

	@SubscribeEvent
	public static void onServerTick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		tickBurns();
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
		BURNS.clear();
	}

	public static boolean isWet(LivingEntity e) {
		return e.hasEffect(Registrations.SOAKED.get());
	}

	public static boolean isBurning(LivingEntity e) {
		return BURNS.containsKey(e.getUUID());
	}

	/** 물에 젖으면 불이 꺼지고 6초 동안 '젖음' 효과(느려지고 물방울이 떨어짐)가 붙습니다. */
	public static void soak(LivingEntity e) {
		e.clearFire();
		BURNS.remove(e.getUUID());
		boolean fresh = !isWet(e);
		e.addEffect(new MobEffectInstance(Registrations.SOAKED.get(), 120, 0, false, false, true));
		if (!fresh || !(e.level() instanceof ServerLevel level))
			return;
		Fx.burst(level, Registrations.DRIP.get(), e.position().add(0, e.getBbHeight() * 0.45, 0), 14, 0.3, 0.05);
		level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.6f, 1.5f);
		if (e instanceof ServerPlayer victim && victim.connection != null)
			victim.displayClientMessage(Component.translatable("plumber.soaked").withStyle(ChatFormatting.AQUA), true);
	}

	private static void tickBurns() {
		for (Iterator<Burn> it = BURNS.values().iterator(); it.hasNext();) {
			Burn burn = it.next();
			LivingEntity target = burn.target();
			if (!(target.level() instanceof ServerLevel level) || !target.isAlive() || target.isInWater()
				|| level.getGameTime() > burn.until()) {
				it.remove();
				continue;
			}
			Fx.burst(level, Registrations.FLAME.get(), target.getBoundingBox().getCenter(), 2, 0.25, 0.01);
			if ((burn.until() - level.getGameTime()) % 20 == 0) {
				target.invulnerableTime = 0; // 화상은 넉백 없이 들어갑니다
				target.hurt(level.damageSources().indirectMagic(burn.owner(), burn.owner()), 1);
			}
		}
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

		/** 불 공격. 젖은 대상은 증기 폭발(추가 피해, 물기는 사라짐), 아니면 화상. */
		void scald(LivingEntity target, double amount) {
			Vec3 at = target.getBoundingBox().getCenter();
			if (isWet(target)) {
				if (!hurt(target, amount + PlumberConfig.STEAM_BONUS.get()))
					return;
				target.removeEffect(Registrations.SOAKED.get());
				Fx.burst(level, Registrations.STEAM.get(), at, 30, 0.45, 0.14);
				Fx.burst(level, Registrations.DRIP.get(), at, 24, 0.4, 0.3);
				for (int i = 0; i < 24; i++) { // 둥글게 퍼지는 증기 고리
					double a = i * Math.PI / 12;
					spray(Registrations.STEAM.get(), at, new Vec3(Math.cos(a) * 0.35, 0.02, Math.sin(a) * 0.35));
				}
				sound(at, SoundEvents.GENERIC_EXPLODE, 0.8f, 1.7f);
				sound(at, SoundEvents.LAVA_EXTINGUISH, 1.6f, 0.8f);
				sound(at, SoundEvents.FIRE_EXTINGUISH, 1.4f, 0.7f);
				owner.displayClientMessage(Component.translatable("plumber.steam").withStyle(ChatFormatting.AQUA), true);
				return;
			}
			Fx.burst(level, Registrations.FLAME.get(), at, 8, 0.3, 0.08);
			if (hurt(target, amount) && !target.fireImmune() && PlumberConfig.BURN_SECONDS.get() > 0)
				BURNS.put(target.getUUID(), new Burn(target, owner, level.getGameTime() + PlumberConfig.BURN_SECONDS.get() * 20));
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

		/** Create의 열린 파이프처럼 물이 닿은 불 블록은 꺼집니다. */
		void douse(Vec3 at) {
			BlockPos pos = BlockPos.containing(at);
			if (level.getBlockState(pos).is(BlockTags.FIRE) && level.mayInteract(owner, pos))
				level.removeBlock(pos, false);
		}

		/** 눈에서 바라보는 쪽 조금 앞, 오른쪽 아래: 손에 든 노즐 자리. */
		Vec3 nozzle(Vec3 look) {
			Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
			return owner.getEyePosition().add(look.scale(1.5)).add(right.scale(0.45)).add(0, -0.5, 0);
		}

		void spray(net.minecraft.core.particles.ParticleOptions particle, Vec3 at, Vec3 velocity) {
			level.sendParticles(particle, at.x, at.y, at.z, 0, velocity.x, velocity.y, velocity.z, 1);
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

	/** 펌프 아이템 모델은 x축으로 놓여 있어 반의 반 바퀴 더 돌립니다. */
	private static Quaternionf pumpAim(Vec3 d) {
		return aim(d).rotateY((float) (Math.PI / 2));
	}

	private static Vector3f size(double x, double y, double z) {
		return new Vector3f((float) x, (float) y, (float) z);
	}

	private static double segmentDistance(Vec3 p, Vec3 a, Vec3 b) {
		Vec3 ab = b.subtract(a);
		double t = ab.lengthSqr() < 1.0E-6 ? 0 : Math.max(0, Math.min(1, p.subtract(a).dot(ab) / ab.lengthSqr()));
		return p.distanceTo(a.add(ab.scale(t)));
	}

	/** 등에 멘 유체 탱크와 노즐까지 잇는 관. 탱크 속 유체는 뿜은 시간만큼 줄어듭니다. */
	private static final class Backpack {
		private static final float SCALE = 0.55f;
		private static final double WIDE = SCALE * 0.76, TALL = SCALE * 0.76;
		private final Run run;
		private final Ghost tank, fluid, feed;

		Backpack(Run run, String liquid) {
			this.run = run;
			Quaternionf q = aim(flat(run.owner));
			tank = run.add(TANK, back(), q, SCALE);
			fluid = run.add(liquid, inside(1), q, size(WIDE, TALL, WIDE));
			feed = run.add(PIPE, back(), aim(run.owner.getLookAngle()), size(0.01, 0.01, 0.01));
		}

		private Vec3 back() {
			return run.owner.position().add(flat(run.owner).scale(-0.45)).add(0, 1.0, 0);
		}

		/** 남은 양만큼의 유체 덩이 가운데(바닥에 붙어 있음). */
		private Vec3 inside(double level) {
			return back().add(0, -TALL / 2 + TALL * level / 2, 0);
		}

		void update(Vec3 look, Vec3 tip, double level) {
			Quaternionf q = aim(flat(run.owner));
			run.place(tank, back(), q, SCALE);
			run.place(fluid, inside(level), q, size(WIDE, Math.max(0.01, TALL * level), WIDE), 2);
			Vec3 line = tip.subtract(look.scale(1.1)).subtract(back());
			run.place(feed, back().add(line.scale(0.5)), aim(line), size(0.35, 0.35, line.length()), 2);
		}
	}

	/** 기계식 펌프 노즐에서 1.5초 동안 물줄기를 뿜습니다. 조준을 따라 움직이고, 밀어내고 적시며 불을 끕니다. */
	private static final class Hose extends Run {
		private static final int PARTS = 8, EVERY = 6, MAX_HITS = 4;
		private final int ticks = PlumberConfig.HOSE_TICKS.get();
		private final Backpack pack;
		private final Ghost pump, pipe;
		private final Ghost[] stream = new Ghost[PARTS];

		Hose(Player owner, ServerLevel level) {
			super(owner, level);
			Vec3 look = owner.getLookAngle(), tip = nozzle(look);
			pump = add(PUMP, tip.subtract(look.scale(0.3)), pumpAim(look), 0.55f);
			pipe = add(PIPE, tip.subtract(look.scale(0.85)), aim(look), 0.55f);
			pack = new Backpack(this, WATER);
			for (int i = 0; i < PARTS; i++)
				stream[i] = add(WATER, tip, aim(look), size(0.01, 0.01, 0.01));
			sound(tip, SoundEvents.BUCKET_EMPTY, 1.2f, 0.8f);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > ticks)
				return false;
			Vec3 look = owner.getLookAngle(), tip = nozzle(look);
			Vec3 end = wall(tip, tip.add(look.scale(PlumberConfig.HOSE_RANGE.get())));
			double length = Math.min(end.distanceTo(tip), age * 3.0); // 처음에는 앞으로 뻗어 나갑니다
			Quaternionf q = aim(look);
			place(pump, tip.subtract(look.scale(0.3)), pumpAim(look), 0.55f);
			place(pipe, tip.subtract(look.scale(0.85)), q, 0.55f);
			pack.update(look, tip, 1 - age / (double) ticks);
			double part = length / PARTS;
			for (int i = 0; i < PARTS; i++) { // 토막이 살짝 겹쳐 한 줄기로 보입니다
				double thick = 0.24 + 0.025 * i + 0.04 * Math.sin(age * 1.7 - i);
				place(stream[i], tip.add(look.scale((i + 0.5) * part)), q, size(thick, thick, part * 1.08), 1);
			}
			for (int i = 0; i < 4; i++)
				spray(Registrations.WATER.get(), tip.add(look.scale(level.random.nextDouble() * length)), look.scale(0.6));
			Vec3 hit = tip.add(look.scale(length));
			Fx.burst(level, Registrations.WATER.get(), hit, 10, 0.3, 0.2);
			douse(hit.subtract(look.scale(0.2)));
			owner.clearFire();
			Vec3 from = owner.getEyePosition();
			for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, hit).inflate(1.2),
				e -> e != owner && e.isAlive() && segmentDistance(e.getBoundingBox().getCenter(), from, hit) < 1.1)) {
				if (!sees(target))
					continue;
				target.clearFire(); // 물은 아군의 불도 꺼 줍니다
				BURNS.remove(target.getUUID());
				if (!enemy(target))
					continue;
				soak(target);
				push(target, new Vec3(look.x * 0.16, target.onGround() ? 0.08 : 0, look.z * 0.16));
				if (age % EVERY == 1 && count(target, MAX_HITS))
					hurt(target, PlumberConfig.DAMAGE.get(Skill.HOSE).get());
			}
			if (age % 4 == 0)
				sound(tip, SoundEvents.GENERIC_SWIM, 1f, 1.3f);
			return true;
		}
	}

	/** 펌프를 발밑으로 뿜어 앞으로 튀어 오릅니다. 착지까지 낙하 피해가 없고, 발밑의 적은 젖어 밀려납니다. */
	private static final class Leap extends Run {
		private static final int JET = 10, MAX = 80;
		private final Ghost pump, column;
		private final Vec3 start;

		Leap(Player owner, ServerLevel level) {
			super(owner, level);
			this.start = owner.position();
			Vec3 forward = flat(owner);
			owner.setDeltaMovement(forward.x * 1.1, 0.95, forward.z * 1.1);
			owner.hurtMarked = true;
			owner.clearFire();
			Quaternionf down = aim(new Vec3(0, -1, 0));
			pump = add(PUMP, start.add(0, 0.4, 0), pumpAim(new Vec3(0, -1, 0)), 0.6f);
			column = add(WATER, start.add(0, 0.2, 0), down, size(0.3, 0.3, 0.3));
			strike(new AABB(start, start).inflate(3, 2, 3), target -> {
				if (!sees(target))
					return;
				soak(target);
				Vec3 away = target.position().subtract(start).multiply(1, 0, 1).normalize();
				push(target, away.scale(0.7).add(0, 0.35, 0));
			});
			Fx.burst(level, Registrations.WATER.get(), start.add(0, 0.2, 0), 60, 0.8, 0.35);
			sound(start, SoundEvents.GENERIC_SPLASH, 1.4f, 1.1f);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > MAX || age > JET && owner.onGround())
				return false;
			owner.fallDistance = 0;
			if (age <= JET) {
				Vec3 feet = owner.position().add(0, -0.2, 0);
				double length = Math.max(0.3, feet.y - start.y);
				Quaternionf down = aim(new Vec3(0, -1, 0));
				place(pump, feet, pumpAim(new Vec3(0, -1, 0)), 0.6f);
				place(column, feet.add(0, -length / 2 - 0.2, 0), down, size(0.3, 0.3, length), 2);
				Fx.burst(level, Registrations.WATER.get(), feet.add(0, -0.4, 0), 8, 0.2, 0.15);
			} else if (age == JET + 1) {
				ghosts.forEach(Ghost::remove);
				ghosts.clear();
			}
			return true;
		}
	}

	/** 파이프 끝에서 2초 동안 용암을 부채꼴로 뿜습니다. */
	private static final class LavaJet extends Run {
		private static final int DROPS = 16, EVERY = 8, MAX_HITS = 3;
		private final int ticks = PlumberConfig.LAVA_TICKS.get();
		private final Backpack pack;
		private static final double CONE = 0.87;
		private final Ghost near, far;
		private final Ghost[] drops = new Ghost[DROPS];

		LavaJet(Player owner, ServerLevel level) {
			super(owner, level);
			Vec3 look = owner.getLookAngle(), tip = nozzle(look);
			near = add(PIPE, tip.subtract(look.scale(0.28)), aim(look), 0.55f);
			far = add(PIPE, tip.subtract(look.scale(0.83)), aim(look), 0.55f);
			pack = new Backpack(this, LAVA);
			for (int i = 0; i < DROPS; i++)
				drops[i] = add(LAVA, tip, aim(look), size(0.01, 0.01, 0.01));
			sound(tip, SoundEvents.BUCKET_EMPTY_LAVA, 1.3f, 0.8f);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > ticks)
				return false;
			Vec3 look = owner.getLookAngle(), tip = nozzle(look), from = owner.getEyePosition();
			int range = PlumberConfig.LAVA_RANGE.get();
			double reach = wall(tip, tip.add(look.scale(range))).distanceTo(tip);
			Quaternionf q = aim(look);
			place(near, tip.subtract(look.scale(0.28)), q, 0.55f);
			place(far, tip.subtract(look.scale(0.83)), q, 0.55f);
			pack.update(look, tip, 1 - age / (double) ticks);
			Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(look);
			for (int i = 0; i < DROPS; i++) {
				double before = ((age - 1) * 0.9 + i * range / (double) DROPS) % range;
				double d = (age * 0.9 + i * range / (double) DROPS) % range;
				double wide = d * 0.22;
				Vec3 at = tip.add(look.scale(d)).add(right.scale(Math.sin(i * 2.4 + age * 0.3) * wide))
					.add(up.scale(Math.cos(i * 1.7) * wide * 0.5));
				double s = d > reach ? 0.01 : 0.16 + d * 0.035;
				place(drops[i], at, new Quaternionf(q).rotateZ(i + age * 0.4f), size(s, s, s), d < before ? 0 : 1);
			}
			for (int i = 0; i < 5; i++)
				spray(Registrations.FLAME.get(), tip, look.add((level.random.nextDouble() - 0.5) * 0.45,
					(level.random.nextDouble() - 0.5) * 0.3, (level.random.nextDouble() - 0.5) * 0.45).scale(reach / 11));
			if (age % EVERY == 2)
				strike(new AABB(from, from).inflate(range), target -> {
					Vec3 to = target.getBoundingBox().getCenter().subtract(from);
					if (to.length() > range + 0.5 || to.length() > 1.5 && to.normalize().dot(look) < CONE || !sees(target)
						|| !count(target, MAX_HITS))
						return;
					scald(target, PlumberConfig.DAMAGE.get(Skill.LAVA).get());
				});
			if (age % 6 == 0)
				sound(tip, SoundEvents.FIRE_AMBIENT, 1.5f, 0.8f);
			return true;
		}
	}

	/** 조준한 곳(최대 14칸)에 블레이즈 버너를 세웁니다. 1초마다 보이는 가장 가까운 적에게 불덩이를 쏩니다. */
	private static final class Turret extends Run {
		private static final int EVERY = 20, RANGE = 14, AIM = 14, FLIGHT = 14;
		private static final double SPEED = 1.1;
		private final Vec3 ground;
		private final Ghost burner, head, rods;
		private final List<Bolt> bolts = new ArrayList<>();
		private Vec3 facing;

		private static final class Bolt {
			Vec3 at, velocity;
			Ghost ghost;
			int age;
		}

		Turret(Player owner, ServerLevel level) {
			super(owner, level);
			this.ground = ground(owner);
			this.facing = flat(owner);
			burner = add(BURNER, ground.add(0, 0.5, 0), new Quaternionf(), 1f);
			head = add(HEAD, ground.add(0, 0.6, 0), aim(facing), 1f);
			rods = add(RODS, ground.add(0, 0.6, 0), new Quaternionf(), 1f);
			Fx.burst(level, Registrations.FLAME.get(), ground.add(0, 0.8, 0), 30, 0.5, 0.1);
			sound(ground, SoundEvents.BLAZE_AMBIENT, 1.4f, 1.0f);
		}

		private Vec3 ground(Player owner) {
			Vec3 point = owner.pick(AIM, 1f, false).getLocation().subtract(owner.getLookAngle().scale(0.05));
			BlockPos pos = BlockPos.containing(point);
			for (int i = 0; i < 12 && level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty(); i++)
				pos = pos.below();
			for (int i = 0; i < 4 && !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty(); i++)
				pos = pos.above();
			return Vec3.atBottomCenterOf(pos);
		}

		private Vec3 muzzle() {
			return ground.add(0, 1.1, 0);
		}

		@Override
		boolean step() {
			int life = PlumberConfig.TURRET_SECONDS.get() * 20;
			if (!owner.isAlive() || ++age > life + FLIGHT)
				return false;
			if (age <= life) {
				LivingEntity target = nearest();
				if (target != null)
					facing = target.getBoundingBox().getCenter().subtract(muzzle());
				double bob = 0.04 * Math.sin(age * 0.2);
				place(head, ground.add(0, 0.6 + bob, 0), aim(new Vec3(facing.x, 0, facing.z)), 1f);
				place(rods, ground.add(0, 0.6 - bob, 0), new Quaternionf().rotationY(age * 0.25f), 1f);
				if (age % 3 == 0)
					Fx.burst(level, Registrations.FLAME.get(), ground.add(0, 0.9, 0), 2, 0.25, 0.02);
				if (target != null && age % EVERY == 10)
					shoot(facing.normalize());
			} else if (age == life + 1) {
				burner.remove();
				head.remove();
				rods.remove();
				Fx.burst(level, Registrations.STEAM.get(), muzzle(), 16, 0.4, 0.05);
			}
			for (Iterator<Bolt> it = bolts.iterator(); it.hasNext();)
				if (!fly(it.next()))
					it.remove();
			return true;
		}

		private void shoot(Vec3 direction) {
			Bolt bolt = new Bolt();
			bolt.at = muzzle();
			bolt.velocity = direction.scale(SPEED);
			bolt.ghost = add(LAVA, bolt.at, aim(direction), size(0.3, 0.3, 0.5));
			bolts.add(bolt);
			sound(bolt.at, SoundEvents.BLAZE_SHOOT, 1f, 1.1f);
		}

		private boolean fly(Bolt bolt) {
			Vec3 from = bolt.at, to = from.add(bolt.velocity), stop = wall(from, to);
			LivingEntity struck = level.getEntitiesOfClass(LivingEntity.class, new AABB(from, stop).inflate(0.5), this::enemy)
				.stream().filter(e -> e.getBoundingBox().inflate(0.3).clip(from, stop).isPresent()
					|| e.getBoundingBox().inflate(0.3).contains(from)).findFirst().orElse(null);
			if (struck != null) {
				scald(struck, PlumberConfig.DAMAGE.get(Skill.TURRET).get());
				push(struck, bolt.velocity.multiply(0.15, 0, 0.15).add(0, 0.1, 0));
			}
			if (struck != null || stop.distanceToSqr(to) > 1.0E-4 || ++bolt.age >= FLIGHT) {
				Fx.burst(level, Registrations.FLAME.get(), stop, 12, 0.2, 0.1);
				bolt.ghost.remove();
				return false;
			}
			bolt.at = to;
			place(bolt.ghost, to, aim(bolt.velocity).rotateZ(bolt.age), size(0.3, 0.3, 0.5), 1);
			Fx.burst(level, Registrations.FLAME.get(), from, 3, 0.08, 0.01);
			return true;
		}

		private LivingEntity nearest() {
			Vec3 from = muzzle();
			return level.getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(RANGE), this::enemy).stream()
				.filter(e -> e.distanceToSqr(from) <= RANGE * RANGE
					&& wall(from, e.getBoundingBox().getCenter()).distanceToSqr(e.getBoundingBox().getCenter()) < 0.01)
				.min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(from))).orElse(null);
		}
	}

	/** 물이 든 유체 탱크를 던집니다. 부딪히면 터져 반경 4칸에 피해를 주고 흠뻑 적십니다. */
	private static final class Tank extends Run {
		private static final int FUSE = 40, BURST = 8, SHARDS = 14;
		private static final double RADIUS = 4, GRAVITY = 0.06;
		private final Ghost tank, water;
		private final Ghost[] shards = new Ghost[SHARDS];
		private Vec3 at, velocity, centre;
		private int burst;

		Tank(Player owner, ServerLevel level) {
			super(owner, level);
			this.at = owner.getEyePosition().add(0, -0.1, 0);
			this.velocity = owner.getLookAngle().scale(1.1).add(0, 0.2, 0);
			tank = add(TANK, at, new Quaternionf(), 0.6f);
			water = add(WATER, at, new Quaternionf(), size(0.34, 0.34, 0.34));
			sound(at, SoundEvents.PISTON_EXTEND, 1f, 1.8f);
		}

		@Override
		boolean step() {
			if (centre != null)
				return splash();
			if (++age > FUSE) {
				explode(at);
				return true;
			}
			velocity = velocity.add(0, -GRAVITY, 0);
			Vec3 from = at, to = at.add(velocity), stop = wall(from, to);
			LivingEntity struck = level.getEntitiesOfClass(LivingEntity.class, new AABB(from, stop).inflate(0.6), this::enemy)
				.stream().filter(e -> e.getBoundingBox().inflate(0.4).clip(from, stop).isPresent()).findFirst().orElse(null);
			if (struck != null) {
				explode(struck.getBoundingBox().getCenter().subtract(velocity.normalize().scale(0.6)));
				return true;
			}
			if (stop.distanceToSqr(to) > 1.0E-4) {
				explode(stop.subtract(velocity.normalize().scale(0.3)));
				return true;
			}
			at = to;
			Quaternionf spin = new Quaternionf().rotationXYZ(age * 0.45f, age * 0.3f, 0);
			place(tank, at, spin, 0.6f);
			place(water, at, spin, 0.34f);
			Fx.burst(level, Registrations.WATER.get(), from, 4, 0.15, 0.02);
			return true;
		}

		private void explode(Vec3 where) {
			centre = where;
			tank.remove();
			water.remove();
			for (int i = 0; i < SHARDS; i++)
				shards[i] = add(WATER, where, new Quaternionf(), size(0.4, 0.4, 0.4));
			Fx.burst(level, Registrations.WATER.get(), where, 90, 1.2, 0.45);
			Fx.burst(level, Registrations.STEAM.get(), where, 14, 1.0, 0.08);
			sound(where, SoundEvents.GENERIC_EXPLODE, 0.9f, 1.3f);
			sound(where, SoundEvents.GENERIC_SPLASH, 1.6f, 0.8f);
			for (int x = -3; x <= 3; x++)
				for (int y = -2; y <= 2; y++)
					for (int z = -3; z <= 3; z++)
						douse(where.add(x, y, z));
			for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(where, where).inflate(RADIUS),
				this::enemy)) {
				Vec3 middle = target.getBoundingBox().getCenter();
				if (middle.distanceTo(where) > RADIUS || wall(where, middle).distanceToSqr(middle) > 0.01)
					continue;
				hurt(target, PlumberConfig.DAMAGE.get(Skill.TANK).get());
				soak(target);
				push(target, middle.subtract(where).multiply(1, 0, 1).normalize().scale(0.6).add(0, 0.45, 0));
			}
		}

		/** 터진 물덩이가 사방으로 흩어집니다. */
		private boolean splash() {
			if (++burst > BURST)
				return false;
			for (int i = 0; i < SHARDS; i++) {
				double a = i * 2.39996, y = 1 - 2 * (i + 0.5) / SHARDS, r = Math.sqrt(1 - y * y);
				double d = burst * 0.45, s = 0.4 * (1 - burst / (double) (BURST + 1));
				place(shards[i], centre.add(Math.cos(a) * r * d, Math.max(-0.3, y * d * 0.6), Math.sin(a) * r * d),
					new Quaternionf().rotationXYZ(i, burst * 0.5f, 0), size(s, s, s), 1);
			}
			return true;
		}
	}
}
