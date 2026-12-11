package com.ysh061109.randomweapon;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class Items {
	private static final DeferredRegister<Item> REGISTRY =
		DeferredRegister.create(ForgeRegistries.ITEMS, RandomWeapon.ID);

	public static final RegistryObject<Item> ENCHANT_CHIP = REGISTRY.register("enchant_chip",
		() -> new EnchantChipItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));

	public static final RegistryObject<Item> AMMO_MAGNET = REGISTRY.register("ammo_magnet",
		() -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)) {
			@Override
			public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
				tooltip.add(Component.translatable("item.randomweapon.ammo_magnet.tooltip")
					.withStyle(ChatFormatting.GRAY));
			}
		});

	/** Used up by the next spin to make all three reels match at once. */
	public static final RegistryObject<Item> JACKPOT_TICKET = REGISTRY.register("jackpot_ticket",
		() -> new Item(new Item.Properties().stacksTo(64).rarity(Rarity.EPIC)) {
			@Override
			public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
				tooltip.add(Component.translatable("item.randomweapon.jackpot_ticket.tooltip")
					.withStyle(ChatFormatting.GRAY));
			}

			@Override
			public boolean isFoil(ItemStack stack) {
				return true;
			}
		});

	private Items() {}

	public static void register(IEventBus bus) {
		REGISTRY.register(bus);
		bus.addListener(Items::addToTabs);
	}

	private static void addToTabs(BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey() == CreativeModeTabs.COMBAT || event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES)
		{
			event.accept(ENCHANT_CHIP);
			event.accept(AMMO_MAGNET);
			event.accept(JACKPOT_TICKET);
		}
	}
}
