package com.ysh061109.wrenchpuzzle;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.ysh061109.wrenchpuzzle.net.ChargesPacket;
import com.ysh061109.wrenchpuzzle.net.MenuPacket;
import com.ysh061109.wrenchpuzzle.net.Network;
import com.ysh061109.wrenchpuzzle.net.StatePacket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Who is solving what, and the rules around it. */
@Mod.EventBusSubscriber(modid = WrenchPuzzle.ID)
public final class Puzzles {
	private static final String SIZE_KEY = "WrenchPuzzleSize";
	private static final Map<UUID, Session> SESSIONS = new HashMap<>();
	/** A solved puzzle waiting for the player to choose: store it, or release it now. One at a time. */
	/** Solved puzzles, banked instead of fired at once, oldest first. */
	private static final Map<UUID, Deque<StoredCharge>> CHARGES = new HashMap<>();
	/** A banked attack that is winding up to launch. */
	private static final Map<UUID, Pending> PENDING = new HashMap<>();

	/** A solved puzzle's contraption, kept for release whenever the player wants it. */
	private record StoredCharge(double damage, List<Part> parts, PuzzleType type, int rpm) {}

	private static final class Pending {
		final Player player;
		final StoredCharge charge;
		int ticksLeft;

		Pending(Player player, StoredCharge charge, int ticksLeft) {
			this.player = player;
			this.charge = charge;
			this.ticksLeft = ticksLeft;
		}
	}
	/** Puzzles solved in a row; a failure starts it again. */
	private static final Map<UUID, Integer> STREAKS = new HashMap<>();

	private Puzzles() {}

	private static boolean is(ItemStack stack, String... ids) {
		ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
		for (String id : ids)
			if (key.toString().equals(id))
				return true;
		return false;
	}

	public static boolean isWrench(ItemStack stack) {
		return is(stack, "create:wrench");
	}

