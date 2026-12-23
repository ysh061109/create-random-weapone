package com.ysh061109.driller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.simibubi.create.content.kinetics.saw.TreeCutter;
import com.simibubi.create.foundation.utility.BlockHelper;
import com.ysh061109.driller.net.Network;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SaplingBlock;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Create에서 드릴과 톱으로 실제로 만드는 장치를 공격 기술로 바꾼 것입니다. 블록·드릴 머리·톱날은 모두 Create의 모델입니다.
 * <ul>
 * <li>피스톤 평탄화: 장치에 단 드릴은 앞으로 움직일 때 캐고, 앞면 한 칸에 드릴 하나가 필요합니다. 폭 5 × 높이 3의 드릴 벽을
 * 기계식 피스톤이 밉니다</li>
 * <li>드릴 돌진: 광산 수레·열차에 단 드릴처럼 드릴을 앞세우고 달려듭니다</li>
 * <li>벌목 톱: 움직이는 장치에 단 톱 줄. 나무는 통째로 벱니다</li>
 * <li>회전 톱: 베어링에 단 톱 팔(벌목장)</li>
 * <li>톱날 바닥: 위를 보게 놓은 톱은 올라선 것을 벱니다</li>
 * <li>나무 공장: 베어링에 단 톱과 배치기</li>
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
	private static final String DEPLOYER = "block:create:deployer[axis_along_first=false,facing=down]";
	private static final String HEAD = "driller:drill_head", BLADE = "driller:saw_blade";
	private static final String HAND = "driller:deployer_hand", HAND_POLE = "driller:deployer_pole";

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
			player.displayClientMessage(Component.translatable("driller.cooldown", Component.translatable(skill.key()),
				(left + 19) / 20).withStyle(ChatFormatting.RED), true);
			return false;
		}
		int ticks = DrillerConfig.COOLDOWN.get(skill).get() * 20;
		ready.put(skill, now + ticks);
		if (player instanceof ServerPlayer server)
			Network.cooldown(server, skill, ticks);
		ACTIVE.add(switch (skill) {
			case FLATTEN -> new Flatten(player, level);
			case DASH -> new Dash(player, level);
			case WAVE -> new Wave(player, level);
			case SPIN -> new Spin(player, level);
			case FLOOR -> new Floor(player, level);
			case FARM -> new Farm(player, level);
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

	/** 돌고 있는 장치를 모두 치웁니다(서버 종료, 시험). */
	public static void stopAll() {
		ACTIVE.forEach(r -> r.ghosts.forEach(Ghost::remove));
		ACTIVE.clear();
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

		void hurt(LivingEntity target, double amount) {
			target.invulnerableTime = 0; // 날이 계속 갈고 있습니다: 매번 맞습니다
			if (!target.hurt(level.damageSources().playerAttack(owner), (float) amount))
				return;
			Fx.burst(level, Registrations.DUST.get(), target.getBoundingBox().getCenter(), 4, 0.3, 0.08);
			if (owner instanceof ServerPlayer server && server.connection != null) // 쏜 사람만 듣는 적중음
				server.playNotifySound(SoundEvents.ARROW_HIT_PLAYER, SoundSource.PLAYERS, 0.5f, 1.2f);
		}

		/** 여러 번 베는 스킬: 한 번 쓸 때 한 대상에게 정해진 횟수까지만. */
		boolean count(LivingEntity target) {
			return hits.merge(target.getUUID(), 1, Integer::sum) <= DrillerConfig.MAX_HITS.get();
		}

		/** 감속된 적(톱날 바닥 등)에게 주는 연계 추가 피해. */
		double combo(LivingEntity target, Skill skill) {
			double base = DrillerConfig.DAMAGE.get(skill).get();
			return target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) ? base + DrillerConfig.COMBO_BONUS.get() : base;
		}

		void push(LivingEntity target, Vec3 motion) {
			double keep = 1 - Math.min(1, target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			target.setDeltaMovement(target.getDeltaMovement().add(motion.scale(keep)));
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

		BlockPos trunkBase(BlockPos pos) {
			while (level.getBlockState(pos.below()).is(BlockTags.LOGS) && breakable(pos.below()))
				pos = pos.below();
			return pos;
		}

		/** Create 톱이 나무를 베는 그대로: 밑동을 자르면 TreeCutter가 남은 줄기와 잎을 쓰러뜨립니다. 나온 것은 쓴 사람이 받습니다. */
		boolean fell(BlockPos base) {
			BlockState state = level.getBlockState(base);
			BlockHelper.destroyBlockAs(level, base, owner, ItemStack.EMPTY, 1f, this::collect);
			if (level.getBlockState(base).is(BlockTags.LOGS))
				return false; // 보호 구역 등에서 취소됨
			TreeCutter.findTree(level, base, state)
				.destroyBlocks(level, ItemStack.EMPTY, owner, (pos, stack) -> collect(stack));
			return true;
		}

		private void collect(ItemStack stack) {
			if (!owner.getInventory().add(stack) && !stack.isEmpty())
				owner.drop(stack, false);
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
	 * 기계식 피스톤 + 연장봉 + 섀시에 붙인 드릴 벽(폭 5, 높이 3). 피스톤이 뻗으며 앞의 블록을 깎아 바닥만 남기고,
	 * 다 뻗으면 빠르게 접힙니다.
	 */
	private static final class Flatten extends Run {
		private static final int WIDTH = 5, CELLS = WIDTH * 3;
		private static final double SPEED = 0.8;
		private final Vec3 forward, side, origin;
		private final Quaternionf facing;
		private final int length = DrillerConfig.FLATTEN_LENGTH.get();
		private final Ghost[] chassis = new Ghost[CELLS], casing = new Ghost[CELLS], heads = new Ghost[CELLS];
		private final Ghost[] poles = new Ghost[DrillerConfig.FLATTEN_LENGTH.get()];
		private final Set<UUID> hit = new HashSet<>();
		private int broken;

		Flatten(Player owner, ServerLevel level) {
			super(owner, level);
			Direction direction = owner.getDirection();
			this.forward = vec(direction);
			this.side = vec(direction.getClockWise());
			this.origin = Vec3.atCenterOf(owner.blockPosition());
			this.facing = turn(forward);
			add(PISTON, origin.add(forward), facing, 1f);
			for (int k = 0; k < poles.length; k++) // 피스톤 속에 숨겨 두고 뻗을 때 따라 나옵니다
				poles[k] = add(POLE, origin.add(forward), facing, 1f);
			for (int i = 0; i < CELLS; i++) {
				chassis[i] = add(CHASSIS, cell(i, 1), facing, 1f);
				casing[i] = add(DRILL, cell(i, 2), facing, 1f);
				heads[i] = add(HEAD, cell(i, 2), head(facing, 0), 1f);
			}
			sound(origin, SoundEvents.PISTON_EXTEND, 1.4f, 0.7f);
		}

		/** 5×3 벽의 i번째 칸, 플레이어 칸에서 앞으로 distance칸. */
		private Vec3 cell(int i, double distance) {
			return origin.add(forward.scale(distance)).add(side.scale(i % WIDTH - WIDTH / 2)).add(0, i / WIDTH, 0);
		}

		@Override
		boolean step() {
			int out = (int) Math.ceil(length / SPEED), back = out + length / 2;
			if (!owner.isAlive() || ++age > back)
				return false;
			double d = age <= out ? Math.min(length, age * SPEED) : Math.max(0, length - (age - out) * 2.0);
			float spin = age * 1.1f;
			for (int i = 0; i < CELLS; i++) {
				place(chassis[i], cell(i, 1 + d), facing, 1f);
				place(casing[i], cell(i, 2 + d), facing, 1f);
				place(heads[i], cell(i, 2 + d), head(facing, spin), 1f);
			}
			for (int k = 0; k < poles.length; k++)
				place(poles[k], origin.add(forward.scale(Math.max(1, d - k))), facing, 1f);
			if (age > out) {
				if (age == out + 1)
					sound(origin, SoundEvents.PISTON_CONTRACT, 1.2f, 0.7f);
				return true;
			}
			while (broken < 2 + (int) d)
				dig(++broken);
			Vec3 front = origin.add(forward.scale(2.6 + d)).add(0, 1, 0);
			Fx.burst(level, Registrations.SPARK.get(), front, 10, 1.6, 0.16);
			Fx.burst(level, Registrations.SMOKE.get(), front, 3, 1.6, 0.03);
			strike(new AABB(cell(0, d), cell(CELLS - 1, 2.6 + d)).inflate(0.6), target -> {
				if (!sees(target))
					return;
				if (hit.add(target.getUUID())) {
					hurt(target, DrillerConfig.DAMAGE.get(Skill.FLATTEN).get());
					push(target, forward.scale(0.8).add(0, 0.35, 0));
				} else
					push(target, forward.scale(0.25));
			});
			if (age % 2 == 0)
				sound(front, SoundEvents.GRINDSTONE_USE, 1f, 0.7f);
			return true;
		}

		/** 앞으로 k칸째의 폭 5, 높이 3을 부숩니다. 바닥, 상자 같은 블록, 단단한 블록은 남습니다. */
		private void dig(int k) {
			for (int i = 0; i < CELLS; i++) {
				BlockPos pos = BlockPos.containing(cell(i, k));
				if (breakable(pos))
					level.destroyBlock(pos, false, owner);
			}
		}
	}

	/** 드릴 셋을 앞세우고 돌진합니다. 닿는 적은 뚫리며 튕겨 나갑니다. */
	private static final class Dash extends Run {
		private static final int TICKS = 9;
		private static final double SPEED = 1.05;
		private final Vec3 forward, side;
		private final Quaternionf facing;
		private final Ghost[] chassis = new Ghost[3], casing = new Ghost[3], heads = new Ghost[3];
		private final Set<UUID> hit = new HashSet<>();

		Dash(Player owner, ServerLevel level) {
			super(owner, level);
			this.forward = flat(owner);
			this.side = new Vec3(-forward.z, 0, forward.x);
			this.facing = turn(forward);
			for (int i = 0; i < 3; i++) {
				chassis[i] = add(CHASSIS, spot(i).subtract(forward.scale(0.8)), facing, 0.8f);
				casing[i] = add(DRILL, spot(i), facing, 0.8f);
				heads[i] = add(HEAD, spot(i), head(facing, 0), 0.8f);
			}
			sound(owner.position(), SoundEvents.PISTON_EXTEND, 1.2f, 1.7f);
		}

		private Vec3 spot(int i) {
			// 달리는 동안 서버 위치와 화면 보간이 몸보다 뒤처집니다: 그만큼 앞에 놓아야 몸에 파묻히지 않습니다
			double lead = Math.min(age, 2.5) * SPEED;
			return owner.position().add(forward.scale(1.5 + lead)).add(side.scale((i - 1) * 0.8)).add(0, 0.8, 0);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > TICKS) {
				owner.setDeltaMovement(owner.getDeltaMovement().multiply(0.2, 1, 0.2));
				owner.hurtMarked = true;
				return false;
			}
			owner.setDeltaMovement(forward.x * SPEED, Math.max(-0.1, owner.getDeltaMovement().y), forward.z * SPEED);
			owner.hurtMarked = true;
			owner.fallDistance = 0;
			for (int i = 0; i < 3; i++) {
				place(chassis[i], spot(i).subtract(forward.scale(0.8)), facing, 0.8f);
				place(casing[i], spot(i), facing, 0.8f);
				place(heads[i], spot(i), head(facing, age * 1.4f), 0.8f);
			}
			Vec3 bit = owner.position().add(forward.scale(2.2)).add(0, 0.8, 0);
			Fx.burst(level, Registrations.SPARK.get(), bit, 6, 0.6, 0.18);
			strike(new AABB(owner.position().add(0, 0.8, 0), bit.add(forward.scale(0.8))).inflate(1.3, 1.2, 1.3), target -> {
				if (sees(target) && hit.add(target.getUUID())) {
					hurt(target, combo(target, Skill.DASH));
					push(target, forward.scale(1.0).add(0, 0.4, 0));
				}
			});
			if (age % 2 == 1)
				sound(bit, SoundEvents.GRINDSTONE_USE, 0.8f, 1.6f);
			return true;
		}
	}

	/** 폭 3, 높이 2의 톱 줄이 빠르게 밀고 나갑니다. 닿은 적을 띄우고, 나무는 통째로 벱니다. */
	private static final class Wave extends Run {
		private static final int WIDTH = 3, CELLS = WIDTH * 2;
		private final Vec3 forward, side, origin;
		private final Quaternionf facing;
		private final int length = DrillerConfig.WAVE_LENGTH.get();
		private final Ghost[] chassis = new Ghost[CELLS], saws = new Ghost[CELLS], blades = new Ghost[CELLS];
		private final Set<UUID> hit = new HashSet<>();

		Wave(Player owner, ServerLevel level) {
			super(owner, level);
			this.forward = flat(owner);
			this.side = new Vec3(-forward.z, 0, forward.x);
			this.origin = owner.position().add(0, 0.5, 0);
			this.facing = turn(forward);
			for (int i = 0; i < CELLS; i++) {
				chassis[i] = add(CHASSIS, cell(i, 0.6), facing, 1f);
				saws[i] = add(SAW, cell(i, 1.6), facing, 1f);
				blades[i] = add(BLADE, cell(i, 1.6), head(facing, 0), 1f);
			}
			sound(origin, SoundEvents.PISTON_EXTEND, 1.2f, 1.2f);
		}

		private Vec3 cell(int i, double distance) {
			return origin.add(forward.scale(distance)).add(side.scale(i % WIDTH - 1)).add(0, i / WIDTH, 0);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > length)
				return false;
			for (int i = 0; i < CELLS; i++) {
				place(chassis[i], cell(i, 0.6 + age), facing, 1f);
				place(saws[i], cell(i, 1.6 + age), facing, 1f);
				place(blades[i], cell(i, 1.6 + age), head(facing, 0), 1f);
			}
			Vec3 front = cell(1, 2.3 + age);
			Fx.burst(level, Registrations.SPARK.get(), front.add(0, 0.5, 0), 6, 1.1, 0.14);
			strike(new AABB(cell(0, age), cell(CELLS - 1, 2.6 + age)).inflate(0.7), target -> {
				if (sees(target) && hit.add(target.getUUID())) {
					hurt(target, combo(target, Skill.WAVE));
					push(target, forward.scale(0.4).add(0, 0.6, 0));
				}
			});
			for (int i = 0; i < CELLS; i++) {
				cut(BlockPos.containing(cell(i, 1.3 + age)));
				cut(BlockPos.containing(cell(i, 2.3 + age)));
			}
			if (age % 3 == 0)
				sound(front, SoundEvents.GRINDSTONE_USE, 0.9f, 1.2f);
			return true;
		}

		/** 잎은 그 자리만, 원목은 Create의 톱 벌목(TreeCutter)으로 나무째 벱니다. */
		private void cut(BlockPos from) {
			BlockState state = level.getBlockState(from);
			if (state.is(BlockTags.LEAVES) && breakable(from)) {
				level.destroyBlock(from, false, owner);
				return;
			}
			if (!state.is(BlockTags.LOGS) || !breakable(from))
				return;
			if (fell(trunkBase(from)))
				sound(Vec3.atCenterOf(from), SoundEvents.GRINDSTONE_USE, 1f, 0.8f);
		}
	}

	/** 베어링에 단 긴 톱 팔 넷이 4초 동안 플레이어를 따라다니며 반경 4.5칸을 벱니다. */
	private static final class Spin extends Run {
		private static final int TICKS = 80, EVERY = 8, ARMS = 4, POLES = 3;
		private static final double REACH = 4.5, HEIGHT = 0.8;
		private final Ghost base;
		private final Ghost[][] poles = new Ghost[ARMS][POLES];
		private final Ghost[] saws = new Ghost[ARMS], blades = new Ghost[ARMS];

		Spin(Player owner, ServerLevel level) {
			super(owner, level);
			Vec3 at = owner.position().add(0, HEIGHT, 0);
			base = add(BEARING, at, new Quaternionf(), 1f);
			for (int i = 0; i < ARMS; i++) {
				for (int k = 0; k < POLES; k++)
					poles[i][k] = add(POLE, at, new Quaternionf(), 1f);
				saws[i] = add(SAW, at, new Quaternionf(), 1f);
				blades[i] = add(BLADE, at, new Quaternionf(), 1f);
			}
			sound(at, SoundEvents.PISTON_EXTEND, 1.2f, 1.6f);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > TICKS)
				return false;
			Vec3 centre = owner.position().add(0, HEIGHT, 0);
			double turn = age * 0.3, open = Math.min(1, age / 5.0); // 처음에는 팔이 펼쳐집니다
			place(base, centre, new Quaternionf().rotationY((float) turn), 1f);
			for (int i = 0; i < ARMS; i++) {
				double a = turn + i * Math.PI * 2 / ARMS;
				Vec3 out = new Vec3(Math.sin(a), 0, Math.cos(a));
				Quaternionf q = turn(out);
				// 베어링(±0.5) 바깥으로 연장봉이 1칸씩 이어지고 그 끝에 톱이 붙습니다
				for (int k = 0; k < POLES; k++)
					place(poles[i][k], centre.add(out.scale((k + 1) * open)), q, 1f);
				Vec3 end = centre.add(out.scale((POLES + 1) * open));
				place(saws[i], end, q, 1f);
				place(blades[i], end, head(q, 0), 1f);
				Fx.burst(level, Registrations.SPARK.get(), centre.add(out.scale(4.7 * open)), 3, 0.3, 0.12);
			}
			if (age % EVERY == 1)
				strike(new AABB(centre, centre).inflate(REACH, 1.6, REACH), target -> {
					Vec3 away = target.position().subtract(owner.position()).multiply(1, 0, 1);
					if (away.length() > REACH || !sees(target) || !count(target))
						return;
					hurt(target, DrillerConfig.DAMAGE.get(Skill.SPIN).get());
					if (away.lengthSqr() > 1.0E-4)
						push(target, away.normalize().scale(0.3).add(0, 0.1, 0));
				});
			if (age % 6 == 0)
				sound(centre, SoundEvents.GRINDSTONE_USE, 0.7f, 2.0f);
			return true;
		}
	}

	/** 조준한 곳(최대 18칸)에 위를 보는 톱 5×5를 깔아 5초 동안 올라선 것을 베고 느리게 합니다. */
	private static final class Floor extends Run {
		private static final int TICKS = 100, EVERY = 10, RISE = 5, SIZE = 5, RANGE = 18;
		private final Vec3 forward, side, origin;
		private final Quaternionf facing, upward;
		private final Ghost[] bases = new Ghost[SIZE * SIZE], blades = new Ghost[SIZE * SIZE];

		Floor(Player owner, ServerLevel level) {
			super(owner, level);
			Direction direction = owner.getDirection();
			this.forward = vec(direction);
			this.side = vec(direction.getClockWise());
			this.origin = ground(owner);
			this.facing = turn(forward);
			// 톱날 모델은 +z로 튀어나오므로 위로 세웁니다
			this.upward = new Quaternionf(facing).rotateX((float) (-Math.PI / 2));
			for (int i = 0; i < bases.length; i++) {
				bases[i] = add(SAW_UP, cell(i, -0.9), facing, 1f);
				blades[i] = add(BLADE, cell(i, -0.9), head(upward, 0), 1f);
			}
			sound(origin, SoundEvents.PISTON_EXTEND, 1.4f, 0.9f);
		}

		/** 바라보는 곳 아래의 지면(발 디디는 높이, 칸 가운데). */
		private Vec3 ground(Player owner) {
			Vec3 point = owner.pick(RANGE, 1f, false).getLocation().subtract(owner.getLookAngle().scale(0.05));
			BlockPos pos = BlockPos.containing(point);
			for (int i = 0; i < 12 && level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty(); i++)
				pos = pos.below();
			for (int i = 0; i < 4 && !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty(); i++)
				pos = pos.above();
			return Vec3.atBottomCenterOf(pos);
		}

		private Vec3 cell(int i, double y) {
			return origin.add(side.scale(i % SIZE - SIZE / 2)).add(forward.scale(i / SIZE - SIZE / 2)).add(0, y, 0);
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > TICKS)
				return false;
			// 올라오고, 끝날 때 가라앉습니다. 다 올라오면 케이스 윗면이 바닥에서 살짝 나옵니다.
			double open = Math.min(1, Math.min(age, TICKS - age) / (double) RISE);
			double y = -0.9 + 0.65 * open;
			if (age <= RISE + 1 || age >= TICKS - RISE)
				for (int i = 0; i < bases.length; i++) {
					place(bases[i], cell(i, y), facing, 1f);
					place(blades[i], cell(i, y), head(upward, 0), 1f);
				}
			for (int n = 0; n < 3; n++)
				Fx.burst(level, Registrations.SPARK.get(), cell(level.random.nextInt(bases.length), 0.5), 2, 0.2, 0.12);
			if (age >= RISE && age % EVERY == 0) {
				strike(new AABB(cell(0, 0), cell(bases.length - 1, 0)).inflate(0.5, 0, 0.5).expandTowards(0, 1.0, 0), target -> {
					target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1), owner);
					if (count(target))
						hurt(target, DrillerConfig.DAMAGE.get(Skill.FLOOR).get());
				});
				sound(origin, SoundEvents.GRINDSTONE_USE, 1f, 1.8f);
			}
			return true;
		}
	}

	/**
	 * Create 나무 공장: 가운데 베어링이 섀시 팔 넷을 돌립니다. 톱 팔 둘이 밑동을 베고, 뒤따르는 배치기 팔 둘이 그 자리에
	 * 묘목을 다시 심습니다. 흙 위에서 자란 나무만 베므로 원목 건축물은 남습니다.
	 */
	private static final class Farm extends Run {
		private static final int TICKS = 120, ARMS = 4, CHASSIS_LENGTH = 5, RADIUS = 7;
		private static final double SPEED = Math.PI * 2 / 60, END = CHASSIS_LENGTH + 1;
		private final Vec3 centre;
		private final BlockPos middle;
		private final Ghost[][] beams = new Ghost[ARMS][CHASSIS_LENGTH];
		private final Ghost[] heads = new Ghost[ARMS], tools = new Ghost[ARMS], poles = new Ghost[ARMS];
		/** 다시 심을 자리와 묘목. */
		private final Map<BlockPos, Block> stumps = new LinkedHashMap<>();

		Farm(Player owner, ServerLevel level) {
			super(owner, level);
			this.middle = owner.blockPosition();
			this.centre = Vec3.atCenterOf(middle);
			add(BEARING, centre, new Quaternionf(), 1f);
			for (int i = 0; i < ARMS; i++) {
				for (int k = 0; k < CHASSIS_LENGTH; k++)
					beams[i][k] = add(CHASSIS, centre, new Quaternionf(), 1f);
				heads[i] = add(saws(i) ? SAW : DEPLOYER, centre, new Quaternionf(), 1f);
				if (saws(i))
					tools[i] = add(BLADE, centre, new Quaternionf(), 1f);
				else {
					tools[i] = add(HAND, centre, new Quaternionf(), 1f);
					poles[i] = add(HAND_POLE, centre, new Quaternionf(), 1f);
				}
			}
			sound(centre, SoundEvents.PISTON_EXTEND, 1.4f, 0.8f);
		}

		/** 0, 2번 팔은 톱, 1, 3번 팔은 배치기(톱보다 90도 뒤). */
		private static boolean saws(int arm) {
			return arm % 2 == 0;
		}

		private static double angle(int arm, int tick) {
			return tick * SPEED - arm * Math.PI * 2 / ARMS;
		}

		@Override
		boolean step() {
			if (!owner.isAlive() || ++age > TICKS) {
				stumps.forEach(this::plant);
				return false;
			}
			double open = Math.min(1, age / 8.0);
			for (int i = 0; i < ARMS; i++) {
				double a = angle(i, age);
				Vec3 out = new Vec3(Math.sin(a), 0, Math.cos(a));
				Quaternionf along = turn(out), ahead = turn(new Vec3(Math.cos(a), 0, -Math.sin(a)));
				double lift = saws(i) ? 0 : 1;
				for (int k = 0; k < CHASSIS_LENGTH; k++)
					place(beams[i][k], centre.add(out.scale((k + 1) * open)).add(0, lift, 0), along, 1f);
				Vec3 end = centre.add(out.scale(END * open)).add(0, lift, 0);
				if (saws(i)) {
					place(heads[i], end, ahead, 1f);
					place(tools[i], end, head(ahead, 0), 1f);
					Fx.burst(level, Registrations.SPARK.get(), end.add(ahead.transform(new Vector3f(0, 0, 0.6f)).x, 0,
						ahead.transform(new Vector3f(0, 0, 0.6f)).z), 3, 0.2, 0.12);
					sweep(i, this::fellColumn);
				} else {
					Quaternionf down = new Quaternionf(ahead).rotateX((float) (Math.PI / 2));
					place(heads[i], end, ahead, 1f);
					place(poles[i], end.add(0, -0.3, 0), head(down, 0), 1f);
					place(tools[i], end.add(0, -0.3, 0), head(down, 0), 1f);
					sweep(i, this::plantColumn);
				}
			}
			if (age % 6 == 1) {
				strike(new AABB(centre, centre).inflate(RADIUS, 1.5, RADIUS), target -> {
					Vec3 away = target.position().subtract(centre).multiply(1, 0, 1);
					if (away.length() > RADIUS || !swept(away.x, away.z) || !sees(target) || !count(target))
						return;
					hurt(target, DrillerConfig.DAMAGE.get(Skill.FARM).get());
					push(target, new Vec3(away.z, 0, -away.x).normalize().scale(0.35).add(0, 0.15, 0));
				});
				sound(centre, SoundEvents.GRINDSTONE_USE, 0.8f, 1.1f);
			}
			return true;
		}

		/** 지난 6틱 동안 톱 팔이 지나간 방향인지. */
		private boolean swept(double x, double z) {
			for (int i = 0; i < ARMS; i += 2)
				if (behind(Math.atan2(x, z), angle(i, age)) < SPEED * 6 + 0.15)
					return true;
			return false;
		}

		/** 각도 b에서 거꾸로 얼마나 돌아야 a인지(0 이상 2π 미만). */
		private static double behind(double a, double b) {
			double d = (b - a) % (Math.PI * 2);
			return d < 0 ? d + Math.PI * 2 : d;
		}

		/** 이번 틱에 팔이 지나간 칸들. */
		private void sweep(int arm, BiConsumer<Integer, Integer> column) {
			double now = angle(arm, age);
			for (int x = -RADIUS; x <= RADIUS; x++)
				for (int z = -RADIUS; z <= RADIUS; z++) {
					double r = Math.sqrt(x * x + z * z);
					if (r > 0 && r <= RADIUS + 0.5 && behind(Math.atan2(x, z), now) < SPEED)
						column.accept(x, z);
				}
		}

		private void fellColumn(int x, int z) {
			for (int y = -1; y <= 2; y++) {
				BlockPos pos = middle.offset(x, y, z);
				if (!level.getBlockState(pos).is(BlockTags.LOGS) || !breakable(pos))
					continue;
				BlockPos base = trunkBase(pos);
				if (!level.getBlockState(base.below()).is(BlockTags.DIRT))
					return;
				Map<BlockPos, Block> trunks = new LinkedHashMap<>(); // 2×2 나무는 네 칸 모두
				for (BlockPos near : BlockPos.betweenClosed(base.offset(-1, 0, -1), base.offset(1, 0, 1))) {
					Block sapling = sapling(level.getBlockState(near));
					if (sapling != null && level.getBlockState(near.below()).is(BlockTags.DIRT))
						trunks.put(near.immutable(), sapling);
				}
				if (fell(base)) {
					trunks.forEach((at, sapling) -> {
						if (level.getBlockState(at).isAir())
							stumps.put(at, sapling);
					});
					Fx.burst(level, Registrations.DUST.get(), Vec3.atCenterOf(base), 12, 0.4, 0.12);
					sound(Vec3.atCenterOf(base), SoundEvents.GRINDSTONE_USE, 1f, 0.8f);
				}
				return;
			}
		}

		private void plantColumn(int x, int z) {
			for (Iterator<Map.Entry<BlockPos, Block>> it = stumps.entrySet().iterator(); it.hasNext();) {
				var stump = it.next();
				if (stump.getKey().getX() != middle.getX() + x || stump.getKey().getZ() != middle.getZ() + z)
					continue;
				plant(stump.getKey(), stump.getValue());
				it.remove();
			}
		}

		/** 가방(방금 벤 나무에서 나온 것 포함)에 묘목이 있으면 하나 씁니다. 없어도 벤 자리는 다시 심습니다. */
		private void plant(BlockPos pos, Block sapling) {
			BlockState state = sapling.defaultBlockState();
			if (!level.getBlockState(pos).canBeReplaced() || !state.canSurvive(level, pos))
				return;
			var inventory = owner.getInventory();
			for (int i = 0; i < inventory.getContainerSize(); i++)
				if (inventory.getItem(i).is(sapling.asItem())) {
					inventory.removeItem(i, 1);
					break;
				}
			level.setBlockAndUpdate(pos, state);
			sound(Vec3.atCenterOf(pos), SoundEvents.GRASS_PLACE, 1f, 1f);
		}

		/** 원목의 이름에서 묘목을 찾습니다(oak_log → oak_sapling). 없으면 null. */
		private static Block sapling(BlockState log) {
			if (!log.is(BlockTags.LOGS))
				return null;
			ResourceLocation id = BuiltInRegistries.BLOCK.getKey(log.getBlock());
			String tree = id.getPath().replace("stripped_", "").replaceAll("_(log|wood)$", "");
			String name = tree.equals("mangrove") ? "mangrove_propagule" : tree + "_sapling";
			Block block = BuiltInRegistries.BLOCK.get(new ResourceLocation(id.getNamespace(), name));
			return block instanceof SaplingBlock ? block : null;
		}
	}
}
