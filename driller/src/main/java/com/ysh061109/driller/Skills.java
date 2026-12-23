package com.ysh061109.driller;

import java.util.ArrayDeque;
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

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Create에서 드릴과 톱으로 실제로 만드는 장치를 공격 기술로 바꾼 것입니다. 장치는 모두 가상 블록입니다.
 * <ul>
 * <li>피스톤 평탄화: 기계식 피스톤에 연장봉을 달고 드릴 벽을 밀어 땅을 깎는 굴착 장치</li>
 * <li>드릴 찌르기: 같은 피스톤을 짧게 왕복시켜 드릴로 찍기</li>
 * <li>베어링 회전톱: 기계식 베어링에 톱날 팔을 달아 빙빙 돌리는 벌목장·몹 분쇄기</li>
 * <li>벌목 톱: 움직이는 장치에 단 톱이 나무를 통째로 베는 것</li>
 * <li>톱날 바닥: 위를 보게 놓은 톱(가공용 톱)은 올라선 것을 벱니다</li>
 * </ul>
 */
public final class Skills {
	private static final String PISTON = "block:create:mechanical_piston[axis_along_first=false,facing=south,state=extended]";
	private static final String POLE = "block:create:piston_extension_pole[facing=south]";
	private static final String CHASSIS = "block:create:linear_chassis";
	private static final String DRILL = "block:create:mechanical_drill[facing=south]";
	private static final String SAW = "block:create:mechanical_saw[axis_along_first=false,facing=south,flipped=false]";
	private static final String SAW_UP = "block:create:mechanical_saw[axis_along_first=false,facing=up,flipped=false]";
	private static final String BEARING = "block:create:mechanical_bearing[facing=up]";
	private static final String HEAD = "driller:drill_head", BLADE = "driller:saw_blade";

	private static final List<Run> ACTIVE = new ArrayList<>();
	private static final Map<UUID, Map<Skill, Long>> READY = new HashMap<>();

	private Skills() {}

	public static int active() {
		return ACTIVE.size();
	}

	/** 스킬을 씁니다. 렌치·도구가 없거나 대기 중이면 false. */
	public static boolean use(Player player, Skill skill) {
		if (!(player.level() instanceof ServerLevel level) || !player.isAlive())
			return false;
		int need = skill.drill ? Tools.HAS_DRILL : Tools.HAS_SAW;
		if ((Tools.flags(player) & need) == 0)
			return false;
		long now = level.getGameTime();
		Map<Skill, Long> ready = READY.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
		long left = ready.getOrDefault(skill, 0L) - now;
		if (left > 0) {
			player.displayClientMessage(Component.translatable("driller.cooldown", Component.translatable(skill.key()),
				(left + 19) / 20).withStyle(ChatFormatting.RED), true);
			return false;
		}
		ready.put(skill, now + DrillerConfig.COOLDOWN.get(skill).get() * 20L);
		ACTIVE.add(switch (skill) {
			case FLATTEN -> new Flatten(player, level);
			case STAB -> new Stab(player, level);
			case BEARING -> new Bearing(player, level);
			case FELL -> new Fell(player, level);
			case FLOOR -> new Floor(player, level);
		});
		player.displayClientMessage(Component.translatable(skill.key()).withStyle(ChatFormatting.GOLD), true);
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
		ACTIVE.forEach(r -> r.ghosts.forEach(Ghost::remove));
		ACTIVE.clear();
		READY.clear();
	}

	/** 돌아가는 중인 스킬 하나. */
	private abstract static class Run {
		final Player owner;
		final ServerLevel level;
		final List<Ghost> ghosts = new ArrayList<>();
		final Vec3 spawn;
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

		boolean enemy(LivingEntity e) {
			return e != owner && e.isAlive() && !e.isSpectator();
		}

		void strike(AABB area, Consumer<LivingEntity> action) {
			level.getEntitiesOfClass(LivingEntity.class, area, this::enemy).forEach(action);
		}

		void hurt(LivingEntity target, double amount) {
			target.invulnerableTime = 0; // 날이 계속 갈고 있습니다: 매번 맞습니다
			target.hurt(level.damageSources().playerAttack(owner), (float) amount);
			Fx.burst(level, Registrations.DUST.get(), target.getBoundingBox().getCenter(), 4, 0.3, 0.08);
		}

		void push(LivingEntity target, Vec3 motion) {
			target.setDeltaMovement(target.getDeltaMovement().add(motion));
			target.hurtMarked = true;
		}

