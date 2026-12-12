package com.ysh061109.steamblaster;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.joml.Vector3f;

import com.ysh061109.steamblaster.net.Network;
import com.ysh061109.steamblaster.net.StatePacket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The skill, modelled on a real Create level 9 steam boiler: a 3x3 block of fluid tanks, nine blaze burners underneath,
 * mechanical pumps at the side for water, and steam engines on top. As in Create, the boiler's level is the lowest of
 * its heat (burners), its water (pumps) and its maximum (9). Extra steam engines do not add power; they only need
 * at least one.
 *
 * Player builds, quickly, before time runs out (21 slots):
 *   top 3x3     - steam engines (need at least 1)
 *   bottom 3x3  - blaze burners (heat, 1 level each, up to 9)
 *   left column - mechanical pumps (water, 3 levels each, up to 3)
 * Nothing is placed in the world: everything is item display entities plus {@link VirtualSolids}.
 */
@Mod.EventBusSubscriber(modid = SteamBlaster.ID)
public final class Blaster {
	public static final int SLOTS = 21;
	public static final int ENGINE = 0, BURNER = 1, PUMP = 2;
	/** Spacing of the grid; the boiler is 3 cells wide and tall, like the 3x3 footprint of a level 9 boiler. */
	private static final double CELL = 0.42;
	private static final float REACH = 0.25f;
	private static final int COMBO_WINDOW = 24;
	/** A combo this long before the blast adds a quarter more damage. */
	private static final int BOOST_COMBO = 4;
	private static final double BOOST = 1.25;
	private static final int MAX_LEVEL = 9, WATER_PER_PUMP = 3;

	/** Slot centres on the sheet (u, v): engines above the boiler, burners below, pumps on the left. */
	private static final double[][] MOUNTS = mounts();
	private static final String[] ITEMS = {"create:steam_engine", "create:blaze_burner", "create:mechanical_pump"};
	private static final int[] GLOW = {0xFFB030, 0xFF5A1A, 0x40C0FF};
	private static final double[][] TANKS = tanks();

	private static final Map<UUID, Run> RUNS = new HashMap<>();
	private static final Map<UUID, Long> COOLDOWN_UNTIL = new HashMap<>();

	/** One player's running build. */
	public static final class Run {
		public final Player player;
		public final ServerLevel level;
		public final Plane plane;
		public final Vec3 anchor;
		public final int ticksTotal;
		public int ticksLeft, streak, maxStreak, hits, lastBuild = -1000, age;
		public final boolean[] built = new boolean[SLOTS];
		final Ghost[] parts = new Ghost[SLOTS], mounts = new Ghost[SLOTS];
		final List<Ghost> tanks = new ArrayList<>();
		final List<Integer> order = new ArrayList<>();

		Run(Player player, Plane plane) {
			this.player = player;
			this.level = (ServerLevel) player.level();
			this.plane = plane;
			this.anchor = player.position();
			this.ticksTotal = Config.TIME_SECONDS.get() * 20;
			this.ticksLeft = ticksTotal;
		}

		public int builtCount() {
			int n = 0;
			for (boolean b : built)
				n += b ? 1 : 0;
			return n;
		}

		/** How many built parts are of this kind. */
		public int count(int kind) {
			int n = 0;
			for (int i = 0; i < SLOTS; i++)
				n += built[i] && kindOf(i) == kind ? 1 : 0;
			return n;
		}

		/**
		 * Create's rule: the boiler's level is the lowest of its heat, its water and its maximum. Engines share
		 * that power, so more engines do not add to it; at least one is needed.
		 */
		public int engineLevel() {
			if (count(ENGINE) == 0)
				return 0;
			return Math.min(MAX_LEVEL, Math.min(count(BURNER), WATER_PER_PUMP * count(PUMP)));
		}

		/** Where the blast goes off: the middle of the boiler. */
		public Vec3 centre() {
			return plane.at(0, 0);
		}
	}

	private Blaster() {}

	private static double[][] tanks() {
		double[][] out = new double[9][];
		int i = 0;
		for (int row = 1; row >= -1; row--)
			for (int col = -1; col <= 1; col++)
				out[i++] = new double[] {col * CELL, row * CELL};
		return out;
	}

