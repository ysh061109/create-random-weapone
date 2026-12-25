package com.ysh061109.stoker;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 화부의 등 장비: 기계팔 둘. 오른팔은 블레이즈 버너를 들고(무기), 왼팔은 케이크를 먹입니다. 화부는 불에 타지 않습니다.
 */
public final class Pack {
	private static final double S = 0.66, B = 0.46;
	private static final Map<UUID, Pack> ALL = new HashMap<>();
	private static final List<Projectile> THROW_BACK = new ArrayList<>();
	private static final String CAUGHT = "stoker_caught";

	private final Player owner;
	private final ServerLevel level;
	private final Rig rig;
	private final Arm right, left;
	private final Burner burner;
	private final Ghost cake;
	private Arm.Pose rightPose, leftPose;
	private Vec3 aim;
	private int aimTicks, feed = -1, age;
	private long seetheUntil, catchAt;
	private Vec3 catchPoint;
	private int catching;

	private Pack(Player owner, ServerLevel level) {
		this.owner = owner;
		this.level = level;
		this.rig = new Rig(level, owner);
		right = new Arm(rig, false);
		left = new Arm(rig, false);
		burner = new Burner(rig);
		cake = rig.add(Tools.CAKE);
		// 남에게는 서버가 알아서 알려 주지만, 태우고 있는 본인에게는 직접 알려야 합니다
		if (owner instanceof net.minecraft.server.level.ServerPlayer server && server.connection != null)
			server.connection.send(new net.minecraft.network.protocol.game.ClientboundSetPassengersPacket(owner));
	}

	public static Pack of(Player player) {
		return ALL.get(player.getUUID());
	}

	public static boolean seething(Player player) {
		Pack pack = of(player);
		return pack != null && pack.seething();
	}

	public boolean seething() {
		return level.getGameTime() < seetheUntil;
	}

	public Rig rig() {
		return rig;
	}

	/** 지금부터 ticks 동안 오른팔이 버너를 앞으로 내밀어 그 방향을 겨눕니다. */
	public void aim(Vec3 direction, int ticks) {
		aim = direction;
		aimTicks = ticks;
	}

