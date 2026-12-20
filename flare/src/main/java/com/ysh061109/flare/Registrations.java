package com.ysh061109.flare;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import com.ysh061109.flare.entity.Drone;
import com.ysh061109.flare.entity.FlareShot;
import com.ysh061109.flare.item.DroneCallerItem;
import com.ysh061109.flare.item.FlareGunItem;

public final class Registrations {
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, FlareMod.ID);
	private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, FlareMod.ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, FlareMod.ID);

	public static final RegistryObject<Item> FLARE_GUN = ITEMS.register("flare_gun", () -> new FlareGunItem(new Item.Properties().stacksTo(1)));
	public static final RegistryObject<Item> FLARE_SHELL = ITEMS.register("flare_shell", () -> new Item(new Item.Properties().stacksTo(64)));
	public static final RegistryObject<Item> DRONE_CALLER = ITEMS.register("drone_caller", () -> new DroneCallerItem(new Item.Properties().stacksTo(1)));
	/** 드론의 겉모습(던져진 물체처럼 그립니다). 아이템 자체는 창고에 넣지 않습니다. */
	/** 드론 렌더러가 몸체와 프로펠러를 따로 그리기 위한 모델용 아이템(창고에는 넣지 않음). */
	public static final RegistryObject<Item> DRONE_BODY = ITEMS.register("drone_body", () -> new Item(new Item.Properties().stacksTo(1)));
	public static final RegistryObject<Item> DRONE_PROP = ITEMS.register("drone_prop", () -> new Item(new Item.Properties().stacksTo(1)));
	public static final RegistryObject<Item> DRONE_CORE = ITEMS.register("drone_core", () -> new Item(new Item.Properties().stacksTo(1)));

	public static final RegistryObject<EntityType<FlareShot>> FLARE_SHOT = ENTITIES.register("flare_shot",
		() -> EntityType.Builder.<FlareShot>of(FlareShot::new, MobCategory.MISC).sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10).build("flare_shot"));
	public static final RegistryObject<EntityType<Drone>> DRONE = ENTITIES.register("drone",
		() -> EntityType.Builder.<Drone>of(Drone::new, MobCategory.MISC).sized(0.7F, 0.35F).clientTrackingRange(8).updateInterval(2).build("drone"));

	public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main",
		() -> CreativeModeTab.builder()
			.title(Component.translatable("itemGroup.flare"))
			.icon(() -> FLARE_GUN.get().getDefaultInstance())
			.displayItems((params, output) -> {
				output.accept(FLARE_GUN.get());
				output.accept(FLARE_SHELL.get());
				output.accept(DRONE_CALLER.get());
			})
			.build());

	private Registrations() {}

	public static void register(IEventBus bus) {
		ITEMS.register(bus);
		ENTITIES.register(bus);
		TABS.register(bus);
	}

	public static void attributes(EntityAttributeCreationEvent event) {
		event.put(DRONE.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, Drone.HEALTH).add(Attributes.MOVEMENT_SPEED, 0.3D).build());
	}
}
