package com.ysh061109.randomweapon;

import net.minecraft.world.item.CreativeModeTabs;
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

	private Items() {}

	public static void register(IEventBus bus) {
		REGISTRY.register(bus);
		bus.addListener(Items::addToTabs);
	}

	private static void addToTabs(BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey() == CreativeModeTabs.COMBAT || event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES)
			event.accept(ENCHANT_CHIP);
	}
}
