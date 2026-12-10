package com.ysh061109.randomweapon;

import java.util.List;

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

		Inventory inventory = player.getInventory();
		ItemStack held = inventory.getItem(slot);
		boolean wrench = Roulette.isRouletteWrench(held);
		ItemStack cannon = wrench ? ItemStack.of(held.getTag().getCompound(Roulette.CANNON_KEY)) : held;

		List<EnchantRoll.Option> options = EnchantRoll.available(cannon);
		EnchantRoll.Result result = EnchantRoll.roll(cannon, player.getRandom());
		if (result == null)
			return fail(player, chip, "randomweapon.chip.maxed");
		if (wrench)
			held.getTag().put(Roulette.CANNON_KEY, cannon.save(new CompoundTag()));
		inventory.setChanged();

		if (!player.getAbilities().instabuild)
			chip.shrink(1);
		player.getCooldowns().addCooldown(this, Roulette.SPIN_TICKS + 40);
		if (player instanceof ServerPlayer serverPlayer)
			Network.sendTo(serverPlayer, new SpinPacket(
				options.stream().map(EnchantRoll.Option::icon).toList(),
				result.option().icon(), Roulette.SPIN_TICKS, 0,
				result.option().get().getFullname(result.level()), result.tier().ordinal()));
		return InteractionResultHolder.consume(chip);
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
