package com.ysh061109.conductor;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import com.ysh061109.conductor.armor.ConductorArmorMaterial;
import com.ysh061109.conductor.item.ControllerItem;

/** 이 모드가 추가하는 모든 것. */
public final class Registrations {
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, Conductor.ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Conductor.ID);

	/** 기관사 모자: 머리에 쓰는 방제 모자. 텍스처는 armor 레이어로 그립니다. */
	public static final RegistryObject<ArmorItem> CONDUCTOR_HAT = ITEMS.register("conductor_hat",
		() -> new ArmorItem(ConductorArmorMaterial.INSTANCE, ArmorItem.Type.HELMET, new Item.Properties()));

	/** 기차 조종기: 우클릭하면 레일이 깔리고 기차에 올라 돌진합니다. */
	public static final RegistryObject<Item> CONTROLLER = ITEMS.register("train_controller",
		() -> new ControllerItem(new Item.Properties().stacksTo(1)));

	public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main",
		() -> CreativeModeTab.builder()
			.title(Component.translatable("itemGroup.conductor"))
			.icon(() -> CONTROLLER.get().getDefaultInstance())
			.displayItems((params, output) -> {
				output.accept(CONDUCTOR_HAT.get());
				output.accept(CONTROLLER.get());
			})
			.build());

	private Registrations() {}

	public static void register(IEventBus bus) {
		ITEMS.register(bus);
		TABS.register(bus);
	}
}