		boolean breakable(BlockPos pos) {
			BlockState state = level.getBlockState(pos);
			if (!DrillerConfig.BREAK_BLOCKS.get() || state.isAir() || level.getBlockEntity(pos) != null
				|| !level.mayInteract(owner, pos))
				return false;
			float hardness = state.getDestroySpeed(level, pos);
			return hardness >= 0 && hardness <= DrillerConfig.MAX_HARDNESS.get();
		}

		void sound(Vec3 at, SoundEvent event, float volume, float pitch) {
			level.playSound(null, at.x, at.y, at.z, event, SoundSource.PLAYERS, volume, pitch);
		}
	}

	private static Vec3 vec(Direction d) {
		return new Vec3(d.getStepX(), d.getStepY(), d.getStepZ());
	}

	/** +z(남쪽)를 보는 블록을 수평 방향 d로 돌립니다. */
	private static Quaternionf turn(Vec3 d) {
		return new Quaternionf().rotationY((float) Math.atan2(d.x, d.z));
	}

	/** 드릴 머리(아이템)는 반 바퀴 돌아간 채 그려지므로 반 바퀴를 더해 줍니다. spin은 진행 축 둘레 회전입니다. */
	private static Quaternionf head(Quaternionf facing, float spin) {
		return new Quaternionf(facing).rotateZ(spin).rotateY((float) Math.PI);
	}

	/**
	 * 기계식 피스톤 + 연장봉 + 섀시에 붙인 드릴 벽(폭 3, 높이 3). 피스톤이 뻗으며 앞의 블록을 깎아 바닥만 남기고,
	 * 다 뻗으면 다시 접힙니다.
	 */
	private static final class Flatten extends Run {
		private static final int PER_BLOCK = 2;
		private final Vec3 forward, side, origin;
		private final BlockPos start;
		private final Quaternionf facing;
		private final int length = DrillerConfig.FLATTEN_LENGTH.get();
		private final Ghost[] chassis = new Ghost[9], casing = new Ghost[9], heads = new Ghost[9];
		private final List<Ghost> poles = new ArrayList<>();
		private final Set<UUID> hit = new HashSet<>();
		private int broken;

		Flatten(Player owner, ServerLevel level) {
			super(owner, level);
			Direction direction = owner.getDirection();
			this.forward = vec(direction);
			this.side = vec(direction.getClockWise());
			this.start = owner.blockPosition();
			this.origin = Vec3.atCenterOf(start);
			this.facing = turn(forward);
			add(PISTON, origin.add(forward), facing, 1f);
			for (int i = 0; i < 9; i++) {
				chassis[i] = add(CHASSIS, cell(i, 1), facing, 0.98f);
				casing[i] = add(DRILL, cell(i, 2), facing, 0.98f);
				heads[i] = add(HEAD, cell(i, 2), head(facing, 0), 1f);
			}
			sound(origin, SoundEvents.PISTON_EXTEND, 1f, 0.7f);
		}

		/** 3×3 벽의 i번째 칸, 플레이어 칸에서 앞으로 distance칸. */
		private Vec3 cell(int i, double distance) {
			return origin.add(forward.scale(distance)).add(side.scale(i % 3 - 1)).add(0, i / 3, 0);
		}

		@Override
		boolean step() {
			int out = length * PER_BLOCK, back = out + length;
			if (!owner.isAlive() || ++age > back)
				return false;
			double d = age <= out ? age / (double) PER_BLOCK : length - (age - out);
			float spin = age * 1.1f;
			for (int i = 0; i < 9; i++) {
				place(chassis[i], cell(i, 1 + d), facing, 0.98f);
				place(casing[i], cell(i, 2 + d), facing, 0.98f);
				place(heads[i], cell(i, 2 + d), head(facing, spin), 1f);
			}
			while (poles.size() < (int) d)
				poles.add(add(POLE, origin.add(forward.scale(1 + d - poles.size())), facing, 1f));
			for (int k = 0; k < poles.size(); k++)
				place(poles.get(k), origin.add(forward.scale(Math.max(1, 1 + d - k - 1))), facing, 1f);
			if (age > out) {
				if (age == out + 1)
					sound(origin, SoundEvents.PISTON_CONTRACT, 1f, 0.7f);
				return true;
			}
			while (broken < 2 + (int) d)
				dig(++broken);
			Vec3 front = origin.add(forward.scale(2 + d));
			Fx.burst(level, Registrations.SPARK.get(), front.add(forward.scale(0.6)).add(0, 1, 0), 6, 1.0, 0.14);
			Fx.burst(level, Registrations.SMOKE.get(), front.add(forward.scale(0.5)), 2, 1.0, 0.03);
			strike(new AABB(front.add(0, 1, 0), front.add(0, 1, 0)).inflate(1.5, 1.5, 1.5), target -> {
				if (hit.add(target.getUUID()))
					hurt(target, DrillerConfig.DAMAGE.get(Skill.FLATTEN).get());
				push(target, forward.scale(0.35).add(0, 0.04, 0));
			});
			if (age % PER_BLOCK == 0)
				sound(front, SoundEvents.GRINDSTONE_USE, 0.8f, 0.7f);
			return true;
		}