	private static double[][] mounts() {
		double[][] out = new double[SLOTS][];
		int i = 0;
		for (int row = 2; row <= 4; row++)          // engines, above the boiler
			for (int col = -1; col <= 1; col++)
				out[i++] = new double[] {col * CELL, row * CELL};
		for (int row = -2; row >= -4; row--)        // blaze burners, below the boiler
			for (int col = -1; col <= 1; col++)
				out[i++] = new double[] {col * CELL, row * CELL};
		for (int row = 1; row >= -1; row--)         // pumps, on the left of the boiler
			out[i++] = new double[] {-2 * CELL, row * CELL};
		return out;
	}

	private static int kindOf(int slot) {
		return slot < 9 ? ENGINE : slot < 18 ? BURNER : PUMP;
	}

	public static double[] mount(int slot) {
		return MOUNTS[slot];
	}

	public static int kind(int slot) {
		return kindOf(slot);
	}

	// ------------------------------------------------------------------ rules

	private static boolean is(ItemStack stack, String id) {
		ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
		return key.toString().equals(id);
	}

	public static boolean isEngine(ItemStack stack) {
		return is(stack, "create:steam_engine");
	}

	private static boolean has(Player player, String id) {
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++)
			if (is(inventory.getItem(i), id))
				return true;
		return false;
	}

	/** A fluid tank, a blaze burner and a mechanical pump in the inventory; they are needed, never used up. */
	public static boolean hasMaterials(Player player) {
		return has(player, "create:fluid_tank") && has(player, "create:blaze_burner")
			&& has(player, "create:mechanical_pump");
	}

	public static Run run(Player player) {
		return RUNS.get(player.getUUID());
	}

	public static long cooldownTicks(Player player) {
		return Math.max(0, COOLDOWN_UNTIL.getOrDefault(player.getUUID(), 0L) - player.level().getGameTime());
	}

	public static void resetCooldown(Player player) {
		COOLDOWN_UNTIL.remove(player.getUUID());
	}

	// ------------------------------------------------------------------ start

	public static boolean start(Player player) {
		if (RUNS.containsKey(player.getUUID()) || !isEngine(player.getMainHandItem()))
			return false;
		long wait = cooldownTicks(player);
		if (wait > 0) {
			say(player, Component.translatable("steamblaster.cooldown", (wait + 19) / 20).withStyle(ChatFormatting.RED));
			return false;
		}
		if (!hasMaterials(player)) {
			say(player, Component.translatable("steamblaster.materials").withStyle(ChatFormatting.RED));
			return false;
		}
		Plane flat = Plane.facing(Vec3.ZERO, player.getYRot());
		Vec3 eye = player.getEyePosition();
		HitResult wall = player.level().clip(new ClipContext(eye, eye.add(flat.forward().scale(5.4)),
			ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		double distance = wall.getType() == HitResult.Type.MISS ? 4.4
			: Math.max(2.4, wall.getLocation().distanceTo(eye) - 0.7);
		Plane plane = Plane.facing(eye.add(flat.forward().scale(distance)).add(0, 0.5, 0), player.getYRot());

		Run run = new Run(player, plane);
		for (double[] tank : TANKS)
			run.tanks.add(Ghost.spawn(run.level, plane.at(tank[0], tank[1]), "create:fluid_tank", new Vector3f(),
				plane.rotation(0), cube(0.42f)));
		for (int i = 0; i < SLOTS; i++)
			run.mounts[i] = mount(run, i);
		RUNS.put(player.getUUID(), run);
		publishSolids(run);
		play(player, Sounds.START.get(), 1f);
		Particles.burst(run.level, Particles.STEAM.get(), plane.at(0, 0), 20, 0.7, 0.05);
		send(run, StatePacket.RUNNING);
		return true;
	}

	/** A faint placeholder showing what goes in this slot. */
	private static Ghost mount(Run run, int slot) {
		Ghost ghost = Ghost.spawn(run.level, run.plane.at(MOUNTS[slot][0], MOUNTS[slot][1]), ITEMS[kindOf(slot)],
			new Vector3f(), run.plane.rotation(0), cube(0.3f));
		ghost.glow(0x66CCFF);
		return ghost;
	}

	// ------------------------------------------------------------------ playing

	/** A use-key press while building; the angles are the ones the player saw when pressing. */
	public static void click(Player player, float yRot, float xRot) {
		Run run = player == null ? null : run(player);
		if (run == null)
			return;
		double[] aim = run.plane.aim(player.getEyePosition(), Vec3.directionFromRotation(xRot, yRot));
		if (aim == null)
			return;
		int best = -1;
		double bestDistance = REACH;
		for (int i = 0; i < SLOTS; i++) {
			if (run.built[i])
				continue;
			double d = Math.hypot(aim[0] - MOUNTS[i][0], aim[1] - MOUNTS[i][1]);
			if (d < bestDistance) {
				bestDistance = d;
				best = i;
			}
		}
		if (best >= 0)
			build(run, best);
	}

	/** Public so that tests can build without aiming. */
	public static void build(Run run, int slot) {
		if (run.built[slot])
			return;
		// builds in quick succession make a combo
		run.streak = run.age - run.lastBuild <= COMBO_WINDOW ? run.streak + 1 : 1;
		run.maxStreak = Math.max(run.maxStreak, run.streak);
		run.lastBuild = run.age;
		run.built[slot] = true;
		run.order.add(slot);
		int kind = kindOf(slot);
		Vec3 at = run.plane.at(MOUNTS[slot][0], MOUNTS[slot][1]);
		if (run.mounts[slot] != null) {
			run.mounts[slot].remove();
			run.mounts[slot] = null;
		}
		Ghost part = Ghost.spawn(run.level, at, ITEMS[kind], new Vector3f(), run.plane.rotation(0), cube(0.12f));
		part.move(new Vector3f(), run.plane.rotation(0), cube(0.4f), 4); // pops up to full size
		part.glow(GLOW[kind]);
		run.parts[slot] = part;
		play(run.player, run.streak >= 3 ? Sounds.COMBO.get() : Sounds.BUILD.get(),
			0.85f + 0.06f * run.builtCount());
		Particles.burst(run.level, Particles.SPARK.get(), at, 10, 0.2, 0.08);
		Particles.burst(run.level, Particles.STEAM.get(), at, 6, 0.15, 0.04);
		publishSolids(run);
		if (run.builtCount() == SLOTS)
			detonate(run);
		else
			send(run, StatePacket.RUNNING);
	}

	/** Time is up, or everything is built: the blast, as big as the boiler's power. */
	public static void detonate(Run run) {
		int power = run.engineLevel();
		if (power <= 0) {
			fizzle(run);
			return;
		}
		finish(run, StatePacket.SUCCESS, Config.COOLDOWN_SECONDS.get());
		double boost = run.maxStreak >= BOOST_COMBO ? BOOST : 1.0;
		Blast.explode(run.level, run.player, run.centre(), power, boost);
	}

	public static void fizzle(Run run) {
		finish(run, StatePacket.FAIL, Config.FAIL_COOLDOWN_SECONDS.get());
		play(run.player, Sounds.FIZZLE.get(), 1f);
		Particles.burst(run.level, Particles.SMOKE.get(), run.centre(), 14, 0.4, 0.03);
	}

	/** Stops without a blast, e.g. when the player walks off or lets go of the engine. */
	public static void cancel(Player player) {
		Run run = run(player);
		if (run != null)
			fizzle(run);
	}

	private static void finish(Run run, int phase, int cooldownSeconds) {
		RUNS.remove(run.player.getUUID());
		COOLDOWN_UNTIL.put(run.player.getUUID(), run.level.getGameTime() + cooldownSeconds * 20L);
		close(run);
		send(run, phase);
	}

	private static void close(Run run) {
		for (Ghost g : run.tanks)
			g.remove();
		for (int i = 0; i < SLOTS; i++) {
			if (run.parts[i] != null)
				run.parts[i].remove();
			if (run.mounts[i] != null)
				run.mounts[i].remove();
		}
		VirtualSolids.set(run.player.getUUID(), List.of());
		Network.sendSolids(run.level, run.player.getUUID(), List.of());
	}

	/** One hit by another player knocks the latest part off once enough of them landed. */
	public static void hit(Player player) {
		Run run = run(player);
		if (run == null)
			return;
		int needed = Config.HITS_TO_DISTURB.get();
		if (++run.hits >= needed) {
			run.hits = 0;
			if (!run.order.isEmpty()) {
				int slot = run.order.remove(run.order.size() - 1);
				run.built[slot] = false;
				if (run.parts[slot] != null) {
					run.parts[slot].remove();
					run.parts[slot] = null;
				}
				run.mounts[slot] = mount(run, slot);
				Particles.burst(run.level, Particles.SMOKE.get(), run.plane.at(MOUNTS[slot][0], MOUNTS[slot][1]), 8,
					0.2, 0.04);
				publishSolids(run);
			}
			play(player, Sounds.SHAKE.get(), 1f);
			say(player, Component.translatable("steamblaster.disturbed").withStyle(ChatFormatting.RED));
		} else if (run.hits == needed - 1) {
			play(player, Sounds.WHISTLE.get(), 1.3f);
			say(player, Component.translatable("steamblaster.warning").withStyle(ChatFormatting.YELLOW));
		}
		send(run, StatePacket.RUNNING);
	}

	public static void tick(Player player) {
		Run run = run(player);
		if (run == null)
			return;
		if (!player.isAlive() || player.isSpectator() || !isEngine(player.getMainHandItem())
			|| player.level() != run.level || player.position().distanceToSqr(run.anchor) > 16) {
			fizzle(run);
			return;
		}
		run.age++;
		if (run.age - run.lastBuild > COMBO_WINDOW && run.streak != 0) {
			run.streak = 0;
			send(run, StatePacket.RUNNING);
		}
		if (--run.ticksLeft <= 0) {
			detonate(run);
			return;
		}
		if (run.ticksLeft == 24)
			play(player, Sounds.WHISTLE.get(), 1f);
		if (run.ticksLeft <= 60 && run.ticksLeft % 20 == 0)
			play(player, Sounds.TICK.get(), 1f + (60 - run.ticksLeft) / 120f);
		if (run.age % 6 == 0)
			for (int i = 0; i < SLOTS; i++)
				if (run.built[i] && kindOf(i) == ENGINE)
					Particles.burst(run.level, Particles.STEAM.get(),
						run.plane.at(MOUNTS[i][0], MOUNTS[i][1] + 0.3), 1, 0.05, 0.03);
	}

	// ------------------------------------------------------------------ solids

	private static AABB box(Vec3 centre, double half) {
		return new AABB(centre.x - half, centre.y - half, centre.z - half, centre.x + half, centre.y + half,
			centre.z + half);
	}

	private static void publishSolids(Run run) {
		List<AABB> boxes = new ArrayList<>();
		for (double[] tank : TANKS)
			boxes.add(box(run.plane.at(tank[0], tank[1]), CELL / 2));
		for (int i = 0; i < SLOTS; i++)
			if (run.built[i])
				boxes.add(box(run.plane.at(MOUNTS[i][0], MOUNTS[i][1]), 0.18));
		VirtualSolids.set(run.player.getUUID(), boxes);
		Network.sendSolids(run.level, run.player.getUUID(), boxes);
	}

	// ------------------------------------------------------------------ plumbing

	private static void send(Run run, int phase) {
		if (run.player instanceof ServerPlayer p)
			Network.sendTo(p, packet(run, phase));
	}

	private static StatePacket packet(Run run, int phase) {
		int level = run.engineLevel();
		return new StatePacket(phase, run.ticksLeft, run.ticksTotal, run.builtCount(), SLOTS, level, run.streak,
			run.hits, Config.HITS_TO_DISTURB.get(), (int) cooldownTicks(run.player),
			(int) Math.round(Blast.radius(level) * 10), (int) Math.round(Blast.damage(level) * 10),
			run.count(ENGINE), run.count(BURNER), run.count(PUMP));
	}

	private static void say(Player player, Component message) {
		player.displayClientMessage(message, true);
	}

	private static void play(Player player, SoundEvent sound, float pitch) {
		player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 0.8f, pitch);
	}

	private static Vector3f cube(float size) {
		return new Vector3f(size, size, size);
	}

	// ------------------------------------------------------------------ events

	@SubscribeEvent
	public static void onUse(PlayerInteractEvent.RightClickItem event) {
		Player player = event.getEntity();
		if (player.level().isClientSide || event.getHand() != InteractionHand.MAIN_HAND
			|| !isEngine(event.getItemStack()) || player.isSpectator()
			|| player.pick(player.isCreative() ? 5 : 4.5, 1f, false).getType() != HitResult.Type.MISS)
			return;
		if (!start(player))
			return;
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
		if (event.phase != TickEvent.Phase.END)
			return;
		if (!event.player.level().isClientSide) {
			tick(event.player);
			VirtualSolids.resolve(event.player);
		}
	}

	@SubscribeEvent
	public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
		if (event.getEntity() instanceof ServerPlayer player)
			Network.sendAllSolids(player);
	}

	@SubscribeEvent
	public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
		cancel(event.getEntity());
	}

	@SubscribeEvent
	public static void onStopping(ServerStoppingEvent event) {
		for (Run run : new ArrayList<>(RUNS.values()))
			close(run);
		RUNS.clear();
		COOLDOWN_UNTIL.clear();
		VirtualSolids.clear();
	}
}
