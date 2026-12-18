package com.ysh061109.cola;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import com.ysh061109.cola.item.ColaItem;
import com.ysh061109.cola.item.MintItem;

/** 이 모드가 추가하는 모든 것. */
public final class Registrations {
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ColaMod.ID);
	private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ColaMod.ID);
	private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, ColaMod.ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ColaMod.ID);

	public static final RegistryObject<Item> COLA = ITEMS.register("cola_bottle", () -> new ColaItem(new Item.Properties().stacksTo(16)));
	public static final RegistryObject<Item> MINT_ROLL = ITEMS.register("mint_roll", () -> new MintItem(new Item.Properties().stacksTo(16)));
	/** 연출에만 쓰이는 것들: 날아가는 뚜껑, 병 속으로 떨어지는 사탕. */
	public static final RegistryObject<Item> COLA_CAP = ITEMS.register("cola_cap", () -> new Item(new Item.Properties()));
	public static final RegistryObject<Item> MINT_CANDY = ITEMS.register("mint_candy", () -> new Item(new Item.Properties()));

	public static final RegistryObject<EntityType<ThrownCola>> THROWN_COLA = ENTITIES.register("thrown_cola",
		() -> EntityType.Builder.<ThrownCola>of(ThrownCola::new, MobCategory.MISC).sized(0.3f, 0.3f).clientTrackingRange(8)
			.updateInterval(2).build("thrown_cola"));

	public static final RegistryObject<SimpleParticleType> FOAM = PARTICLES.register("foam", () -> new SimpleParticleType(false));
	/** 코를 찌르는 탄산 안개: 작고 하얗게 번졌다 사라진다. */
	public static final RegistryObject<SimpleParticleType> MIST = PARTICLES.register("mist", () -> new SimpleParticleType(false));
	/** 병 입에서 곧게 뻗는 콜라 물줄기 방울. */
	public static final RegistryObject<SimpleParticleType> STREAM = PARTICLES.register("stream", () -> new SimpleParticleType(false));
	public static final RegistryObject<SimpleParticleType> DROP = PARTICLES.register("drop", () -> new SimpleParticleType(false));

	public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main",
		() -> CreativeModeTab.builder()
			.title(Component.translatable("itemGroup.cola"))
			.icon(() -> COLA.get().getDefaultInstance())
			.displayItems((params, output) -> {
				output.accept(COLA.get());
				output.accept(MINT_ROLL.get());
			})
			.build());

	private Registrations() {}

	public static void register(IEventBus bus) {
		ITEMS.register(bus);
		ENTITIES.register(bus);
		PARTICLES.register(bus);
		TABS.register(bus);
	}
}
