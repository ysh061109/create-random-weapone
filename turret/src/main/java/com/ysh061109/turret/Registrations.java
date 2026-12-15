package com.ysh061109.turret;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import com.ysh061109.turret.armor.EngineerArmorItem;
import com.ysh061109.turret.block.TurretBlock;
import com.ysh061109.turret.block.TurretBlockEntity;
import com.ysh061109.turret.entity.GatlingBulletEntity;
import com.ysh061109.turret.entity.RocketEntity;
import com.ysh061109.turret.item.DeployerItem;

/** 이 모드가 추가하는 모든 것을 한곳에 모아 둡니다. */
public final class Registrations {
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, Turret.ID);
	private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, Turret.ID);
	private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
		DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Turret.ID);
	private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Turret.ID);
	private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, Turret.ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Turret.ID);

	public static final RegistryObject<Item> DEPLOYER =
		ITEMS.register("deployer", () -> new DeployerItem(new Item.Properties().stacksTo(1)));

	public static final RegistryObject<Block> GATLING_TURRET_BLOCK =
		BLOCKS.register("gatling_turret", () -> new TurretBlock(TurretKind.GATLING));
	public static final RegistryObject<Block> MLRS_TURRET_BLOCK =
		BLOCKS.register("mlrs_turret", () -> new TurretBlock(TurretKind.MLRS));

	public static final RegistryObject<Item> GATLING_TURRET =
		ITEMS.register("gatling_turret", () -> new BlockItem(GATLING_TURRET_BLOCK.get(), new Item.Properties()));
	public static final RegistryObject<Item> MLRS_TURRET =
		ITEMS.register("mlrs_turret", () -> new BlockItem(MLRS_TURRET_BLOCK.get(), new Item.Properties()));

	/** 탄약: 기관포는 탄환, MLRS는 로켓. */
	public static final RegistryObject<Item> GATLING_ROUND = ITEMS.register("gatling_round", () -> new Item(new Item.Properties()));
	public static final RegistryObject<Item> MLRS_ROCKET = ITEMS.register("mlrs_rocket", () -> new Item(new Item.Properties()));

	/** 공병 복장. */
	public static final RegistryObject<ArmorItem> ENGINEER_HELMET = ITEMS.register("engineer_helmet",
		() -> new EngineerArmorItem(ArmorItem.Type.HELMET, new Item.Properties()));
	public static final RegistryObject<ArmorItem> ENGINEER_CHESTPLATE = ITEMS.register("engineer_chestplate",
		() -> new EngineerArmorItem(ArmorItem.Type.CHESTPLATE, new Item.Properties()));
	public static final RegistryObject<ArmorItem> ENGINEER_LEGGINGS = ITEMS.register("engineer_leggings",
		() -> new EngineerArmorItem(ArmorItem.Type.LEGGINGS, new Item.Properties()));
	public static final RegistryObject<ArmorItem> ENGINEER_BOOTS = ITEMS.register("engineer_boots",
		() -> new EngineerArmorItem(ArmorItem.Type.BOOTS, new Item.Properties()));

	public static final RegistryObject<BlockEntityType<TurretBlockEntity>> TURRET_BE = BLOCK_ENTITIES.register("turret",
		() -> BlockEntityType.Builder.of(TurretBlockEntity::new, GATLING_TURRET_BLOCK.get(), MLRS_TURRET_BLOCK.get()).build(null));

	/** 기관포 탄환. */
	public static final RegistryObject<EntityType<GatlingBulletEntity>> GATLING_BULLET_ENTITY = ENTITIES.register("gatling_bullet",
		() -> EntityType.Builder.<GatlingBulletEntity>of(GatlingBulletEntity::new, MobCategory.MISC)
			.sized(0.25F, 0.25F).clientTrackingRange(8).updateInterval(2).build("gatling_bullet"));

	/** MLRS 로켓. */
	public static final RegistryObject<EntityType<RocketEntity>> ROCKET_ENTITY = ENTITIES.register("mlrs_rocket",
		() -> EntityType.Builder.<RocketEntity>of(RocketEntity::new, MobCategory.MISC)
			.sized(0.4F, 0.4F).clientTrackingRange(8).updateInterval(2).build("mlrs_rocket"));

	/** 폭발과 발사 연출용 파티클. 모두 이 모드의 텍스처를 씁니다. */
	public static final RegistryObject<SimpleParticleType> BURST = PARTICLES.register("burst", () -> new SimpleParticleType(false));
	public static final RegistryObject<SimpleParticleType> SMOKE = PARTICLES.register("smoke", () -> new SimpleParticleType(false));
	public static final RegistryObject<SimpleParticleType> SPARK = PARTICLES.register("spark", () -> new SimpleParticleType(false));

	public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main",
		() -> CreativeModeTab.builder()
			.title(Component.translatable("itemGroup.turret"))
			.icon(() -> DEPLOYER.get().getDefaultInstance())
			.displayItems((params, output) -> {
				output.accept(DEPLOYER.get());
				output.accept(GATLING_TURRET.get());
				output.accept(MLRS_TURRET.get());
				output.accept(GATLING_ROUND.get());
				output.accept(MLRS_ROCKET.get());
				output.accept(ENGINEER_HELMET.get());
				output.accept(ENGINEER_CHESTPLATE.get());
				output.accept(ENGINEER_LEGGINGS.get());
				output.accept(ENGINEER_BOOTS.get());
			})
			.build());

	private Registrations() {}

	public static void register(IEventBus bus) {
		ITEMS.register(bus);
		BLOCKS.register(bus);
		BLOCK_ENTITIES.register(bus);
		ENTITIES.register(bus);
		PARTICLES.register(bus);
		TABS.register(bus);
	}
}