		/** 앞으로 k칸째의 폭 3, 높이 3을 부숩니다. 바닥, 상자 같은 블록, 단단한 블록은 남습니다. */
		private void dig(int k) {
			for (int i = 0; i < 9; i++) {
				BlockPos pos = BlockPos.containing(cell(i, k));
				if (k == 5)
					System.out.println("DIG " + start + " " + forward + " " + pos + " " + level.getBlockState(pos) + " " + breakable(pos) + " age=" + age);
				if (breakable(pos))
					level.destroyBlock(pos, false, owner);
			}
		}
	}

	/** 피스톤 끝의 드릴을 세 번 빠르게 찔렀다 뺍니다. */
	private static final class Stab extends Run {
		private static final int TICKS = 24, EVERY = 3;
		private final Ghost base, casing, drill;
		private final Ghost[] poles = new Ghost[3];

		Stab(Player owner, ServerLevel level) {
			super(owner, level);
			Vec3 at = owner.getEyePosition().add(owner.getLookAngle());
			Quaternionf q = facing();
			base = add(PISTON, at, q, 0.6f);
			for (int i = 0; i < poles.length; i++)
				poles[i] = add(POLE, at, q, 0.6f);
			casing = add(DRILL, at, q, 0.8f);
			drill = add(HEAD, at, head(q, 0), 0.8f);
		}