	/** 왼팔이 케이크를 집어 버너에 넣습니다. 다 넣으면 초가열. */
	public void feed() {
		feed = 0;
		level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.8f, 1.7f);
	}

	private void seethe() {
		int ticks = StokerConfig.SEETHE_SECONDS.get() * 20;
		seetheUntil = level.getGameTime() + ticks;
		if (owner instanceof net.minecraft.server.level.ServerPlayer server)
			com.ysh061109.stoker.net.Network.timer(server, Skill.values().length, ticks);
		Vec3 at = burnerMouth();
		Fx.burst(level, Registrations.BLUE.get(), at, 40, 0.3, 0.12);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.BLAZE_AMBIENT, SoundSource.PLAYERS, 1.2f, 0.7f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0f, 0.6f);
	}

	/**
	 * 자동 요격: 날아온 것을 왼팔이 낚아챕니다. 준비가 안 됐으면 false. 화살은 쏜 사람에게 되던지고,
	 * 삼지창은 (주인이 잃지 않게) 그 자리에 떨어뜨립니다.
	 */
	private boolean intercept(Projectile shot) {
		long now = level.getGameTime();
		int seconds = StokerConfig.CATCH_SECONDS.get();
		if (seconds <= 0 || now < catchAt)
			return false;
		int ticks = seconds * 20 / (seething() ? 3 : 1);
		catchAt = now + ticks;
		if (owner instanceof net.minecraft.server.level.ServerPlayer server)
			com.ysh061109.stoker.net.Network.timer(server, Skill.values().length + 1, ticks);
		catchPoint = shot.position();
		catching = 8;
		Fx.burst(level, Registrations.SPARK.get(), catchPoint, 14, 0.1, 0.25);
		level.playSound(null, catchPoint.x, catchPoint.y, catchPoint.z, SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.5f, 1.9f);
		THROW_BACK.add(shot);
		return true;
	}

	/** 막아 낸 것은 다음 틱에 되던집니다(맞은 순간의 속도는 게임이 덮어씁니다). */
	@SubscribeEvent
	public static void onServerTick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		for (Projectile shot : THROW_BACK) {
			Pack pack = shot.getPersistentData().hasUUID(CAUGHT) ? ALL.get(shot.getPersistentData().getUUID(CAUGHT)) : null;
			if (pack == null || !shot.isAlive())
				continue;
			var shooter = shot.getOwner();
			if (shot instanceof ThrownTrident || shooter == null) {
				shot.setDeltaMovement(0, -0.1, 0);
			} else {
				shot.setOwner(pack.owner);
				Vec3 from = pack.owner.getEyePosition().add(shooter.getEyePosition().subtract(pack.owner.getEyePosition()).normalize());
				shot.setPos(from);
				shot.setDeltaMovement(shooter.getBoundingBox().getCenter().subtract(from).normalize().scale(2.2));
			}
			shot.hurtMarked = true;
			shot.hasImpulse = true;
		}
		THROW_BACK.clear();
	}

	@SubscribeEvent(priority = EventPriority.LOW)
	public static void onShot(LivingAttackEvent event) {
		if (!(event.getEntity() instanceof Player player) || !event.getSource().is(DamageTypeTags.IS_PROJECTILE)
			|| !(event.getSource().getDirectEntity() instanceof Projectile shot) || shot.getOwner() == player)
			return;
		Pack pack = of(player);
		if (pack == null)
			return;
		shot.getPersistentData().putUUID(CAUGHT, player.getUUID());
		if (pack.intercept(shot))
			event.setCanceled(true);
	}

	private Vec3 forward() {
		return Vec3.directionFromRotation(0, owner.yBodyRot);
	}

	private Vec3 local(double f, double r, double u) {
		Vec3 forward = forward();
		return owner.position().add(forward.scale(f)).add(-forward.z * r, u, forward.x * r);
	}

	private Vec3 burnerCentre = Vec3.ZERO;

	/** 화염이 나가는 곳. */
	public Vec3 burnerMouth() {
		Vec3 look = aimTicks > 0 ? aim : forward();
		return burnerCentre.add(look.scale(0.4 * B / 0.55));
	}

	private void tick() {
		age++;
		boolean seething = seething();
		Vec3 rightBase = local(-0.36, 0.3, 1.0), leftBase = local(-0.36, -0.3, 1.0);
		// 오른팔: 평소에는 어깨 위로 버너를 들고, 쏠 때는 앞으로 내밉니다
		double sway = Math.sin(age * 0.1) * 0.04;
		Vec3 hold = aimTicks > 0 ? local(0.42, 0.98, 1.12) : local(-0.34, 0.62, 1.74 + sway);
		Arm.Pose target = Arm.reach(rightBase, hold, Math.PI / 2 * (aimTicks > 0 ? 0.2 : 0.85), S);
		rightPose = rightPose == null ? target : rightPose.mix(target, aimTicks > 0 ? 0.65 : 0.3);
		right.pose(rightBase, rightPose, S, 0, seething ? age * 0.5 : age * 0.12, 2);
		Vec3 tip = Arm.tip(rightBase, rightPose, S);
		burnerCentre = tip.add(0, 0.42 * B, 0);
		burner.pose(burnerCentre, aimTicks > 0 ? aim : forward(), B, aimTicks > 0, seething, level.getGameTime(), 2);
		if (aimTicks == 0) // 쏘는 동안에는 눈앞에 연기를 피우지 않습니다
			burner.flicker(level, burnerCentre, B, seething);
		if (aimTicks > 0)
			aimTicks--;

		// 왼팔: 평소에는 접고 있다가, 케이크를 허리에서 집어 버너 위로 가져갑니다
		Vec3 rest = local(-0.55, -0.62, 1.35 - sway);
		Vec3 hip = local(0.05, -0.62, 0.75), over = burnerCentre.add(0, 0.55, 0);
		Vec3 goal = rest;
		double pitch = -Math.PI / 6, grip = 0.6;
		boolean holding = false;
		if (feed >= 0) {
			feed++;
			if (feed <= 7) {
				goal = hip;
				pitch = -Math.PI / 2;
				grip = 1;
			} else if (feed <= 18) {
				goal = over;
				grip = 0;
				holding = true;
			} else if (feed == 19)
				seethe();
			if (feed > 26)
				feed = -1;
		}
		if (catching > 0) { // 요격이 먹이기보다 먼저입니다
			catching--;
			goal = catchPoint;
			pitch = 0;
			grip = catching > 5 ? 1 : 0;
			holding = false;
		}
		Arm.Pose next = Arm.reach(leftBase, goal, pitch, S);
		leftPose = leftPose == null ? next : leftPose.mix(next, catching > 0 ? 0.9 : 0.4);
		left.pose(leftBase, leftPose, S, grip, -age * 0.12, 2);
		rig.put(cake, Arm.tip(leftBase, leftPose, S), new org.joml.Quaternionf().rotationY(age * 0.2f), holding ? 0.45 : 0.001, 2);
	}

	@SubscribeEvent
	public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
		if (event.phase == TickEvent.Phase.END)
			update(event.player);
	}

	/** 장비를 달거나 벗기고 한 틱 움직입니다. */
	public static void update(Player player) {
		if (!(player.level() instanceof ServerLevel level))
			return;
		Pack pack = ALL.get(player.getUUID());
		boolean wear = player.isAlive() && !player.isInvisible() && Tools.isStoker(player) && !atPortal(player);
		if (pack != null && (!wear || pack.owner != player || pack.level != level || pack.broken())) {
			pack.rig.remove();
			ALL.remove(player.getUUID());
			pack = null;
		}
		if (wear && pack == null)
			ALL.put(player.getUUID(), pack = new Pack(player, level));
		if (pack != null)
			pack.tick();
		if (wear && player.isOnFire())
			player.clearFire();
	}

	/** 무언가를 태우고 있으면 차원문을 못 지나가므로 문 앞에서는 잠시 벗습니다. */
	private static boolean atPortal(Player player) {
		return net.minecraft.core.BlockPos.betweenClosedStream(player.getBoundingBox().inflate(0.8)).anyMatch(pos -> {
			var block = player.level().getBlockState(pos).getBlock();
			return block instanceof net.minecraft.world.level.block.NetherPortalBlock
				|| block instanceof net.minecraft.world.level.block.EndPortalBlock
				|| block instanceof net.minecraft.world.level.block.EndGatewayBlock;
		});
	}

	/** 순간이동 등으로 장비가 내렸으면 새로 답니다. */
	private boolean broken() {
		return age > 1 && rig.ghosts().stream().anyMatch(g -> !g.entity().isAlive() || g.entity().getVehicle() != owner);
	}

	/** 화부는 불과 용암에 다치지 않습니다. */
	@SubscribeEvent
	public static void onAttack(LivingAttackEvent event) {
		if (event.getEntity() instanceof Player player && event.getSource().is(DamageTypeTags.IS_FIRE) && Tools.isStoker(player))
			event.setCanceled(true);
	}

	@SubscribeEvent
	public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
		remove(event.getEntity());
	}

	/** 차원을 옮기기 전에 내려놓습니다(타고 있는 것이 있으면 옮겨 가지 못합니다). */
	@SubscribeEvent
	public static void onTravel(net.minecraftforge.event.entity.EntityTravelToDimensionEvent event) {
		if (event.getEntity() instanceof Player player)
			remove(player);
	}

	public static void remove(Player player) {
		Pack pack = ALL.remove(player.getUUID());
		if (pack != null)
			pack.rig.remove();
	}

	@SubscribeEvent
	public static void onStopping(ServerStoppingEvent event) {
		removeAll();
	}

	public static void removeAll() {
		for (Iterator<Pack> it = ALL.values().iterator(); it.hasNext();) {
			it.next().rig.remove();
			it.remove();
		}
	}
}
