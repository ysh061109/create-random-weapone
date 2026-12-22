package com.ysh061109.driller;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import com.ysh061109.driller.item.DrillItem;
import com.ysh061109.driller.item.SawItem;

public final class Registrations {
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, DrillerMod.ID);
	private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, DrillerMod.ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, DrillerMod.ID);

	public static final RegistryObject<Item> DRILL = ITEMS.register("power_drill", () -> new DrillItem(new Item.Properties().stacksTo(1)));
	public static final RegistryObject<Item> SAW = ITEMS.register("circular_saw", () -> new SawItem(new Item.Properties().stacksTo(1)));
	/** 회전 톱날 스킬에서 몸 둘레를 도는 날. 모양을 보여 주기 위한 아이템입니다. */
	public static final RegistryObject<Item> BLADE = ITEMS.register("saw_blade", () -> new Item(new Item.Properties()));

	public static final RegistryObject<SimpleParticleType> SPARK = PARTICLES.register("spark", () -> new SimpleParticleType(true));
	public static final RegistryObject<SimpleParticleType> SMOKE = PARTICLES.register("smoke", () -> new SimpleParticleType(true));
	public static final RegistryObject<SimpleParticleType> DUST = PARTICLES.register("dust", () -> new SimpleParticleType(true));

	public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main",
		() -> CreativeModeTab.builder()
			.title(Component.translatable("itemGroup.driller"))
			.icon(() -> DRILL.get().getDefaultInstance())
			.displayItems((params, output) -> {
				output.accept(DRILL.get());
				output.accept(SAW.get());
				output.accept(BLADE.get());
			})
			.build());

	private Registrations() {}

	public static void register(IEventBus bus) {
		ITEMS.register(bus);
		PARTICLES.register(bus);
		TABS.register(bus);
	}
}