		private Quaternionf facing() {
			Vec3 look = owner.getLookAngle();
			return new Quaternionf().rotationY((float) Math.atan2(look.x, look.z)).rotateX((float) Math.toRadians(owner.getXRot()));
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > TICKS)
				return false;
			Vec3 look = owner.getLookAngle();
			Quaternionf q = facing();
			Vec3 root = owner.getEyePosition().add(look.scale(0.9)).add(0, -0.55, 0);
			double reach = 0.5 + 2.0 * Math.abs(Math.sin(age * Math.PI / 8));
			Vec3 tip = root.add(look.scale(reach));
			place(base, root, q, 0.6f);
			for (int i = 0; i < poles.length; i++)
				place(poles[i], root.add(look.scale(reach * (i + 1) / 4.0)), q, 0.6f);
			place(casing, tip, q, 0.8f);
			place(drill, tip, head(q, age * 1.4f), 0.8f);
			Vec3 bit = tip.add(look.scale(0.7));
			Fx.burst(level, Registrations.SPARK.get(), bit, 3, 0.15, 0.14);
			if (age % EVERY == 0) {
				double each = DrillerConfig.DAMAGE.get(Skill.STAB).get() / (double) (TICKS / EVERY);
				strike(new AABB(root, bit).inflate(0.8), target -> {
					hurt(target, each);
					push(target, new Vec3(look.x * 0.25, 0.04, look.z * 0.25));
				});
				sound(bit, SoundEvents.GRINDSTONE_USE, 0.6f, 1.6f);
			}
			if (age % 8 == 1)
				sound(root, SoundEvents.PISTON_EXTEND, 0.7f, 1.8f);
			return true;
		}
	}

	/** 베어링이 톱 팔 네 개를 돌립니다. 3초 동안 플레이어를 따라다닙니다. */
	private static final class Bearing extends Run {
		private static final int TICKS = 60, EVERY = 5, ARMS = 4;
		private final Ghost base;
		private final Ghost[] poles = new Ghost[ARMS], saws = new Ghost[ARMS], blades = new Ghost[ARMS];

		Bearing(Player owner, ServerLevel level) {
			super(owner, level);
			Vec3 at = owner.position();
			base = add(BEARING, at.add(0, 0.3, 0), new Quaternionf(), 0.6f);
			for (int i = 0; i < ARMS; i++) {
				poles[i] = add(POLE, at.add(0, 0.8, 0), new Quaternionf(), 1f);
				saws[i] = add(SAW, at.add(0, 0.8, 0), new Quaternionf(), 0.7f);
				blades[i] = add(BLADE, at.add(0, 0.8, 0), new Quaternionf(), 1.3f);
			}
			sound(at, SoundEvents.PISTON_EXTEND, 1f, 1.6f);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > TICKS)
				return false;
			Vec3 centre = owner.position().add(0, 0.8, 0);
			double turn = age * 0.33, open = Math.min(1, age / 6.0); // 처음에는 팔이 펼쳐집니다
			place(base, owner.position().add(0, 0.3, 0), new Quaternionf().rotationY((float) turn), 0.6f);
			for (int i = 0; i < ARMS; i++) {
				double a = turn + i * Math.PI * 2 / ARMS;
				Vec3 out = new Vec3(Math.sin(a), 0, Math.cos(a));
				Quaternionf q = turn(out);
				Vec3 blade = centre.add(out.scale(2.7 * open));
				place(poles[i], centre.add(out.scale(1.1 * open)), q, 1f);
				place(saws[i], centre.add(out.scale(2.0 * open)), q, 0.7f);
				// 날은 눕혀서(법선이 위) 빠르게 돌립니다
				place(blades[i], blade, new Quaternionf().rotationY(age * 1.3f).rotateX((float) (Math.PI / 2)), 1.3f);
				Fx.burst(level, Registrations.SPARK.get(), blade, 2, 0.2, 0.1);
				if (age % EVERY == 0)
					strike(new AABB(centre.add(out.scale(0.8)), blade).inflate(0.7, 0.9, 0.7), target -> {
						hurt(target, DrillerConfig.DAMAGE.get(Skill.BEARING).get());
						Vec3 away = target.position().subtract(owner.position()).multiply(1, 0, 1);
						if (away.lengthSqr() > 1.0E-4)
							push(target, away.normalize().scale(0.25).add(0, 0.08, 0));
					});
			}
			if (age % 6 == 0)
				sound(centre, SoundEvents.GRINDSTONE_USE, 0.5f, 2.0f);
			return true;
		}
	}

	/** 세로로 쌓은 톱 셋이 앞으로 나아가며, 닿은 나무는 통째로 벱니다. */
	private static final class Fell extends Run {
		private static final int PER_BLOCK = 2, HEIGHT = 3, MAX_LOGS = 128, MAX_LEAVES = 200;
		private final Vec3 forward, origin;
		private final Quaternionf facing;
		private final int length = DrillerConfig.FELL_LENGTH.get();
		private final Ghost[] chassis = new Ghost[HEIGHT], saws = new Ghost[HEIGHT], blades = new Ghost[HEIGHT];
		private final Set<UUID> hit = new HashSet<>();

		Fell(Player owner, ServerLevel level) {
			super(owner, level);
			this.forward = vec(owner.getDirection());
			this.origin = Vec3.atCenterOf(owner.blockPosition());
			this.facing = turn(forward);
			for (int i = 0; i < HEIGHT; i++) {
				Vec3 at = origin.add(forward).add(0, i, 0);
				chassis[i] = add(CHASSIS, at, facing, 0.9f);
				saws[i] = add(SAW, at.add(forward), facing, 0.98f);
				blades[i] = add(BLADE, at.add(forward.scale(1.8)), flat(0), 1.3f);
			}
			sound(origin, SoundEvents.PISTON_EXTEND, 1f, 1.2f);
		}

		private static Quaternionf flat(float spin) {
			return new Quaternionf().rotationY(spin).rotateX((float) (Math.PI / 2));
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > length * PER_BLOCK)
				return false;
			double d = 1 + age / (double) PER_BLOCK;
			for (int i = 0; i < HEIGHT; i++) {
				Vec3 row = origin.add(0, i, 0);
				place(chassis[i], row.add(forward.scale(d)), facing, 0.9f);
				place(saws[i], row.add(forward.scale(d + 1)), facing, 0.98f);
				place(blades[i], row.add(forward.scale(d + 1.8)), flat(age * 1.3f + i), 1.3f);
			}
			Vec3 front = origin.add(forward.scale(d + 1.8));
			Fx.burst(level, Registrations.SPARK.get(), front.add(0, 1, 0), 3, 0.4, 0.1);
			strike(new AABB(front, front.add(0, HEIGHT - 1, 0)).inflate(0.9), target -> {
				if (hit.add(target.getUUID())) {
					hurt(target, DrillerConfig.DAMAGE.get(Skill.FELL).get());
					push(target, forward.scale(0.5).add(0, 0.35, 0));
				}
			});
			for (int i = 0; i < HEIGHT; i++)
				cut(BlockPos.containing(front.add(0, i, 0)));
			if (age % 3 == 0)
				sound(front, SoundEvents.GRINDSTONE_USE, 0.7f, 1.2f);
			return true;
		}

		/** 잎은 그 자리만, 원목은 이어진 나무 전체를 벱니다(Create의 톱처럼). */
		private void cut(BlockPos from) {
			BlockState state = level.getBlockState(from);
			if (state.is(BlockTags.LEAVES) && breakable(from)) {
				level.destroyBlock(from, false, owner);
				return;
			}
			if (!state.is(BlockTags.LOGS) || !breakable(from))
				return;
			var queue = new ArrayDeque<BlockPos>();
			var seen = new HashSet<BlockPos>();
			queue.add(from);
			seen.add(from);
			int logs = 0, leaves = 0;
			while (!queue.isEmpty()) {
				BlockPos pos = queue.poll();
				BlockState here = level.getBlockState(pos);
				boolean log = here.is(BlockTags.LOGS);
				if (!breakable(pos) || (log ? ++logs > MAX_LOGS : ++leaves > MAX_LEAVES))
					continue;
				level.destroyBlock(pos, false, owner);
				if (!log)
					continue; // 잎에서 더 번지지 않습니다: 옆 나무까지 사라지지 않게
				for (int x = -1; x <= 1; x++)
					for (int y = 0; y <= 1; y++)
						for (int z = -1; z <= 1; z++) {
							BlockPos next = pos.offset(x, y, z);
							BlockState there = level.getBlockState(next);
							if ((there.is(BlockTags.LOGS) || there.is(BlockTags.LEAVES)) && seen.add(next))
								queue.add(next);
						}
			}
			sound(Vec3.atCenterOf(from), SoundEvents.GRINDSTONE_USE, 1f, 0.8f);
		}
	}

	/** 앞 바닥에 위를 보는 톱을 3×4로 깔아 5초 동안 올라선 것을 베고 느리게 합니다. */
	private static final class Floor extends Run {
		private static final int TICKS = 100, EVERY = 10, RISE = 6, WIDTH = 3, DEPTH = 4;
		private final Vec3 forward, side, origin;
		private final Quaternionf facing;
		private final Ghost[] bases = new Ghost[WIDTH * DEPTH], blades = new Ghost[WIDTH * DEPTH];

		Floor(Player owner, ServerLevel level) {
			super(owner, level);
			Direction direction = owner.getDirection();
			this.forward = vec(direction);
			this.side = vec(direction.getClockWise());
			Vec3 centre = Vec3.atBottomCenterOf(owner.blockPosition());
			this.origin = centre.add(forward.scale(2));
			this.facing = turn(forward);
			for (int i = 0; i < bases.length; i++) {
				bases[i] = add(SAW_UP, cell(i).add(0, 0.13, 0), facing, new Vector3f(1f, 0.25f, 1f));
				blades[i] = add(BLADE, cell(i).add(0, -0.4, 0), upright(0), 0.95f);
			}
			sound(origin, SoundEvents.PISTON_EXTEND, 1f, 0.9f);
		}

		private Vec3 cell(int i) {
			return origin.add(side.scale(i % WIDTH - 1)).add(forward.scale(i / WIDTH));
		}

		/** 세워서(법선이 옆) 톱날 축 둘레로 돌립니다. */
		private Quaternionf upright(float spin) {
			return new Quaternionf(facing).rotateY((float) (Math.PI / 2)).rotateZ(spin);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > TICKS)
				return false;
			double up = -0.4 + 0.65 * Math.min(1, Math.min(age, TICKS - age) / (double) RISE);
			for (int i = 0; i < blades.length; i++)
				place(blades[i], cell(i).add(0, up, 0), upright(age * 1.2f + i), 0.95f);
			Vec3 random = cell(level.random.nextInt(blades.length));
			Fx.burst(level, Registrations.SPARK.get(), random.add(0, 0.6, 0), 3, 0.2, 0.12);
			if (age >= RISE && age % EVERY == 0) {
				Vec3 a = cell(0), b = cell(bases.length - 1);
				strike(new AABB(a, b).inflate(0.5, 0, 0.5).expandTowards(0, 0.8, 0), target -> {
					hurt(target, DrillerConfig.DAMAGE.get(Skill.FLOOR).get());
					target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2), owner);
				});
				sound(origin, SoundEvents.GRINDSTONE_USE, 0.8f, 1.8f);
			}
			return true;
		}
	}
}
