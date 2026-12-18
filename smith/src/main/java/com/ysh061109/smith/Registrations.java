package com.ysh061109.smith;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import com.ysh061109.smith.item.BenchItem;
import com.ysh061109.smith.item.ForgedWeapon;

public final class Registrations {
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, SmithMod.ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SmithMod.ID);

	public static final RegistryObject<Item> BENCH = ITEMS.register("portable_bench", () -> new BenchItem(new Item.Properties().stacksTo(1)));
	public static final Map<Weapon, RegistryObject<Item>> WEAPONS = new EnumMap<>(Weapon.class);

	static {
		for (Weapon weapon : Weapon.values())
			WEAPONS.put(weapon, ITEMS.register(weapon.id, () -> new ForgedWeapon(weapon, new Item.Properties().durability(weapon.durability))));
	}

	public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main",
		() -> CreativeModeTab.builder()
			.title(Component.translatable("itemGroup.smith"))
			.icon(() -> BENCH.get().getDefaultInstance())
			.displayItems((params, output) -> {
				output.accept(BENCH.get());
				WEAPONS.values().forEach(w -> output.accept(w.get()));
			})
			.build());

	private Registrations() {}

	public static void register(IEventBus bus) {
		ITEMS.register(bus);
		TABS.register(bus);
	}
}
