package com.ysh061109.randomweapon;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.content.equipment.potatoCannon.PotatoCannonItem;
import com.ysh061109.randomweapon.net.Network;
import com.ysh061109.randomweapon.net.SpinPacket;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

/** Server side roulette. One timer per player; every potato cannon they carry shows the same result. */
public final class Roulette {
	public static final String AMMO_KEY = "RandomWeaponAmmo";
	public static final String CANNON_KEY = "RandomWeaponCannon";
	public static final ResourceLocation WRENCH_ID = new ResourceLocation("create", "wrench");
	public static final int SPIN_TICKS = 60;

	/** {@code id} is the ammo item, or {@link #WRENCH_ID}. {@code roll} tells one spin from the next. */
	public record Result(ResourceLocation id, long roll) {
		public Result(ResourceLocation id) {
			this(id, ThreadLocalRandom.current().nextLong());
		}

		public boolean isWrench() {
			return WRENCH_ID.equals(id);
		}
	}

	private static final class State {
		int ticksLeft = SPIN_TICKS;
		Result current;
		Result pending;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private Roulette() {}

	public static boolean isRouletteWrench(ItemStack stack) {
		return stack.hasTag() && stack.getTag().contains(CANNON_KEY)
			&& WRENCH_ID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
	}

	public static boolean isRouletteItem(ItemStack stack) {
		return stack.getItem() instanceof PotatoCannonItem || isRouletteWrench(stack);
	}

	public static void forget(UUID player) {
		STATES.remove(player);
	}

	public static void clear() {
		STATES.clear();
	}

	public static void tick(Player player) {
		if (player.isSpectator() || !player.isAlive() || !carriesRouletteItem(player))
			return; // the timer pauses, so dropping the cannon cannot be used to reroll

		State state = STATES.computeIfAbsent(player.getUUID(), id -> new State());
		state.ticksLeft--;

		if (state.pending == null && state.ticksLeft <= SPIN_TICKS) {
			List<ResourceLocation> pool = pool(player);
			state.pending = roll(pool, player.getRandom(), Config.WRENCH_CHANCE.get());
			if (state.pending != null && player instanceof ServerPlayer serverPlayer)
				Network.sendTo(serverPlayer, new SpinPacket(reelItems(pool), state.pending.id(),
					Math.max(1, state.ticksLeft), intervalTicks(), null, Tier.of(state.pending.id()).ordinal()));
		}

		if (state.ticksLeft <= 0) {
			if (state.pending != null) {
				state.current = state.pending;
				state.pending = null;
				apply(player, state.current);
				onResult(player, state.current);
			}
			state.ticksLeft = intervalTicks();
		} else if (state.current != null) {
			apply(player, state.current); // newly picked up cannons follow the current result
		}
	}

	private static int intervalTicks() {
		return Config.INTERVAL_SECONDS.get() * 20;
	}

	private static boolean carriesRouletteItem(Player player) {
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++)
			if (isRouletteItem(inventory.getItem(i)))
				return true;
		return false;
	}

	/** Every item the potato cannon can fire in this world, whichever mod or datapack added it. */
	public static List<ResourceLocation> allAmmo(Level level) {
		return level.registryAccess().registryOrThrow(CreateRegistries.POTATO_PROJECTILE_TYPE).stream()
			.flatMap(type -> type.items().stream())
			.map(holder -> holder.value())
			.filter(item -> item != Items.AIR)
			.map(BuiltInRegistries.ITEM::getKey)
			.distinct()
			.sorted()
			.toList();
	}

	/** The ammo the roulette picks from. */
	public static List<ResourceLocation> pool(Player player) {
		List<? extends String> disabled = Config.DISABLED_AMMO.get();
		return allAmmo(player.level()).stream()
			.filter(id -> !disabled.contains(id.toString()))
			.toList();
	}

	private static Result roll(List<ResourceLocation> pool, RandomSource random, double wrenchChance) {
		if (pool.isEmpty() || random.nextDouble() < wrenchChance)
			return wrenchChance > 0 ? new Result(WRENCH_ID) : null;
		return new Result(pool.get(random.nextInt(pool.size())));
	}

	private static List<ResourceLocation> reelItems(List<ResourceLocation> pool) {
		List<ResourceLocation> items = new ArrayList<>(pool);
		items.add(WRENCH_ID);
		return items;
	}

	/** Turns every roulette item in the inventory into the given result. Safe to call repeatedly. */
	public static void apply(Player player, Result result) {
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (!isRouletteItem(stack))
				continue;
			boolean wrench = isRouletteWrench(stack);

			if (result.isWrench()) {
				if (!wrench)
					inventory.setItem(i, toWrench(stack));
				continue;
			}

			ItemStack cannon = wrench ? ItemStack.of(stack.getTag().getCompound(CANNON_KEY)) : stack;
			if (Magazine.load(cannon, result) || wrench)
				inventory.setItem(i, cannon);
		}
	}

	private static ItemStack toWrench(ItemStack cannon) {
		ItemStack wrench = new ItemStack(BuiltInRegistries.ITEM.get(WRENCH_ID));
		wrench.enchant(Enchantments.SHARPNESS, 5);
		wrench.getOrCreateTag().put(CANNON_KEY, cannon.save(new CompoundTag()));
		return wrench;
	}

	/** Reload cooldown reset, plus particles that other players can see too. */
	private static void onResult(Player player, Result result) {
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++)
			if (inventory.getItem(i).getItem() instanceof PotatoCannonItem cannon)
				player.getCooldowns().removeCooldown(cannon);

		if (!(player.level() instanceof ServerLevel level))
			return;
		double x = player.getX(), y = player.getY() + 1.2, z = player.getZ();
		ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(result.id()));
		level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, icon), x, y + 0.9, z, 20, 0.25, 0.2, 0.25, 0.08);
		level.sendParticles(ParticleTypes.ENCHANT, x, y + 0.6, z, 40, 0.5, 0.5, 0.5, 0.5);
		if (Tier.of(result.id()) == Tier.LEGENDARY)
			level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, x, y, z, 60, 0.4, 0.6, 0.4, 0.35);
		else
			level.sendParticles(ParticleTypes.FIREWORK, x, y + 0.8, z, 15, 0.2, 0.2, 0.2, 0.08);
	}
}
