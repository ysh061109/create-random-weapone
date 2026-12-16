package com.ysh061109.architect;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** The one tool the job needs: hold it and right-click to bring up the blueprint picker. */
public final class Items {
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, Architect.ID);
	private static final DeferredRegister<CreativeModeTab> TABS =
		DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Architect.ID);

	public static final RegistryObject<Item> BLUEPRINT_CANNON =
		ITEMS.register("blueprint_cannon", () -> new BlueprintCannonItem(new Item.Properties().stacksTo(1)));

	/** Only ever drawn in the air by the build; not in the creative tab. */
	public static final RegistryObject<Item> BLUEPRINT_SHEET =
		ITEMS.register("blueprint_sheet", () -> new Item(new Item.Properties()));

	public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
		.title(Component.translatable("itemGroup.architect"))
		.icon(() -> BLUEPRINT_CANNON.get().getDefaultInstance())
		.displayItems((params, output) -> output.accept(BLUEPRINT_CANNON.get()))
		.build());

	private Items() {}

	public static void register(IEventBus bus) {
		ITEMS.register(bus);
	}

	public static void registerTab(IEventBus bus) {
		TABS.register(bus);
	}
}
