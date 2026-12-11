package com.ysh061109.randomweapon;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.content.equipment.potatoCannon.PotatoCannonItem;
import com.ysh061109.randomweapon.net.Network;
import com.ysh061109.randomweapon.net.SpinPacket;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Right click: a slot machine picks an enchantment for the potato cannon you carry. */
public class EnchantChipItem extends Item {

	private static final class Pending {
		final EnchantRoll.Pick pick;
		int ticksLeft;

		Pending(EnchantRoll.Pick pick, int ticksLeft) {
			this.pick = pick;
			this.ticksLeft = ticksLeft;
		}
	}

	/** One spin per player at a time. */
	private static final Map<UUID, Pending> PENDING = new HashMap<>();

	public EnchantChipItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack chip = player.getItemInHand(hand);
		if (level.isClientSide)
			return InteractionResultHolder.success(chip);

		int slot = findCannon(player, hand);
		if (slot < 0)
			return fail(player, chip, "randomweapon.chip.no_cannon");

		if (PENDING.containsKey(player.getUUID()))
			return fail(player, chip, "randomweapon.chip.busy");
		ItemStack cannon = cannonOf(player.getInventory().getItem(slot));
		List<EnchantRoll.Option> options = EnchantRoll.available(cannon);
		if (options.isEmpty())
			return fail(player, chip, "randomweapon.chip.maxed");

		if (!player.getAbilities().instabuild)
			chip.shrink(1);
		boolean ticket = Reels.takeTicket(player);
		List<EnchantRoll.Pick> stops = Reels.plan(() -> EnchantRoll.draw(cannon, options, player.getRandom()),
			ticket ? 0 : Reels.misses(player.getRandom()));
		EnchantRoll.Pick winner = stops.get(stops.size() - 1);
		int duration = Reels.duration(stops);
		PENDING.put(player.getUUID(), new Pending(winner, duration));
		player.getCooldowns().addCooldown(this, duration + 40);
		if (player instanceof ServerPlayer serverPlayer)
			Network.sendTo(serverPlayer, new SpinPacket(EnchantRoll.reelIcons(options),
				stops.stream().map(EnchantRoll.Pick::icon).toList(), duration, 0,
				winner.option().get().getFullname(winner.level()), winner.tier().ordinal(), ticket));
		return InteractionResultHolder.consume(chip);
	}

	/** Counts down to the moment the reels match on the player's screen. */
	static void tick(Player player) {
		Pending pending = PENDING.get(player.getUUID());
		if (pending != null && --pending.ticksLeft <= 0)
			finish(player);
	}

	/**
	 * Hands out the enchantment that is still spinning, if there is one. Without a cannon to put it on (it was
	 * dropped, or the player died) it waits for one.
	 */
	public static void finish(Player player) {
		Pending pending = PENDING.get(player.getUUID());
		if (pending == null || !player.isAlive())
			return;
		int slot = findCannon(player, InteractionHand.OFF_HAND);
		if (slot < 0)
			return;
		Inventory inventory = player.getInventory();
		ItemStack held = inventory.getItem(slot);
		ItemStack cannon = cannonOf(held);
		EnchantRoll.apply(cannon, pending.pick);
		if (cannon != held)
			held.getTag().put(Roulette.CANNON_KEY, cannon.save(new CompoundTag()));
		inventory.setChanged();
		PENDING.remove(player.getUUID());
	}

	static void clear() {
		PENDING.clear();
	}

	/** The cannon itself, also while the roulette has turned it into a wrench. */
	private static ItemStack cannonOf(ItemStack held) {
		return Roulette.isRouletteWrench(held) ? ItemStack.of(held.getTag().getCompound(Roulette.CANNON_KEY)) : held;
	}

	private static InteractionResultHolder<ItemStack> fail(Player player, ItemStack chip, String key) {
		player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.RED), true);
		return InteractionResultHolder.fail(chip);
	}

	/** The cannon in the other hand first, then any in the inventory. */
	private static int findCannon(Player player, InteractionHand hand) {
		Inventory inventory = player.getInventory();
		int offhand = inventory.getContainerSize() - 1;
		int other = hand == InteractionHand.MAIN_HAND ? offhand : inventory.selected;
		if (Roulette.isRouletteItem(inventory.getItem(other)))
			return other;
		for (int i = 0; i < inventory.getContainerSize(); i++)
			if (Roulette.isRouletteItem(inventory.getItem(i)))
				return i;
		return -1;
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.randomweapon.enchant_chip.tooltip").withStyle(ChatFormatting.GRAY));
	}
}
