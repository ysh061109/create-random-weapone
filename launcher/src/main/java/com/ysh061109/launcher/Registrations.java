package com.ysh061109.launcher;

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

import com.ysh061109.launcher.entity.MissileShot;
import com.ysh061109.launcher.item.MissileLauncherItem;

public final class Registrations {
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, LauncherMod.ID);
	private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, LauncherMod.ID);
	private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, LauncherMod.ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, LauncherMod.ID);

	public static final RegistryObject<Item> LAUNCHER = ITEMS.register("missile_launcher", () -> new MissileLauncherItem(new Item.Properties().stacksTo(1)));
	public static final RegistryObject<Item> MISSILE = ITEMS.register("missile", () -> new Item(new Item.Properties().stacksTo(16)));

	public static final RegistryObject<Item> NUKE = ITEMS.register("nuke_missile", () -> new Item(new Item.Properties().stacksTo(1)));

	public static final RegistryObject<SimpleParticleType> FIRE = PARTICLES.register("fire", () -> new SimpleParticleType(true));
	public static final RegistryObject<SimpleParticleType> SMOKE = PARTICLES.register("smoke", () -> new SimpleParticleType(true));
	public static final RegistryObject<SimpleParticleType> CORE = PARTICLES.register("core", () -> new SimpleParticleType(true));
	public static final RegistryObject<SimpleParticleType> MARK = PARTICLES.register("mark", () -> new SimpleParticleType(true));
	public static final RegistryObject<SimpleParticleType> DOT = PARTICLES.register("dot", () -> new SimpleParticleType(true));
	public static final RegistryObject<SimpleParticleType> SPARK = PARTICLES.register("spark", () -> new SimpleParticleType(true));
	public static final RegistryObject<SimpleParticleType> FLAME = PARTICLES.register("flame", () -> new SimpleParticleType(true));
	public static final RegistryObject<SimpleParticleType> TRAIL = PARTICLES.register("trail", () -> new SimpleParticleType(true));

	public static final RegistryObject<EntityType<MissileShot>> MISSILE_SHOT = ENTITIES.register("missile_shot",
		() -> EntityType.Builder.<MissileShot>of(MissileShot::new, MobCategory.MISC).sized(0.4F, 0.4F).clientTrackingRange(12).updateInterval(1).fireImmune().build("missile_shot"));

	public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main",
		() -> CreativeModeTab.builder()
			.title(Component.translatable("itemGroup.launcher"))
			.icon(() -> LAUNCHER.get().getDefaultInstance())
			.displayItems((params, output) -> {
				output.accept(LAUNCHER.get());
				output.accept(MISSILE.get());
				output.accept(NUKE.get());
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
