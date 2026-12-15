package com.ysh061109.turret;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EquipmentSlot;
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

import com.ysh061109.turret.armor.EngineerArmorMaterial;
import com.ysh061109.turret.block.TurretBlock;
import com.ysh061109.turret.block.TurretBlockEntity;
import com.ysh061109.turret.entity.TurretBoltEntity;
import com.ysh061109.turret.item.DeployerItem;

/** Everything the mod adds to the game, in one place. */
public final class Registrations {
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, Turret.ID);
	private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, Turret.ID);
	private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
		DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Turret.ID);
	private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Turret.ID);
	private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, Turret.ID);
	private static final DeferredRegister<net.minecraft.world.item.CreativeModeTab> TABS =
		DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Turret.ID);

	public static final RegistryObject<Item> DEPLOYER =
		ITEMS.register("deployer", () -> new DeployerItem(new Item.Properties().stacksTo(1)));

	public static final RegistryObject<Block> ARROW_TURRET_BLOCK =
		BLOCKS.register("arrow_turret", () -> new TurretBlock(TurretKind.ARROW));
	public static final RegistryObject<Block> FROST_TURRET_BLOCK =
		BLOCKS.register("frost_turret", () -> new TurretBlock(TurretKind.FROST));

	public static final RegistryObject<Item> ARROW_TURRET =
		ITEMS.register("arrow_turret", () -> new BlockItem(ARROW_TURRET_BLOCK.get(), new Item.Properties()));
	public static final RegistryObject<Item> FROST_TURRET =
		ITEMS.register("frost_turret", () -> new BlockItem(FROST_TURRET_BLOCK.get(), new Item.Properties()));

	/** Ammo: the bolt for the arrow turret, the shard for the frost turret. */
	public static final RegistryObject<Item> TURRET_BOLT = ITEMS.register("turret_bolt", () -> new Item(new Item.Properties()));
	public static final RegistryObject<Item> FROST_SHARD = ITEMS.register("frost_shard", () -> new Item(new Item.Properties()));

	/** The engineer outfit. */
	public static final RegistryObject<ArmorItem> ENGINEER_HELMET = ITEMS.register("engineer_helmet",
		() -> new ArmorItem(EngineerArmorMaterial.INSTANCE, EquipmentSlot.HEAD, new Item.Properties()));
	public static final RegistryObject<ArmorItem> ENGINEER_CHESTPLATE = ITEMS.register("engineer_chestplate",
		() -> new ArmorItem(EngineerArmorMaterial.INSTANCE, EquipmentSlot.CHEST, new Item.Properties()));
	public static final RegistryObject<ArmorItem> ENGINEER_LEGGINGS = ITEMS.register("engineer_leggings",
		() -> new ArmorItem(EngineerArmorMaterial.INSTANCE, EquipmentSlot.LEGS, new Item.Properties()));
	public static final RegistryObject<ArmorItem> ENGINEER_BOOTS = ITEMS.register("engineer_boots",
		() -> new ArmorItem(EngineerArmorMaterial.INSTANCE, EquipmentSlot.FEET, new Item.Properties()));

	public static final RegistryObject<BlockEntityType<TurretBlockEntity>> TURRET_BE = BLOCK_ENTITIES.register("turret",
		() -> BlockEntityType.Builder.of(TurretBlockEntity::new, ARROW_TURRET_BLOCK.get(), FROST_TURRET_BLOCK.get()).build(null));

	public static final RegistryObject<EntityType<TurretBoltEntity>> TURRET_BOLT_ENTITY = ENTITIES.register("turret_bolt",
		() -> EntityType.Builder.<TurretBoltEntity>of(TurretBoltEntity::new, MobCategory.MISC)
			.sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(20).build("turret_bolt"));

	/** The frost turret's shot: a drifting snowflake, drawn from the mod's own texture. */
	public static final RegistryObject<SimpleParticleType> FROST_FLAKE = PARTICLES.register("frost_flake",
		() -> new SimpleParticleType(false));

	public static final RegistryObject<net.minecraft.world.item.CreativeModeTab> TAB = TABS.register("main",
		() -> CreativeModeTab.builder()
			.title(Component.translatable("itemGroup.turret"))
			.icon(() -> DEPLOYER.get().getDefaultInstance())
			.displayItems((params, output) -> {
				output.accept(DEPLOYER.get());
				output.accept(ARROW_TURRET.get());
				output.accept(FROST_TURRET.get());
				output.accept(TURRET_BOLT.get());
				output.accept(FROST_SHARD.get());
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