	/** At least one gearbox and one shaft; they are only needed, never used up. */
	public static boolean hasMaterials(Player player) {
		Inventory inventory = player.getInventory();
		boolean gearbox = false, shaft = false;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			gearbox |= is(stack, "create:gearbox", "create:vertical_gearbox");
			shaft |= is(stack, "create:shaft");
		}
		return gearbox && shaft;
	}

	public static Session session(Player player) {
		return SESSIONS.get(player.getUUID());
	}

	public static Size size(Player player) {
		return Size.values()[Math.floorMod(player.getPersistentData().getInt(SIZE_KEY), Size.values().length)];
	}

	public static int streak(Player player) {
		return STREAKS.getOrDefault(player.getUUID(), 0);
	}

	/** Every two wins in a row raise the size by one step, up to large. */
	public static Size ramp(Size base, int streak) {
		if (!Config.DIFFICULTY_RAMP.get())
			return base;
		return Size.values()[Math.min(Size.LARGE.ordinal(), base.ordinal() + Math.min(2, streak / 2))];
	}

	/** There is no cooldown any more: a new puzzle can start right away. */
	public static long cooldownTicks(Player player) {
		return 0;
	}

	public static void resetCooldown(Player player) {}

	/** The skill: a random puzzle appears in front of the player. */
	public static boolean start(Player player) {
		return start(player, pick(player.getRandom()), ramp(size(player), streak(player)));
	}

	/** The puzzle the settings ask for: one fixed puzzle, or a weighted draw. */
	public static PuzzleType pick(net.minecraft.util.RandomSource random) {
		return pick(random, Config.mode(), Config.WEIGHT_PIPES.get(), Config.WEIGHT_DEMOLISH.get(), Config.WEIGHT_SPEED.get());
	}

	/** The pick itself, with the settings passed in so it can be tested without touching the shared config. */
	public static PuzzleType pick(net.minecraft.util.RandomSource random, Config.Mode mode, int wPipes, int wDemolish, int wSpeed) {
		switch (mode) {
			case PIPES:
				return PuzzleType.PIPES;
			case DEMOLISH:
				return PuzzleType.DEMOLISH;
			case SPEED:
				return PuzzleType.SPEED;
			default:
				break;
		}
		int[] weights = {wPipes, wDemolish, wSpeed};
		int total = weights[0] + weights[1] + weights[2];
		if (total <= 0)
			return PuzzleType.values()[random.nextInt(PuzzleType.values().length)];
		int roll = random.nextInt(total);
		for (int i = 0; i < weights.length; i++) {
			if (roll < weights[i])
				return PuzzleType.values()[i];
			roll -= weights[i];
		}
		return PuzzleType.PIPES;
	}

	public static boolean start(Player player, PuzzleType type, Size size) {
		if (SESSIONS.containsKey(player.getUUID()) || !isWrench(player.getMainHandItem()))
			return false;
		if (!hasMaterials(player))
			return false;
		// 2.4 blocks ahead, closer if there is a wall
		Plane flat = Plane.facing(Vec3.ZERO, player.getYRot());
		Vec3 eye = player.getEyePosition().add(0, -0.1, 0);
		HitResult wall = player.level().clip(new net.minecraft.world.level.ClipContext(eye,
			eye.add(flat.forward().scale(2.9)), net.minecraft.world.level.ClipContext.Block.COLLIDER,
			net.minecraft.world.level.ClipContext.Fluid.NONE, player));
		double distance = wall.getType() == HitResult.Type.MISS ? 2.4
			: Math.max(1.1, wall.getLocation().distanceTo(eye) - 0.5);
		Plane plane = Plane.facing(eye.add(flat.forward().scale(distance)), player.getYRot());

		Session session = switch (type) {
			case PIPES -> new PipeSession(player, size, plane);
			case DEMOLISH -> new DemolishSession(player, size, plane);
			case SPEED -> new SpeedSession(player, size, plane);
		};
		SESSIONS.put(player.getUUID(), session);
		session.publishSolids();
		play(player, Sounds.START.get(), 1f);
		Vec3 front = session.plane.center();
		Particles.burst(session.level, Particles.SPARK.get(), front, 18, 0.7, 0.06);
		send(session, StatePacket.RUNNING);
		return true;
	}

	/** A use-key press while solving; the angles are the ones the player saw when pressing. */
	public static void click(Player player, float yRot, float xRot, boolean sneaking) {
		Session session = session(player);
		if (session == null)
			return;
		double[] aim = session.plane.aim(player.getEyePosition(), Vec3.directionFromRotation(xRot, yRot));
		if (aim != null && session.click(aim[0], aim[1], sneaking))
			changed(session);
	}

	public static void release(Player player, int value) {
		Session session = session(player);
		release(player, value, session == null ? 0 : session.direction());
	}

	public static void release(Player player, int value, int row) {
		Session session = session(player);
		if (session != null && session.release(value, row))
			changed(session);
	}

	private static void changed(Session session) {
		session.publishSolids();
		if (session.solved())
			succeed(session);
		else
			send(session, StatePacket.RUNNING);
	}

	private static void succeed(Session session) {
		Player player = session.player;
		List<Part> contraption = session.contraption();
		int streak = STREAKS.merge(player.getUUID(), 1, Integer::sum);
		end(session, StatePacket.SUCCESS, Config.COOLDOWN_SECONDS.get());
		play(player, Sounds.SUCCESS.get(), 1f);
		particles(player, Particles.SPARK.get(), 22, 0.25);
		double bonus = streakBonus(streak);
		bank(player, session.size.damage() * (1 + bonus), contraption, session.type(), session.effectRpm(), bonus);
	}

	/** A small damage bonus that grows with every puzzle solved in a row (4% each, up to 20% by default). */
	public static double streakBonus(int streak) {
		return Math.min(Config.STREAK_BONUS_MAX.get() / 100.0, Config.STREAK_BONUS_PERCENT.get() / 100.0 * Math.max(0, streak - 1));
	}

	/** Solving a puzzle no longer fires at once: it is banked, to release with a later right-click. */
	private static void bank(Player player, double damage, List<Part> contraption, PuzzleType type, int rpm, double bonus) {
		UUID id = player.getUUID();
		Deque<StoredCharge> deque = CHARGES.computeIfAbsent(id, k -> new ArrayDeque<>());
		int cap = Config.CHARGE_CAP.get();
		if (cap > 0 && deque.size() >= cap)
			deque.pollFirst(); // the oldest makes room for the new one
		deque.addLast(new StoredCharge(damage, contraption, type, rpm));
		play(player, Sounds.BANK.get(), 1f);
		Component capText = cap > 0 ? Component.literal(String.valueOf(cap)) : Component.translatable("wrenchpuzzle.unlimited");
		say(player, bonus > 0
			? Component.translatable("wrenchpuzzle.banked_bonus", deque.size(), capText, Math.round(bonus * 100))
			: Component.translatable("wrenchpuzzle.banked", deque.size(), capText));
		sendCharges(player);
	}

	public static int charges(Player player) {
		Deque<StoredCharge> deque = CHARGES.get(player.getUUID());
		return deque == null ? 0 : deque.size();
	}

	/** Releases the oldest stored attack. */
	public static boolean releaseBanked(Player player) {
		UUID id = player.getUUID();
		if (PENDING.containsKey(id))
			return false;
		Deque<StoredCharge> deque = CHARGES.get(id);
		if (deque == null || deque.isEmpty())
			return false;
		StoredCharge charge = deque.pollFirst();
		if (deque.isEmpty())
			CHARGES.remove(id);
		windUp(player, charge);
		return true;
	}

	/** A banked attack fires the very moment it is released, with no wind-up delay. */
	private static void windUp(Player player, StoredCharge charge) {
		play(player, Sounds.CHARGE.get(), 1f);
		particles(player, Particles.SPARK.get(), 14, 0.3);
		say(player, Component.translatable("wrenchpuzzle.releasing"));
		Vec3 origin = player.getEyePosition();
		Vec3 direction = Vec3.directionFromRotation(player.getXRot(), player.getYRot());
		Flight.launch(player, charge.damage(), charge.parts(), origin, direction, charge.type(), charge.rpm());
		sendCharges(player);
	}

	/** Right-click with nothing running opens the menu: store (solve a puzzle) or release a kept attack. */
	public static boolean hasChoice(Player player) {
		return true;
	}

	public static void openMenu(ServerPlayer player) {
		int flags = (hasMaterials(player) ? MenuPacket.HAS_PARTS : 0) | (ToolSkills.hasDrill(player) ? MenuPacket.HAS_DRILL : 0)
			| (ToolSkills.hasSaw(player) ? MenuPacket.HAS_SAW : 0);
		Network.sendTo(player, new MenuPacket(charges(player), Config.CHARGE_CAP.get(), flags));
	}

	/** The player's pick in the menu: store starts a puzzle (its solution is kept), release fires the oldest kept attack. */
	public static void menuAction(Player player, int action) {
		switch (action) {
			case MenuPacket.STORE -> start(player);
			case MenuPacket.RELEASE -> {
				if (hasMaterials(player))
					releaseBanked(player);
			}
			case MenuPacket.DRILL, MenuPacket.BULLDOZE, MenuPacket.SAW -> ToolSkills.use(player, action);
			default -> { }
		}
	}

	/**
	 * Counts every wind-up down and fires the ones that are done; driven by the world tick, like {@link Flight},
	 * so it runs whether or not a puzzle is active and whatever kind of player is holding the charge.
	 */
	private static void tickAllPending() {
		for (var it = PENDING.entrySet().iterator(); it.hasNext();) {
			Pending pending = it.next().getValue();
			Player player = pending.player;
			if (!player.isAlive()) {
				it.remove();
				continue;
			}
			if (--pending.ticksLeft <= 0) {
				it.remove();
				Vec3 origin = player.getEyePosition();
				Vec3 direction = Vec3.directionFromRotation(player.getXRot(), player.getYRot());
				Flight.launch(player, pending.charge.damage(), pending.charge.parts(), origin, direction, pending.charge.type(), pending.charge.rpm());
			} else if (pending.ticksLeft % 3 == 0) {
				particles(player, Particles.SPARK.get(), 2, 0.15); // visible while it winds up, so it can be dodged
			}
			sendCharges(player);
		}
	}

	private static void sendCharges(Player player) {
		if (!(player instanceof ServerPlayer serverPlayer))
			return;
		Pending pending = PENDING.get(player.getUUID());
		Network.sendTo(serverPlayer, new ChargesPacket(charges(player), Config.CHARGE_CAP.get(),
			pending == null ? 0 : Math.max(0, pending.ticksLeft), 0));
	}

	public static void fail(Player player) {
		Session session = session(player);
		if (session == null)
			return;
		STREAKS.remove(player.getUUID());
		end(session, StatePacket.FAIL, Config.FAIL_COOLDOWN_SECONDS.get());
		play(player, Sounds.FAIL.get(), 1f);
		particles(player, Particles.SMOKE.get(), 16, 0.03);
	}

	private static void end(Session session, int phase, int cooldownSeconds) {
		SESSIONS.remove(session.player.getUUID());
		session.close();
		send(session, phase);
	}

	/** One hit by another player. Enough of them mess the puzzle up; the hit before that warns. */
	public static void hit(Player player) {
		Session session = session(player);
		if (session == null)
			return;
		int needed = Config.HITS_TO_DISTURB.get();
		if (++session.hits >= needed) {
			session.hits = 0;
			session.disturbed++;
			session.disturb(player.getRandom());
			session.publishSolids();
			play(player, Sounds.SHAKE.get(), 1f);
			particles(player, Particles.WARN.get(), 1, 0);
			particles(player, Particles.SMOKE.get(), 6, 0.03);
			say(player, Component.translatable("wrenchpuzzle.disturbed").withStyle(ChatFormatting.RED));
		} else if (session.hits == needed - 1) {
			play(player, Sounds.WARN.get(), 1f);
			particles(player, Particles.WARN.get(), 1, 0);
			say(player, Component.translatable("wrenchpuzzle.warning").withStyle(ChatFormatting.YELLOW));
		}
		send(session, StatePacket.RUNNING);
	}

	public static void tick(Player player) {
		Session session = session(player);
		if (session == null)
			return;
		if (!player.isAlive() || player.isSpectator() || !isWrench(player.getMainHandItem())
			|| player.level() != session.level || player.position().distanceToSqr(session.anchor) > 16
			|| (!session.waiting() && --session.ticksLeft <= 0)) {
			fail(player);
			return;
		}
		session.tick();
	}

	private static void send(Session session, int phase) {
		if (session.player instanceof ServerPlayer player)
			Network.sendTo(player, new StatePacket(phase, session.type().ordinal(), session.size.ordinal(),
				session.ticksLeft, session.ticksTotal, session.hits, Config.HITS_TO_DISTURB.get(), session.round(),
				session.rounds(), session.target(), session.size.tolerance(), (session.grabbed() ? 1 : 0) | (session.waiting() ? 2 : 0),
				(int) cooldownTicks(player), streak(player), session.direction()));
	}

	private static void particles(Player player, ParticleOptions particle, int count, double speed) {
		if (player.level() instanceof ServerLevel level)
			Particles.burst(level, particle, player.position().add(0, 1.2, 0), count, 0.4, speed);
	}

	private static void say(Player player, Component message) {
		player.displayClientMessage(message, true);
	}

	private static void play(Player player, net.minecraft.sounds.SoundEvent sound, float pitch) {
		player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 0.8f, pitch);
	}

	// ------------------------------------------------------------------ events

	/** Right click with the wrench at nothing in reach: start. Sneaking: change the size. */
	@SubscribeEvent
	public static void onUse(PlayerInteractEvent.RightClickItem event) {
		Player player = event.getEntity();
		if (player.level().isClientSide || event.getHand() != InteractionHand.MAIN_HAND
			|| !isWrench(event.getItemStack()) || player.isSpectator()
			|| player.pick(player.isCreative() ? 5 : 4.5, 1f, false).getType() != HitResult.Type.MISS)
			return;
		// without a gearbox and a shaft (and nothing banked) the wrench is just Create's wrench: no message, no menu
		if (!hasMaterials(player) && !ToolSkills.hasDrill(player) && !ToolSkills.hasSaw(player) && session(player) == null)
			return;
		if (player.isShiftKeyDown()) {
			Size next = size(player).next();
			player.getPersistentData().putInt(SIZE_KEY, next.ordinal());
			say(player, Component.translatable("wrenchpuzzle.size", Component.translatable(
				"wrenchpuzzle.size." + next.ordinal()), next.grid, (int) next.damage() / 2));
			play(player, Sounds.GRAB.get(), 0.8f + 0.2f * next.ordinal());
		} else if (session(player) == null && hasChoice(player) && player instanceof ServerPlayer server) {
			openMenu(server);
		} else if (!start(player)) {
			return;
		}
		event.setCancellationResult(InteractionResult.SUCCESS);
		event.setCanceled(true);
	}

	@SubscribeEvent
	public static void onHurt(LivingHurtEvent event) {
		if (event.getEntity() instanceof Player player && !player.level().isClientSide
			&& event.getSource().getEntity() instanceof Player attacker && attacker != player && event.getAmount() > 0)
			hit(player);
	}

	@SubscribeEvent
	public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
		if (event.phase == TickEvent.Phase.END && !event.player.level().isClientSide) {
			tick(event.player);
			VirtualSolids.resolve(event.player);
		}
	}

	/** The chosen size survives dying. */
	@SubscribeEvent
	public static void onClone(PlayerEvent.Clone event) {
		if (event.getOriginal().getPersistentData().contains(SIZE_KEY))
			event.getEntity().getPersistentData().putInt(SIZE_KEY, event.getOriginal().getPersistentData().getInt(SIZE_KEY));
	}

	@SubscribeEvent
	public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
		if (event.getEntity() instanceof ServerPlayer player)
			Network.sendAllSolids(player);
	}

	@SubscribeEvent
	public static void onServerTick(TickEvent.ServerTickEvent event) {
		if (event.phase == TickEvent.Phase.END) {
			Flight.tickAll();
			Aftermath.tickAll();
			ToolSkills.tickAll();
			tickAllPending();
			VirtualSolids.blockEntities(event.getServer());
		}
	}

	@SubscribeEvent
	public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
		CHARGES.remove(event.getEntity().getUUID());
		PENDING.remove(event.getEntity().getUUID());
		fail(event.getEntity());
	}

	@SubscribeEvent
	public static void onStopping(ServerStoppingEvent event) {
		SESSIONS.values().forEach(Session::close);
		SESSIONS.clear();
		STREAKS.clear();
		CHARGES.clear();
		PENDING.clear();
		Flight.clear();
		Aftermath.clear();
		ToolSkills.clear();
		VirtualSolids.clear();
	}
}
